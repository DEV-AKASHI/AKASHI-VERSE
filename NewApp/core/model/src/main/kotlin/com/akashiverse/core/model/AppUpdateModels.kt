package com.akashiverse.core.model

/** Variante de la app para elegir el APK correcto en GitHub Releases. */
enum class HavenAppVariant(val assetKeyword: String, val excludedKeyword: String) {
    MOBILE(assetKeyword = "mobile", excludedKeyword = "tv"),
    TV(assetKeyword = "tv", excludedKeyword = "mobile"),
}

/** Metadatos del binario actual inyectados por `:app-mobile` o `:app-tv`. */
data class HavenAppBuildInfo(
    val variant: HavenAppVariant,
    val versionName: String,
    val versionCode: Int,
    val isDebug: Boolean,
    val applicationId: String,
    val githubRepository: String = DEFAULT_GITHUB_REPO,
) {
    companion object {
        const val DEFAULT_GITHUB_REPO: String = "SCARLXRD-1/AKASHI-VERSE"
    }
}

/** Asset publicado dentro de un GitHub Release. */
data class ReleaseAssetCandidate(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long = 0L,
)

/** Información verificada de una versión más nueva disponible en GitHub Releases. */
data class AppUpdateRelease(
    val versionName: String,
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val assetName: String,
    val assetSizeBytes: Long,
    val expectedSha256: String? = null,
    val publishedAtIso: String? = null,
    val htmlUrl: String? = null,
)

/** Estado reactivo del actualizador interno de HAVEN. */
sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(
        val currentVersion: String,
        val checkedAtMs: Long,
        val note: String? = null,
    ) : AppUpdateState

    data class Available(
        val currentVersion: String,
        val release: AppUpdateRelease,
    ) : AppUpdateState

    data class Downloading(
        val release: AppUpdateRelease,
        val bytesDownloaded: Long,
        val totalBytes: Long,
    ) : AppUpdateState {
        val progressFraction: Float?
            get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
    }

    data class Verifying(
        val release: AppUpdateRelease,
    ) : AppUpdateState

    data class ReadyToInstall(
        val release: AppUpdateRelease,
        val apkFilePath: String,
    ) : AppUpdateState

    data class Error(
        val message: String,
        val release: AppUpdateRelease? = null,
    ) : AppUpdateState
}

/**
 * Utilidades puras para comparar versiones SemVer, seleccionar el APK de la variante
 * correcta, validar URLs oficiales de GitHub y extraer hashes SHA-256 de `SHA256SUMS.txt`.
 */
object AppVersionComparator {

    private data class ParsedVersion(
        val major: Int,
        val minor: Int,
        val patch: Int,
        val preRelease: String?,
    )

    private val VERSION_REGEX = Regex("^[vV]?(\\d+)(?:\\.(\\d+))?(?:\\.(\\d+))?(?:-([0-9A-Za-z.-]+))?(?:\\+.*)?$")
    private val SHA256_LINE_REGEX = Regex("^([a-fA-F0-9]{64})\\s+[*]?(.+)$")
    private val INLINE_SHA256_REGEX = Regex("(?i)sha256[:=\\s]+([a-f0-9]{64})")
    private val ALLOWED_DOWNLOAD_HOSTS = setOf(
        "github.com",
        "api.github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "github-releases.githubusercontent.com",
    )

    fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V")

    fun isNewer(candidate: String, current: String): Boolean =
        compare(candidate, current) > 0

    fun compare(leftRaw: String, rightRaw: String): Int {
        val left = parse(leftRaw) ?: return 0
        val right = parse(rightRaw) ?: return 0
        if (left.major != right.major) return left.major.compareTo(right.major)
        if (left.minor != right.minor) return left.minor.compareTo(right.minor)
        if (left.patch != right.patch) return left.patch.compareTo(right.patch)
        return when {
            left.preRelease == null && right.preRelease == null -> 0
            left.preRelease == null -> 1 // release estable > pre-release
            right.preRelease == null -> -1
            else -> left.preRelease.compareTo(right.preRelease, ignoreCase = true)
        }
    }

    fun isAllowedDownloadUrl(url: String): Boolean {
        val clean = url.trim()
        if (!clean.startsWith("https://", ignoreCase = true)) return false
        val host = clean.removePrefix("https://").removePrefix("HTTPS://")
            .substringBefore('/')
            .substringBefore(':')
            .lowercase()
        return host in ALLOWED_DOWNLOAD_HOSTS || host.endsWith(".githubusercontent.com")
    }

    /**
     * Elige el APK correspondiente a [variant] (`mobile` o `tv`).
     * Nunca elige un APK de la otra variante y prioriza el mismo tipo de firma (`debug`/`release`).
     */
    fun selectReleaseAsset(
        assets: List<ReleaseAssetCandidate>,
        variant: HavenAppVariant,
        preferDebug: Boolean,
    ): ReleaseAssetCandidate? {
        val apks = assets.filter { asset ->
            val lower = asset.name.lowercase()
            lower.endsWith(".apk") &&
                isAllowedDownloadUrl(asset.downloadUrl) &&
                !lower.contains(variant.excludedKeyword)
        }
        val matchingVariant = apks.filter { it.name.lowercase().contains(variant.assetKeyword) }
        if (matchingVariant.isEmpty()) return null
        return matchingVariant.sortedByDescending { asset ->
            val lower = asset.name.lowercase()
            var score = 0
            val isDebugApk = lower.contains("debug")
            val isReleaseApk = lower.contains("release") || !isDebugApk
            if (preferDebug && isDebugApk) score += 10
            if (!preferDebug && isReleaseApk) score += 10
            if (lower.contains("universal")) score += 2
            score
        }.firstOrNull()
    }

    fun selectChecksumAsset(assets: List<ReleaseAssetCandidate>): ReleaseAssetCandidate? =
        assets.firstOrNull { asset ->
            val lower = asset.name.lowercase()
            isAllowedDownloadUrl(asset.downloadUrl) &&
                (lower == "sha256sums.txt" || lower == "checksums.txt" || lower.endsWith(".sha256"))
        }

    fun parseSha256ForAsset(checksumText: String, assetName: String): String? {
        val targetLeaf = assetName.substringAfterLast('/').lowercase()
        for (rawLine in checksumText.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val match = SHA256_LINE_REGEX.matchEntire(line) ?: continue
            val hash = match.groupValues[1].lowercase()
            val file = match.groupValues[2].trim().substringAfterLast('/').lowercase()
            if (file == targetLeaf) return hash
        }
        return null
    }

    fun extractInlineSha256(releaseNotes: String): String? =
        INLINE_SHA256_REGEX.find(releaseNotes)?.groupValues?.getOrNull(1)?.lowercase()

    private fun parse(raw: String): ParsedVersion? {
        val match = VERSION_REGEX.matchEntire(raw.trim()) ?: return null
        return ParsedVersion(
            major = match.groupValues[1].toIntOrNull() ?: return null,
            minor = match.groupValues[2].toIntOrNull() ?: 0,
            patch = match.groupValues[3].toIntOrNull() ?: 0,
            preRelease = match.groupValues[4].takeIf { it.isNotBlank() },
        )
    }
}
