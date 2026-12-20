package com.akashiverse.core.data

import android.content.Context
import com.akashiverse.core.domain.repository.AppUpdateRepository
import com.akashiverse.core.model.AppUpdateRelease
import com.akashiverse.core.model.AppUpdateState
import com.akashiverse.core.model.AppVersionComparator
import com.akashiverse.core.model.HavenAppBuildInfo
import com.akashiverse.core.model.ReleaseAssetCandidate
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Actualizador interno mediante GitHub Releases (`GET /repos/{owner}/{repo}/releases/latest`).
 *
 * - Sin tokens embebidos: funciona directo contra repositorios públicos de GitHub.
 * - Selecciona automáticamente el APK de la variante actual (`mobile` o `tv`) y tipo de build.
 * - Descarga en streaming a `cacheDir/updates/`, valida cabecera ZIP/APK (`PK`) y verifica
 *   SHA-256 contra `SHA256SUMS.txt` (o notas de la release) cuando está presente.
 */
@Singleton
class GitHubAppUpdateRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val buildInfo: HavenAppBuildInfo,
    private val okHttpClient: OkHttpClient,
    private val json: Json,
) : AppUpdateRepository {

    private val mutex = Mutex()
    private val _state = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    private val _dismissedBannerTag = MutableStateFlow<String?>(null)
    private var lastAutoCheckAtMs: Long = 0L

    override val currentVersionName: String = buildInfo.versionName
    override val currentVersionCode: Int = buildInfo.versionCode
    override val githubRepository: String = buildInfo.githubRepository
    override val state: StateFlow<AppUpdateState> = _state.asStateFlow()
    override val dismissedBannerTag: StateFlow<String?> = _dismissedBannerTag.asStateFlow()

    private val updatesDir: File
        get() = File(context.cacheDir, UPDATES_DIR_NAME).apply { mkdirs() }

    override suspend fun checkForUpdates(force: Boolean): Result<AppUpdateRelease?> = mutex.withLock {
        val now = System.currentTimeMillis()
        val currentState = _state.value
        if (!force) {
            if (currentState is AppUpdateState.Downloading || currentState is AppUpdateState.Verifying) {
                return Result.success(null)
            }
            if (lastAutoCheckAtMs > 0L && now - lastAutoCheckAtMs < AUTO_CHECK_COOLDOWN_MS) {
                val existing = (currentState as? AppUpdateState.Available)?.release
                    ?: (currentState as? AppUpdateState.ReadyToInstall)?.release
                return Result.success(existing)
            }
        }

        _state.value = AppUpdateState.Checking
        return try {
            val release = withContext(Dispatchers.IO) { fetchLatestRelease() }
            lastAutoCheckAtMs = System.currentTimeMillis()
            if (release == null) {
                val current = _state.value
                if (current !is AppUpdateState.UpToDate) {
                    _state.value = AppUpdateState.UpToDate(
                        currentVersion = buildInfo.versionName,
                        checkedAtMs = lastAutoCheckAtMs,
                    )
                }
                Result.success(null)
            } else {
                val existingApk = resolveExistingVerifiedApk(release)
                _state.value = if (existingApk != null) {
                    AppUpdateState.ReadyToInstall(release = release, apkFilePath = existingApk.absolutePath)
                } else {
                    AppUpdateState.Available(currentVersion = buildInfo.versionName, release = release)
                }
                Result.success(release)
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Throwable) {
            val friendly = when {
                error is UpdateCheckException -> error.userMessage
                else -> "No se pudo consultar GitHub Releases. Revisa tu conexión e inténtalo de nuevo."
            }
            _state.value = AppUpdateState.Error(friendly)
            Result.failure(error)
        }
    }

    override suspend fun downloadUpdate(release: AppUpdateRelease): Result<String> = mutex.withLock {
        if (!AppVersionComparator.isAllowedDownloadUrl(release.downloadUrl)) {
            val message = "La URL de descarga no pertenece a un dominio oficial de GitHub."
            _state.value = AppUpdateState.Error(message, release)
            return Result.failure(IllegalArgumentException(message))
        }

        _state.value = AppUpdateState.Downloading(
            release = release,
            bytesDownloaded = 0L,
            totalBytes = release.assetSizeBytes,
        )

        return try {
            val apkFile = withContext(Dispatchers.IO) {
                streamAndVerifyApk(release)
            }
            _state.value = AppUpdateState.ReadyToInstall(
                release = release,
                apkFilePath = apkFile.absolutePath,
            )
            Result.success(apkFile.absolutePath)
        } catch (cancellation: CancellationException) {
            _state.value = AppUpdateState.Available(buildInfo.versionName, release)
            throw cancellation
        } catch (error: Throwable) {
            val message = (error as? UpdateCheckException)?.userMessage
                ?: "No se pudo descargar la actualización. Inténtalo de nuevo."
            _state.value = AppUpdateState.Error(message, release)
            Result.failure(error)
        }
    }

    override fun dismissBanner(tagName: String) {
        _dismissedBannerTag.value = tagName
    }

    override fun clearDownloadedUpdates() {
        runCatching {
            updatesDir.listFiles()?.forEach { file ->
                if (file.isFile) file.delete()
            }
        }
        val current = _state.value
        if (current is AppUpdateState.ReadyToInstall) {
            _state.value = AppUpdateState.Available(buildInfo.versionName, current.release)
        }
    }

    private fun fetchLatestRelease(): AppUpdateRelease? {
        val repo = buildInfo.githubRepository.trim().trim('/')
        if (!REPO_SLUG_REGEX.matches(repo)) {
            throw UpdateCheckException("Repositorio de GitHub no válido: $repo")
        }
        val apiUrl = "https://api.github.com/repos/$repo/releases/latest"
        val client = okHttpClient.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .build()

        val request = Request.Builder()
            .url(apiUrl)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "HAVEN-Android/${buildInfo.versionName}")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            when (response.code) {
                404 -> {
                    _state.value = AppUpdateState.UpToDate(
                        currentVersion = buildInfo.versionName,
                        checkedAtMs = System.currentTimeMillis(),
                        note = "Aún no hay versiones publicadas en GitHub Releases.",
                    )
                    return null
                }
                403 -> {
                    val remaining = response.header("X-RateLimit-Remaining")
                    if (remaining == "0") {
                        throw UpdateCheckException("GitHub limitó temporalmente las consultas. Vuelve a intentarlo en unos minutos.")
                    }
                    throw UpdateCheckException("No se pudo acceder a GitHub Releases (HTTP 403). Verifica que el repositorio sea público.")
                }
                !in 200..299 -> {
                    throw UpdateCheckException("GitHub respondió con HTTP ${response.code}.")
                }
            }

            val body = response.body.string()
            val root = json.parseToJsonElement(body).jsonObject
            return parseReleaseObject(root, client)
        }
    }

    private fun parseReleaseObject(root: JsonObject, client: OkHttpClient): AppUpdateRelease? {
        val isDraft = root["draft"]?.jsonPrimitive?.booleanOrNull == true
        if (isDraft) return null

        val tagName = root["tag_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (tagName.isEmpty()) return null
        val normalizedRemote = AppVersionComparator.normalizeVersion(tagName)
        if (!AppVersionComparator.isNewer(normalizedRemote, buildInfo.versionName)) {
            _state.value = AppUpdateState.UpToDate(
                currentVersion = buildInfo.versionName,
                checkedAtMs = System.currentTimeMillis(),
            )
            return null
        }

        val assetsJson = root["assets"]?.jsonArray.orEmpty()
        val assets = assetsJson.mapNotNull { elem ->
            val obj = elem.jsonObject
            val name = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val url = obj["browser_download_url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val size = obj["size"]?.jsonPrimitive?.longOrNull ?: 0L
            if (name.isNotEmpty() && url.isNotEmpty()) ReleaseAssetCandidate(name, url, size) else null
        }

        val selectedApk = AppVersionComparator.selectReleaseAsset(
            assets = assets,
            variant = buildInfo.variant,
            preferDebug = buildInfo.isDebug,
        ) ?: run {
            val variantLabel = if (buildInfo.variant == com.akashiverse.core.model.HavenAppVariant.TV) "Android TV" else "móvil"
            throw UpdateCheckException("Se encontró la versión $tagName, pero no incluye un APK para $variantLabel.")
        }

        val releaseNotes = root["body"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val checksumAsset = AppVersionComparator.selectChecksumAsset(assets)
        val sha256FromSums = checksumAsset?.let { fetchChecksumForAsset(client, it.downloadUrl, selectedApk.name) }
        val expectedSha256 = sha256FromSums ?: AppVersionComparator.extractInlineSha256(releaseNotes)

        val title = root["name"]?.jsonPrimitive?.contentOrNull?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "HAVEN $tagName"

        return AppUpdateRelease(
            versionName = normalizedRemote,
            tagName = tagName,
            title = title,
            releaseNotes = releaseNotes,
            downloadUrl = selectedApk.downloadUrl,
            assetName = selectedApk.name,
            assetSizeBytes = selectedApk.sizeBytes,
            expectedSha256 = expectedSha256,
            publishedAtIso = root["published_at"]?.jsonPrimitive?.contentOrNull,
            htmlUrl = root["html_url"]?.jsonPrimitive?.contentOrNull,
        )
    }

    private fun fetchChecksumForAsset(client: OkHttpClient, url: String, assetName: String): String? =
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "HAVEN-Android/${buildInfo.versionName}")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val text = resp.body.string()
                AppVersionComparator.parseSha256ForAsset(text, assetName)
            }
        }.getOrNull()

    private fun targetApkFile(release: AppUpdateRelease): File {
        val safeName = release.assetName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(updatesDir, safeName)
    }

    private fun resolveExistingVerifiedApk(release: AppUpdateRelease): File? {
        val candidate = targetApkFile(release)
        if (!candidate.isFile || candidate.length() < MIN_APK_BYTES) return null
        if (!hasZipMagicBytes(candidate)) return null
        val expected = release.expectedSha256
        if (expected != null && !computeSha256(candidate).equals(expected, ignoreCase = true)) {
            candidate.delete()
            return null
        }
        return candidate
    }

    private fun streamAndVerifyApk(release: AppUpdateRelease): File {
        val target = targetApkFile(release)
        val partFile = File(updatesDir, "${target.name}.part")
        // Limpiar APKs viejos para no acumular espacio en dispositivos con poca memoria.
        updatesDir.listFiles()?.forEach { existing ->
            if (existing.isFile && existing.name != target.name && existing.name != partFile.name) {
                existing.delete()
            }
        }
        if (partFile.exists()) partFile.delete()

        val downloadClient = okHttpClient.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(5, TimeUnit.MINUTES)
            .build()

        val request = Request.Builder()
            .url(release.downloadUrl)
            .header("User-Agent", "HAVEN-Android/${buildInfo.versionName}")
            .get()
            .build()

        val digest = MessageDigest.getInstance("SHA-256")
        try {
            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw UpdateCheckException("GitHub devolvió HTTP ${response.code} al descargar el APK.")
                }
                val finalUrl = response.request.url.toString()
                if (!AppVersionComparator.isAllowedDownloadUrl(finalUrl)) {
                    throw UpdateCheckException("Redirección de descarga no permitida por seguridad.")
                }
                val body = response.body
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: release.assetSizeBytes
                if (totalBytes > MAX_APK_BYTES) {
                    throw UpdateCheckException("El archivo supera el límite máximo permitido (100 MB).")
                }

                var downloaded = 0L
                var lastReported = 0L
                val buffer = ByteArray(16 * 1024)
                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            if (read == 0) continue
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            if (downloaded > MAX_APK_BYTES) {
                                throw UpdateCheckException("La descarga superó el límite máximo permitido.")
                            }
                            if (downloaded - lastReported >= PROGRESS_EMIT_STEP_BYTES || downloaded == totalBytes) {
                                lastReported = downloaded
                                _state.value = AppUpdateState.Downloading(
                                    release = release,
                                    bytesDownloaded = downloaded,
                                    totalBytes = totalBytes,
                                )
                            }
                        }
                        output.flush()
                    }
                }
            }

            _state.value = AppUpdateState.Verifying(release)
            if (!hasZipMagicBytes(partFile)) {
                throw UpdateCheckException("El archivo descargado no es un paquete APK válido.")
            }
            val expectedHash = release.expectedSha256
            if (expectedHash != null) {
                val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualHash.equals(expectedHash, ignoreCase = true)) {
                    throw UpdateCheckException("La verificación SHA-256 no coincide. Archivo descartado por seguridad.")
                }
            }

            if (target.exists()) target.delete()
            if (!partFile.renameTo(target)) {
                partFile.copyTo(target, overwrite = true)
                partFile.delete()
            }
            return target
        } catch (error: Throwable) {
            partFile.delete()
            throw error
        }
    }

    private fun hasZipMagicBytes(file: File): Boolean = runCatching {
        file.inputStream().use { input ->
            val header = ByteArray(4)
            input.read(header) == 4 &&
                header[0] == 0x50.toByte() &&
                header[1] == 0x4B.toByte() &&
                header[2] == 0x03.toByte() &&
                header[3] == 0x04.toByte()
        }
    }.getOrDefault(false)

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        file.inputStream().use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                if (read > 0) digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private class UpdateCheckException(val userMessage: String) : IllegalStateException(userMessage)

    private companion object {
        const val UPDATES_DIR_NAME = "updates"
        const val AUTO_CHECK_COOLDOWN_MS = 6L * 60L * 60L * 1_000L
        const val PROGRESS_EMIT_STEP_BYTES = 128L * 1024L
        const val MIN_APK_BYTES = 100L * 1024L
        const val MAX_APK_BYTES = 100L * 1024L * 1024L
        val REPO_SLUG_REGEX = Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$")
    }
}
