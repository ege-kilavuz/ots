package com.example.proje.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.proje.platform.AppPaths
import com.example.proje.util.boolOrNull
import com.example.proje.util.intOrNull
import com.example.proje.util.stringOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File

/** Tema tercihi. */
enum class ThemeMode(val label: String, val key: String) {
    SYSTEM("Sistem", "system"),
    LIGHT("Açık", "light"),
    DARK("Karanlık", "dark");

    companion object {
        fun fromKey(value: String?): ThemeMode =
            entries.firstOrNull { it.key.equals(value, ignoreCase = true) } ?: SYSTEM
    }
}

/** Cihazda saklanan kullanıcı tercihleri (tema, günlük özet bildirimi). */
class AppSettings private constructor() {
    companion object {
        val instance: AppSettings by lazy { AppSettings() }
    }

    private val file: File get() = File(AppPaths.root, "settings.json")
    private var isLoaded = false

    var themeMode: ThemeMode by mutableStateOf(ThemeMode.SYSTEM)
        private set
    var dailySummaryEnabled: Boolean by mutableStateOf(false)
        private set
    var dailySummaryHour: Int by mutableStateOf(8)
        private set
    var dailySummaryMinute: Int by mutableStateOf(0)
        private set

    fun load() {
        if (isLoaded) return
        isLoaded = true
        try {
            if (!file.exists()) return
            val json = Json.parseToJsonElement(file.readText(Charsets.UTF_8)) as? JsonObject ?: return
            themeMode = ThemeMode.fromKey(json.stringOrNull("themeMode"))
            dailySummaryEnabled = json.boolOrNull("dailySummaryEnabled") ?: false
            dailySummaryHour = (json.intOrNull("dailySummaryHour") ?: 8).coerceIn(0, 23)
            dailySummaryMinute = (json.intOrNull("dailySummaryMinute") ?: 0).coerceIn(0, 59)
        } catch (e: Exception) {
            println("ÖTS: Ayarlar okunamadı: $e")
        }
    }

    private fun persist() {
        try {
            AppPaths.root.mkdirs()
            val data = buildJsonObject {
                put("themeMode", themeMode.key)
                put("dailySummaryEnabled", dailySummaryEnabled)
                put("dailySummaryHour", dailySummaryHour)
                put("dailySummaryMinute", dailySummaryMinute)
            }.toString()
            file.writeText(data, Charsets.UTF_8)
        } catch (e: Exception) {
            println("ÖTS: Ayarlar kaydedilemedi: $e")
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        if (themeMode == mode) return
        themeMode = mode
        persist()
    }

    fun setDailySummary(enabled: Boolean, hour: Int = dailySummaryHour, minute: Int = dailySummaryMinute) {
        dailySummaryEnabled = enabled
        dailySummaryHour = hour.coerceIn(0, 23)
        dailySummaryMinute = minute.coerceIn(0, 59)
        persist()
    }
}
