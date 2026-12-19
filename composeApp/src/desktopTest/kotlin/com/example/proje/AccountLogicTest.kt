package com.example.proje

import com.example.proje.service.decodeAccountBackup
import com.example.proje.service.encodeAccountBackup
import com.example.proje.service.friendlyAuthError
import com.example.proje.service.isValidAccountEmail
import com.example.proje.service.mergeGroupItems
import com.example.proje.service.validateAccountCredentials
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountLogicTest {
    @Test
    fun emailValidationAcceptsCommonAddressesAndRejectsMalformedOnes() {
        assertTrue(isValidAccountEmail("ege@example.com"))
        assertTrue(isValidAccountEmail("  ad.soyad+ots@okul.k12.tr "))
        assertFalse(isValidAccountEmail(""))
        assertFalse(isValidAccountEmail("ege"))
        assertFalse(isValidAccountEmail("ege@example"))
        assertFalse(isValidAccountEmail("ege@@example.com"))
        assertFalse(isValidAccountEmail("ege@example..com"))
        assertFalse(isValidAccountEmail("ege kilavuz@example.com"))
    }

    @Test
    fun credentialValidationChecksEmailAndPasswordLength() {
        assertNull(validateAccountCredentials("ege@example.com", "123456"))
        assertNotNull(validateAccountCredentials("gecersiz", "123456"))
        assertNotNull(validateAccountCredentials("ege@example.com", "12345"))
    }

    @Test
    fun accountBackupRoundTripsHomeworksAndDeletionMarkers() {
        val items = listOf(
            buildJsonObject {
                put("id", "a")
                put("title", "Matematik ödevi")
                put("isDone", true)
                put("updatedAt", "2026-12-19T10:00:00.000Z")
            },
            buildJsonObject {
                put("id", "b")
                put("deleted", true)
                put("updatedAt", "2026-12-19T11:00:00.000Z")
            },
        )
        val encoded = encodeAccountBackup(items)
        val decoded = decodeAccountBackup(encoded)
        assertEquals(2, decoded.size)
        assertEquals("a", decoded[0]["id"]?.toString()?.trim('"'))
        assertEquals("true", decoded[1]["deleted"]?.toString())
    }

    @Test
    fun decodeAccountBackupToleratesLegacyArrayAndCorruptInput() {
        val legacy = """[{"id":"x","title":"Fizik"}]"""
        assertEquals(1, decodeAccountBackup(legacy).size)
        assertTrue(decodeAccountBackup("").isEmpty())
        assertTrue(decodeAccountBackup("{bozuk json").isEmpty())
        assertTrue(decodeAccountBackup("42").isEmpty())
    }

    @Test
    fun personalBackupMergeRestoresDeletedAndNewerItems() {
        val local = listOf(
            buildJsonObject {
                put("id", "a")
                put("title", "Yerel başlık")
                put("isDone", false)
                put("updatedAt", "2026-12-19T10:00:00.000Z")
            },
        )
        val remote = listOf(
            buildJsonObject {
                put("id", "a")
                put("title", "Bulut başlık")
                put("isDone", true)
                put("updatedAt", "2026-12-19T12:00:00.000Z")
            },
            buildJsonObject {
                put("id", "b")
                put("title", "Yeni cihazda yoktu")
                put("updatedAt", "2026-12-19T11:00:00.000Z")
            },
            buildJsonObject {
                put("id", "c")
                put("deleted", true)
                put("updatedAt", "2026-12-19T11:30:00.000Z")
            },
        )
        val result = mergeGroupItems(localItems = local, remoteItems = remote, localTombstones = emptyMap())
        assertEquals(listOf("a"), result.toUpdate.map { it["id"]?.toString()?.trim('"') })
        assertEquals(listOf("b"), result.toAdd.map { it["id"]?.toString()?.trim('"') })
        assertTrue(result.toDeleteIds.isEmpty())
        assertTrue(result.tombstones.containsKey("c"))
        assertEquals("Bulut başlık", result.toUpdate.first()["title"]?.toString()?.trim('"'))
    }

    @Test
    fun authErrorsAreTranslatedToTurkishGuidance() {
        assertTrue(friendlyAuthError("OPERATION_NOT_ALLOWED", forSignUp = true).contains("Email/Password"))
        assertTrue(friendlyAuthError("PASSWORD_LOGIN_DISABLED", forSignUp = false).contains("Email/Password"))
        assertTrue(friendlyAuthError("EMAIL_EXISTS", forSignUp = true).contains("zaten var"))
        assertTrue(friendlyAuthError("INVALID_LOGIN_CREDENTIALS", forSignUp = false).contains("şifre hatalı"))
        assertTrue(friendlyAuthError("WEAK_PASSWORD : Password should be at least 6 characters", forSignUp = true).contains("6"))
        assertTrue(friendlyAuthError("TOO_MANY_ATTEMPTS_TRY_LATER", forSignUp = false).contains("Çok fazla deneme"))
        assertTrue(friendlyAuthError("bilinmeyen", forSignUp = true).contains("Hesap oluşturulamadı"))
    }
}
