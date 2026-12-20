package com.akashiverse.core.data

import android.content.ContextWrapper
import com.akashiverse.core.model.AppUpdateState
import com.akashiverse.core.model.HavenAppBuildInfo
import com.akashiverse.core.model.HavenAppVariant
import com.akashiverse.core.network.NetworkJson
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest

class GitHubAppUpdateRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun fakeContext(): ContextWrapper = object : ContextWrapper(null) {
        override fun getCacheDir(): File = tempFolder.root
    }

    private fun buildClient(handler: (String) -> Pair<Int, ByteArray>): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                val (code, bytes) = handler(url)
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("OK")
                    .body(bytes.toResponseBody("application/octet-stream".toMediaType()))
                    .build()
            }
            .build()

    @Test
    fun `404 from releases latest resolves cleanly as UpToDate without crashing`() = runTest {
        val repo = GitHubAppUpdateRepository(
            context = fakeContext(),
            buildInfo = HavenAppBuildInfo(HavenAppVariant.MOBILE, "0.1.0", 1, true, "com.akashidevhaven.mobile"),
            okHttpClient = buildClient { 404 to """{"message":"Not Found"}""".toByteArray() },
            json = NetworkJson.default,
        )

        val result = repo.checkForUpdates(force = true)
        assertTrue(result.isSuccess)
        assertEquals(null, result.getOrNull())
        val state = repo.state.value as AppUpdateState.UpToDate
        assertEquals("0.1.0", state.currentVersion)
    }

    @Test
    fun `detects newer release, verifies SHA-256 and produces ReadyToInstall apk`() = runTest {
        // Fake APK with valid ZIP/APK magic bytes ("PK\x03\x04")
        val apkBytes = byteArrayOf(0x50, 0x4B, 0x03, 0x04) + ByteArray(2048) { 0x2A }
        val expectedHash = MessageDigest.getInstance("SHA-256")
            .digest(apkBytes)
            .joinToString("") { "%02x".format(it) }

        val releaseJson = """
            {
              "tag_name": "v0.2.0",
              "name": "HAVEN v0.2.0",
              "body": "Mejoras de estabilidad y actualizaciones internas.",
              "draft": false,
              "html_url": "https://github.com/SCARLXRD-1/AKASHI-VERSE/releases/tag/v0.2.0",
              "assets": [
                {
                  "name": "haven-mobile-v0.2.0-debug.apk",
                  "browser_download_url": "https://github.com/SCARLXRD-1/AKASHI-VERSE/releases/download/v0.2.0/haven-mobile-v0.2.0-debug.apk",
                  "size": ${apkBytes.size}
                },
                {
                  "name": "haven-tv-v0.2.0-debug.apk",
                  "browser_download_url": "https://github.com/SCARLXRD-1/AKASHI-VERSE/releases/download/v0.2.0/haven-tv-v0.2.0-debug.apk",
                  "size": ${apkBytes.size}
                },
                {
                  "name": "SHA256SUMS.txt",
                  "browser_download_url": "https://github.com/SCARLXRD-1/AKASHI-VERSE/releases/download/v0.2.0/SHA256SUMS.txt",
                  "size": 120
                }
              ]
            }
        """.trimIndent()

        val client = buildClient { url ->
            when {
                url.endsWith("/releases/latest") -> 200 to releaseJson.toByteArray()
                url.endsWith("SHA256SUMS.txt") -> 200 to "$expectedHash  haven-mobile-v0.2.0-debug.apk\n".toByteArray()
                url.endsWith("haven-mobile-v0.2.0-debug.apk") -> 200 to apkBytes
                else -> 404 to ByteArray(0)
            }
        }

        val repo = GitHubAppUpdateRepository(
            context = fakeContext(),
            buildInfo = HavenAppBuildInfo(HavenAppVariant.MOBILE, "0.1.0", 1, true, "com.akashidevhaven.mobile"),
            okHttpClient = client,
            json = NetworkJson.default,
        )

        val release = repo.checkForUpdates(force = true).getOrThrow()!!
        assertEquals("0.2.0", release.versionName)
        assertEquals("haven-mobile-v0.2.0-debug.apk", release.assetName)
        assertEquals(expectedHash, release.expectedSha256)
        assertTrue(repo.state.value is AppUpdateState.Available)

        val path = repo.downloadUpdate(release).getOrThrow()
        assertTrue(File(path).isFile)
        assertTrue(repo.state.value is AppUpdateState.ReadyToInstall)
    }

    @Test
    fun `rejects tampered APK when SHA-256 does not match and deletes temp file`() = runTest {
        val apkBytes = byteArrayOf(0x50, 0x4B, 0x03, 0x04) + ByteArray(1024) { 0x11 }
        val wrongHash = "f".repeat(64)

        val client = buildClient { 200 to apkBytes }
        val repo = GitHubAppUpdateRepository(
            context = fakeContext(),
            buildInfo = HavenAppBuildInfo(HavenAppVariant.TV, "0.1.0", 1, false, "com.akashidevhaven.tv"),
            okHttpClient = client,
            json = NetworkJson.default,
        )

        val release = com.akashiverse.core.model.AppUpdateRelease(
            versionName = "0.2.0",
            tagName = "v0.2.0",
            title = "HAVEN v0.2.0",
            releaseNotes = "",
            downloadUrl = "https://github.com/SCARLXRD-1/AKASHI-VERSE/releases/download/v0.2.0/haven-tv-v0.2.0-release.apk",
            assetName = "haven-tv-v0.2.0-release.apk",
            assetSizeBytes = apkBytes.size.toLong(),
            expectedSha256 = wrongHash,
        )

        val downloadResult = repo.downloadUpdate(release)
        assertTrue(downloadResult.isFailure)
        assertTrue(repo.state.value is AppUpdateState.Error)
        assertFalse(File(tempFolder.root, "updates/haven-tv-v0.2.0-release.apk").exists())
    }
}
