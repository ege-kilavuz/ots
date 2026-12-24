package com.example.proje.service

import com.example.proje.util.*

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Hesap şifresinin en kısa uzunluğu (Firebase asgari sınırıyla aynı). */
const val kMinAccountPasswordLength = 6

/** Hesap e-postasının en fazla uzunluğu (Firestore kuralıyla aynı). */
const val kMaxAccountEmailLength = 120

/** Basit e-posta biçim denetimi: boşluksuz, tek @, nokta içeren alan adı. */
fun isValidAccountEmail(raw: String): Boolean {
    val email = raw.trim()
    if (email.isEmpty() || email.length > kMaxAccountEmailLength) return false
    if (email.any { it.isWhitespace() }) return false
    val at = email.indexOf('@')
    if (at <= 0 || at != email.lastIndexOf('@')) return false
    val domain = email.substring(at + 1)
    if (domain.length < 3 || !domain.contains('.')) return false
    if (domain.startsWith('.') || domain.endsWith('.') || domain.contains("..")) return false
    return true
}

/** Giriş/kayıt öncesi istemci doğrulaması; hata varsa kullanıcıya gösterilecek mesajı döndürür. */
fun validateAccountCredentials(email: String, password: String): String? {
    if (!isValidAccountEmail(email)) return "Geçerli bir e-posta adresi gir. Örn: ad@ornek.com"
    if (password.length < kMinAccountPasswordLength) {
        return "Şifre en az $kMinAccountPasswordLength karakter olmalı."
    }
    return null
}

/**
 * `users/{uid}` belgesindeki `backupJson` alanının içeriği:
 * `{"version":1,"homeworks":[...]}`. Ödev listesinin içinde `deleted: true`
 * işaretli silme kayıtları da bulunabilir (bkz. [mergeGroupItems]).
 */
fun encodeAccountBackup(homeworks: List<JsonObject>): String =
    buildJsonObject {
        put("version", 1)
        put("homeworks", JsonArray(homeworks))
    }.toString()

/** [encodeAccountBackup] çıktısını (ya da eski biçimde düz diziyi) ödev listesine çevirir. */
fun decodeAccountBackup(raw: String?): List<JsonObject> {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty()) return emptyList()
    return try {
        when (val element = Json.parseToJsonElement(text)) {
            is JsonArray -> element.mapNotNull { it as? JsonObject }
            is JsonObject -> (element["homeworks"] as? JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()
            else -> emptyList()
        }
    } catch (_: Exception) {
        emptyList()
    }
}

/** Identity Toolkit hata mesajını kullanıcıya gösterilecek Türkçe metne çevirir. */
fun friendlyAuthError(rawMessage: String?, forSignUp: Boolean): String {
    val upper = rawMessage.orEmpty().uppercase()
    return when {
        upper.contains("OPERATION_NOT_ALLOWED") ||
            upper.contains("PASSWORD_LOGIN_DISABLED") ||
            upper.contains("EMAIL_LOGIN_DISABLED") ||
            upper.contains("SIGNUP_NOT_ALLOWED") ->
            "Firebase projesinde E-posta/Şifre ile giriş kapalı. Firebase Konsolu → Authentication → " +
                "Sign-in method → Email/Password → Enable yapıp tekrar dene."
        upper.contains("EMAIL_EXISTS") ->
            "Bu e-posta adresiyle bir hesap zaten var. \"Giriş yap\" seçeneğini kullan."
        upper.contains("INVALID_LOGIN_CREDENTIALS") ||
            upper.contains("INVALID_PASSWORD") ||
            upper.contains("EMAIL_NOT_FOUND") ||
            upper.contains("INVALID_LOGIN_ID") ->
            "E-posta veya şifre hatalı. Bilgilerini kontrol edip tekrar dene."
        upper.contains("INVALID_EMAIL") ->
            "E-posta adresi geçersiz görünüyor. Örn: ad@ornek.com"
        upper.contains("WEAK_PASSWORD") ->
            "Şifre en az $kMinAccountPasswordLength karakter olmalı."
        upper.contains("TOO_MANY_ATTEMPTS_TRY_LATER") ->
            "Çok fazla deneme yapıldı. Lütfen biraz bekleyip tekrar dene."
        upper.contains("USER_DISABLED") ->
            "Bu hesap devre dışı bırakılmış."
        upper.contains("MISSING_EMAIL") || upper.contains("MISSING_PASSWORD") ->
            "E-posta ve şifre alanlarını doldur."
        upper.contains("API_KEY_INVALID") || upper.contains("API KEY NOT VALID") ->
            "Firebase API anahtarı geçersiz görünüyor."
        upper.contains("TIMEOUT") || upper.contains("NO_INTERNET") || upper.contains("FAILED TO CONNECT") ->
            "İnternet bağlantısı kurulamadı. Bağlantını kontrol edip tekrar dene."
        else ->
            if (forSignUp) "Hesap oluşturulamadı. Lütfen tekrar dene."
            else "Giriş yapılamadı. Lütfen tekrar dene."
    }
}
