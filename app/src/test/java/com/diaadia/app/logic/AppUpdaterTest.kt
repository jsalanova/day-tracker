package com.diaadia.app.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {
    @Test fun semVerParsesAndComparesCorrectly() {
        assertTrue(isNewerVersion("v1.0.1", "1.0.0"))
        assertTrue(isNewerVersion("v1.1.0", "1.0.9"))
        assertTrue(isNewerVersion("v1.10.0", "1.2.0"))
        assertTrue(isNewerVersion("v2.0.0", "1.99.99"))
        assertTrue(isNewerVersion("1.1.0", "1.0"))
        assertTrue(isNewerVersion("v1.0.0", "1.0.0-beta.1"))

        assertFalse(isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(isNewerVersion("v1.0.0", "1.0"))
        assertFalse(isNewerVersion("v0.9.9", "1.0.0"))
        assertFalse(isNewerVersion("invalid-tag", "1.0.0"))
    }

    @Test fun trustedDownloadUrlAllowsOnlyGithubHttpsHosts() {
        assertTrue(isTrustedDownloadUrl("https://github.com/jsalanova/day-tracker/releases/download/v1.0.0/dia-a-dia-v1.0.0.apk"))
        assertTrue(isTrustedDownloadUrl("https://objects.githubusercontent.com/github-production-release-asset-2e65be/abc/app.apk"))
        assertTrue(isTrustedDownloadUrl("https://release-assets.githubusercontent.com/app.apk"))

        assertFalse(isTrustedDownloadUrl("http://github.com/jsalanova/day-tracker/app.apk"))
        assertFalse(isTrustedDownloadUrl("https://evil-github.com/app.apk"))
        assertFalse(isTrustedDownloadUrl("https://github.com.evil.org/app.apk"))
        assertFalse(isTrustedDownloadUrl("file:///sdcard/app.apk"))
        assertFalse(isTrustedDownloadUrl(""))
    }

    @Test fun parseLatestReleaseExtractsValidApkAndSkipsDraftsOrUnsafeUrls() {
        val validJson = """
            {
              "tag_name": "v1.2.0",
              "name": "Día a Día v1.2.0",
              "draft": false,
              "prerelease": false,
              "body": "- Nuevo diseñador de widgets\n- Hoja de personaje D&D",
              "html_url": "https://github.com/jsalanova/day-tracker/releases/tag/v1.2.0",
              "assets": [
                {
                  "name": "checksums.txt",
                  "size": 120,
                  "browser_download_url": "https://github.com/jsalanova/day-tracker/releases/download/v1.2.0/checksums.txt"
                },
                {
                  "name": "dia-a-dia-v1.2.0.apk",
                  "size": 12500000,
                  "browser_download_url": "https://github.com/jsalanova/day-tracker/releases/download/v1.2.0/dia-a-dia-v1.2.0.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = parseLatestReleaseJson(validJson)
        assertNotNull(parsed)
        assertEquals("v1.2.0", parsed!!.tagName)
        assertEquals("dia-a-dia-v1.2.0.apk", parsed.apkName)
        assertEquals(12500000L, parsed.apkSizeBytes)
        assertTrue(parsed.notes.contains("Hoja de personaje D&D"))

        val draftJson = validJson.replace("\"draft\": false", "\"draft\": true")
        assertNull(parseLatestReleaseJson(draftJson))

        val unsafeAssetJson = validJson.replace("https://github.com/jsalanova", "https://evil.example.com/jsalanova")
        assertNull(parseLatestReleaseJson(unsafeAssetJson))
    }
}
