package com.example.proje

import com.example.proje.platform.AppPaths
import com.example.proje.service.SyncService
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FirebaseDefaultsTest {
    @Test
    fun builtInFirebaseConfigIsConfiguredByDefault() {
        assertTrue(kHasBuiltInFirebase)
        assertEquals("ots-odev", kFirebaseProjectId)

        val dir = Files.createTempDirectory("ots-firebase-test").toFile()
        AppPaths.setRoot(dir)
        SyncService.instance.load()

        assertTrue(SyncService.instance.isConfigured)
        assertTrue(SyncService.instance.hasBuiltInConfig)
        assertEquals(kFirebaseProjectId, SyncService.instance.projectIdValue)
        assertEquals(kFirebaseApiKey, SyncService.instance.apiKeyValue)
    }

    @Test
    fun blankSavedConfigFallsBackToBuiltIn() {
        val dir = Files.createTempDirectory("ots-firebase-test").toFile()
        AppPaths.setRoot(dir)
        AppPaths.syncFile.writeText("{\"projectId\":\"\",\"apiKey\":\"\"}", Charsets.UTF_8)

        SyncService.instance.load()

        assertEquals(kFirebaseProjectId, SyncService.instance.projectIdValue)
        assertEquals(kFirebaseApiKey, SyncService.instance.apiKeyValue)
        assertTrue(SyncService.instance.isConfigured)
    }

    @Test
    fun resetConfigRestoresBuiltInConfig() {
        val dir = Files.createTempDirectory("ots-firebase-test").toFile()
        AppPaths.setRoot(dir)
        SyncService.instance.load()
        SyncService.instance.resetConfig()

        assertEquals(kFirebaseProjectId, SyncService.instance.projectIdValue)
        assertEquals(kFirebaseApiKey, SyncService.instance.apiKeyValue)
        assertTrue(SyncService.instance.isConfigured)
    }
}
