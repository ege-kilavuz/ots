package com.example.proje.data

import androidx.compose.runtime.mutableStateOf
import com.example.proje.model.LessonSlot
import com.example.proje.platform.AppPaths
import com.example.proje.service.autoDueDateForSubject
import com.example.proje.service.lessonSubjectKey
import com.example.proje.service.nextLessonDate
import com.example.proje.service.sortLessonSlots
import com.example.proje.service.slotsForDay
import com.example.proje.service.validateLessonSlot
import com.example.proje.util.arrayOrNull
import com.example.proje.util.intOrNull
import com.example.proje.util.stringOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate

/**
 * Haftalık ders programının cihazdaki kaynağı (schedule.json).
 *
 * Ders programı sayesinde ödev eklerken ders adı seçildiğinde teslim tarihi
 * otomatik olarak o dersin bir sonraki gününe ayarlanır.
 */
class ScheduleStore private constructor() {
    companion object {
        val instance: ScheduleStore by lazy { ScheduleStore() }
    }

    private val items = ArrayList<LessonSlot>()
    private val versionState = mutableStateOf(0)
    val version: Int get() = versionState.value

    private var loaded = false
    val isLoaded: Boolean get() = loaded

    private val file: File get() = File(AppPaths.root, "schedule.json")

    private fun bump() {
        versionState.value++
    }

    private fun ensureLoaded() {
        if (!loaded) load()
    }

    /** Kayıtlı ders programını okur (uygulama açılışında bir kez çağrılır). */
    fun load() {
        if (loaded) return
        loaded = true
        try {
            AppPaths.root.mkdirs()
            val f = file
            if (f.exists()) {
                val raw = f.readText(Charsets.UTF_8)
                if (raw.isNotBlank()) {
                    val data = Json.parseToJsonElement(raw) as? JsonObject
                    val slots = data?.arrayOrNull("slots")
                    if (slots != null) {
                        items.clear()
                        items.addAll(slots.mapNotNull { it as? JsonObject }.mapNotNull { LessonSlot.fromJson(it) })
                        // Aynı gün/saatte mükerrer kayıt varsa (bozuk dosya) ilkini tut.
                        dedupeInPlace()
                    }
                }
            }
        } catch (e: Exception) {
            println("ÖTS: Ders programı okunamadı: $e")
        }
        bump()
    }

    private fun dedupeInPlace() {
        val seen = HashSet<Pair<Int, Int>>()
        val iterator = items.iterator()
        while (iterator.hasNext()) {
            val slot = iterator.next()
            if (!seen.add(slot.dayOfWeek to slot.period)) iterator.remove()
        }
    }

    private fun persist() {
        try {
            AppPaths.root.mkdirs()
            val data = buildJsonObject {
                put("version", 1)
                put("slots", buildJsonArray { sortLessonSlots(items).forEach { add(it.toJson()) } })
            }.toString()
            val target = file
            val temp = File(AppPaths.root, "schedule.json.tmp")
            temp.writeText(data, Charsets.UTF_8)
            try {
                Files.move(
                    temp.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: Exception) {
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (e: Exception) {
            println("ÖTS: Ders programı kaydedilemedi: $e")
        }
    }

    /** Tüm dersler; gün, ders saati ve ders adına göre sıralı (kopya liste). */
    val all: List<LessonSlot>
        get() {
            ensureLoaded()
            versionState.value
            return sortLessonSlots(items)
        }

    val isEmpty: Boolean get() = all.isEmpty()

    /** Bir günün dersleri (1 = Pazartesi ... 7 = Pazar), saat sırasına göre. */
    fun forDay(dayOfWeek: Int): List<LessonSlot> = slotsForDay(all, dayOfWeek)

    /** Programdaki farklı ders adları (Türkçe harf duyarsız, ilk yazıldığı hâliyle). */
    fun subjects(): List<String> {
        val seen = HashSet<String>()
        val result = ArrayList<String>()
        for (slot in all) {
            val key = lessonSubjectKey(slot.subject)
            if (seen.add(key)) result.add(slot.subject)
        }
        return result
    }

    /**
     * Yeni ders ekler. Başarılıysa null, değilse kullanıcıya gösterilecek hata mesajını döndürür.
     */
    fun add(candidate: LessonSlot): String? {
        ensureLoaded()
        val normalized = candidate.copy(
            subject = candidate.subject.trim().replace(Regex("\\s+"), " "),
            room = candidate.room.trim(),
        )
        validateLessonSlot(items, normalized, ignoreId = null)?.let { return it }
        items.add(normalized)
        persist()
        bump()
        return null
    }

    /** Var olan dersi günceller. Başarılıysa null, değilse hata mesajını döndürür. */
    fun update(candidate: LessonSlot): String? {
        ensureLoaded()
        val index = items.indexOfFirst { it.id == candidate.id }
        if (index < 0) return "Ders bulunamadı; silinmiş olabilir."
        val normalized = candidate.copy(
            subject = candidate.subject.trim().replace(Regex("\\s+"), " "),
            room = candidate.room.trim(),
        )
        validateLessonSlot(items, normalized, ignoreId = candidate.id)?.let { return it }
        items[index] = normalized
        persist()
        bump()
        return null
    }

    fun remove(id: String) {
        ensureLoaded()
        val removed = items.removeAll { it.id == id }
        if (!removed) return
        persist()
        bump()
    }

    fun clear() {
        ensureLoaded()
        if (items.isEmpty()) return
        items.clear()
        persist()
        bump()
    }

    /**
     * [subject] dersinin [from] tarihinden sonraki ilk ders günü; inclusive true ise
     * [from] günü de hesaba katılır. Programda yoksa null.
     */
    fun nextLessonDateFor(subject: String, from: LocalDate, inclusive: Boolean = false): LocalDate? =
        nextLessonDate(all, subject, from, inclusive)

    /** Ödev formu için önerilen teslim günü (bkz. [autoDueDateForSubject]). */
    fun suggestedDueDate(subject: String, today: LocalDate, preferredDate: LocalDate? = null): LocalDate? =
        autoDueDateForSubject(all, subject, today, preferredDate)

    /** Testlerde depoyu sıfırdan yüklemek için. */
    fun resetForTests() {
        items.clear()
        loaded = false
        versionState.value++
    }
}
