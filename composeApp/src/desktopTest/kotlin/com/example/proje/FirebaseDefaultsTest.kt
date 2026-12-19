package com.example.proje

import com.example.proje.platform.AppPaths
import com.example.proje.service.SyncService
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FirebaseDefaultsTest {
    @Test
    fun blankBuiltInConfigShowsSetupUntilConfigured() {
        assertEquals(kFirebaseProjectId.isNotBlank() && kFirebaseApiKey.isNotBlank(), kHasBuiltInFirebase)

        val dir = Files.createTempDirectory("ots-firebase-test").toFile()
        AppPaths.setRoot(dir)
        SyncService.instance.load()

        assertEquals(kHasBuiltInFirebase, SyncService.instance.isConfigured)
        assertEquals(kHasBuiltInFirebase, SyncService.instance.hasBuiltInConfig)
        assertEquals(kFirebaseProjectId, SyncService.instance.projectIdValue)
        assertEquals(kFirebaseApiKey, SyncService.instance.apiKeyValue)

        SyncService.instance.configure("yeni-proje", "yeni-anahtar")
        assertTrue(SyncService.instance.isConfigured)
        assertEquals("yeni-proje", SyncService.instance.projectIdValue)
        assertEquals("yeni-anahtar", SyncService.instance.apiKeyValue)
    }

    @Test
    fun blankSavedConfigFallsBackToBuiltIn() {
        val dir = Files.createTempDirectory("ots-firebase-test").toFile()
        AppPaths.setRoot(dir)
        AppPaths.syncFile.writeText("{\"projectId\":\"\",\"apiKey\":\"\"}", Charsets.UTF_8)

        SyncService.instance.load()

        assertEquals(kFirebaseProjectId, SyncService.instance.projectIdValue)
        assertEquals(kFirebaseApiKey, SyncService.instance.apiKeyValue)
        assertEquals(kHasBuiltInFirebase, SyncService.instance.isConfigured)
    }

    @Test
    fun resetConfigRestoresBuiltInConfig() {
        val dir = Files.createTempDirectory("ots-firebase-test").toFile()
        AppPaths.setRoot(dir)
        SyncService.instance.load()
        SyncService.instance.configure("gecici-proje", "gecici-anahtar")
        SyncService.instance.resetConfig()

        assertEquals(kFirebaseProjectId, SyncService.instance.projectIdValue)
        assertEquals(kFirebaseApiKey, SyncService.instance.apiKeyValue)
        assertEquals(kHasBuiltInFirebase, SyncService.instance.isConfigured)
        if (!kHasBuiltInFirebase) {
            assertFalse(SyncService.instance.isConfigured)
            assertFalse(SyncService.instance.hasBuiltInConfig)
        }
    }

    @Test
    fun savedConfigFromOldProjectIsIgnoredWhenBuiltInExists() {
        if (!kHasBuiltInFirebase) return
        val dir = Files.createTempDirectory("ots-firebase-test").toFile()
        AppPaths.setRoot(dir)
        AppPaths.syncFile.writeText(
            "{\"projectId\":\"eski-proje\",\"apiKey\":\"eski-anahtar\",\"uid\":\"eski-uid\"," +
                "\"groupCode\":\"ABC234\",\"displayName\":\"Ege\"}",
            Charsets.UTF_8,
        )

        SyncService.instance.load()

        assertEquals(kFirebaseProjectId, SyncService.instance.projectIdValue)
        assertEquals(kFirebaseApiKey, SyncService.instance.apiKeyValue)
        assertEquals("Ege", SyncService.instance.displayNameValue)
        assertFalse(SyncService.instance.inGroup)
        // Temizlenmiş hâli dosyaya da yazılır.
        val saved = AppPaths.syncFile.readText(Charsets.UTF_8)
        assertTrue(saved.contains(kFirebaseProjectId))
        assertFalse(saved.contains("eski-proje"))
    }
}
