package com.example.proje.data

import com.example.proje.util.*

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.example.proje.platform.AppPaths
import com.example.proje.util.boolOrNull
import com.example.proje.util.intOrNull
import com.example.proje.util.stringOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import com.example.proje.platform.OtsFile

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

/** Uygulamanın vurgu rengi seçenekleri (açık/koyu türevi ve gradyan renkleri). */
enum class AccentPalette(
    val label: String,
    val key: String,
    val primaryLight: Color,
    val primaryDark: Color,
    val secondaryLight: Color,
    val secondaryDark: Color,
    val gradientStart: Color,
    val gradientEnd: Color,
) {
    VIOLET(
        label = "Mor",
        key = "violet",
        primaryLight = Color(0xFF5A5892),
        primaryDark = Color(0xFFC3C0FF),
        secondaryLight = Color(0xFF8A4E7B),
        secondaryDark = Color(0xFFF2B8DC),
        gradientStart = Color(0xFF5B5BD6),
        gradientEnd = Color(0xFFB06AB3),
    ),
    OCEAN(
        label = "Okyanus",
        key = "ocean",
        primaryLight = Color(0xFF1565C0),
        primaryDark = Color(0xFF8ECBFF),
        secondaryLight = Color(0xFF00796B),
        secondaryDark = Color(0xFF7AD7C8),
        gradientStart = Color(0xFF0891B2),
        gradientEnd = Color(0xFF2563EB),
    ),
    FOREST(
        label = "Orman",
        key = "forest",
        primaryLight = Color(0xFF2E7D4F),
        primaryDark = Color(0xFF8CE0B0),
        secondaryLight = Color(0xFF6B7F2A),
        secondaryDark = Color(0xFFD4E07A),
        gradientStart = Color(0xFF0D9488),
        gradientEnd = Color(0xFF16A34A),
    ),
    SUNSET(
        label = "Gün Batımı",
        key = "sunset",
        primaryLight = Color(0xFFC2410C),
        primaryDark = Color(0xFFFFB27A),
        secondaryLight = Color(0xFFB23A6A),
        secondaryDark = Color(0xFFFFA8C8),
        gradientStart = Color(0xFFEA580C),
        gradientEnd = Color(0xFFDB2777),
    ),
    ROSE(
        label = "Gül",
        key = "rose",
        primaryLight = Color(0xFFBE185D),
        primaryDark = Color(0xFFFFA8C8),
        secondaryLight = Color(0xFF8E4A9E),
        secondaryDark = Color(0xFFE3B4F0),
        gradientStart = Color(0xFFDB2777),
        gradientEnd = Color(0xFF7C3AED),
    ),
    GOLD(
        label = "Altın",
        key = "gold",
        primaryLight = Color(0xFF9A6700),
        primaryDark = Color(0xFFFFD37A),
        secondaryLight = Color(0xFF8A5A2B),
        secondaryDark = Color(0xFFE8C08A),
        gradientStart = Color(0xFFB45309),
        gradientEnd = Color(0xFFD97706),
    );

    companion object {
        fun fromKey(value: String?): AccentPalette =
            entries.firstOrNull { it.key.equals(value, ignoreCase = true) } ?: VIOLET
    }
}

/** Cihazda saklanan kullanıcı tercihleri (tema, vurgu rengi, efektler, günlük özet). */
class AppSettings private constructor() {
    companion object {
        val instance: AppSettings by lazy { AppSettings() }
    }

    private val file: OtsFile get() = OtsFile(AppPaths.root, "settings.json")
    private var isLoaded = false

    var themeMode: ThemeMode by mutableStateOf(ThemeMode.SYSTEM)
        private set
    var dailySummaryEnabled: Boolean by mutableStateOf(false)
        private set
    var dailySummaryHour: Int by mutableStateOf(8)
        private set
    var dailySummaryMinute: Int by mutableStateOf(0)
        private set
    var accent: AccentPalette by mutableStateOf(AccentPalette.VIOLET)
        private set
    var livelyAnimations: Boolean by mutableStateOf(true)
        private set

    fun load() {
        if (isLoaded) return
        isLoaded = true
        try {
            if (!file.exists()) return
            val json = Json.parseToJsonElement(file.readText()) as? JsonObject ?: return
            themeMode = ThemeMode.fromKey(json.stringOrNull("themeMode"))
            dailySummaryEnabled = json.boolOrNull("dailySummaryEnabled") ?: false
            dailySummaryHour = (json.intOrNull("dailySummaryHour") ?: 8).coerceIn(0, 23)
            dailySummaryMinute = (json.intOrNull("dailySummaryMinute") ?: 0).coerceIn(0, 59)
            accent = AccentPalette.fromKey(json.stringOrNull("accent"))
            livelyAnimations = json.boolOrNull("livelyAnimations") ?: true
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
                put("accent", accent.key)
                put("livelyAnimations", livelyAnimations)
            }.toString()
            file.writeText(data)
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

    fun updateAccent(palette: AccentPalette) {
        if (accent == palette) return
        accent = palette
        persist()
    }

    fun updateLivelyAnimations(enabled: Boolean) {
        if (livelyAnimations == enabled) return
        livelyAnimations = enabled
        persist()
    }
}
