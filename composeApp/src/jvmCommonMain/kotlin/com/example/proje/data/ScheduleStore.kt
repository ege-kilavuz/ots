package com.example.proje.data

import androidx.compose.runtime.mutableStateOf
import com.example.proje.model.LessonSlot
import com.example.proje.platform.AppPaths
import com.example.proje.service.autoDueDateForSubject
import com.example.proje.service.kMaxTombstones
import com.example.proje.service.lessonSubjectKey
import com.example.proje.service.nextLessonDate
import com.example.proje.service.sortLessonSlots
import com.example.proje.service.slotsForDay
import com.example.proje.service.validateLessonSlot
import com.example.proje.util.arrayOrNull
import com.example.proje.util.isoMillis
import com.example.proje.util.stringOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.LocalDate

/**
 * Haftalık ders programının cihazdaki kaynağı (schedule.json).
 *
 * Aynı ders haftada birden fazla güne ve/veya aynı gün birden fazla saate
 * eklenebilir. Eşleşme grubundayken program gruptaki herkesle eşitlenir:
 * silinen kayıtlar [syncTombstones] içinde tutulur, ekleme/güncelleme/silme
 * işlemleri [onLocalMutation] ile senkronizasyona haber verilir.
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

    /** Yerel bir değişiklik olduğunda çağrılır (eşleşme servisi bunu kullanır). */
    var onLocalMutation: (() -> Unit)? = null

    /** Eşleşme grubunda silinen ders kayıtlarının kimlikleri (id -> ISO zaman). */
    private var deleted: Map<String, String> = emptyMap()
    val syncTombstones: Map<String, String> get() {
        ensureLoaded()
        return deleted
    }

    private val file: File get() = File(AppPaths.root, "schedule.json")

    private fun bump() {
        versionState.value++
    }

    private fun ensureLoaded() {
        if (!loaded) load()
    }

    private fun readStringMap(value: kotlinx.serialization.json.JsonElement?): Map<String, String> {
        val obj = value as? JsonObject ?: return emptyMap()
        val result = LinkedHashMap<String, String>()
        for ((k, v) in obj) {
            val text = v.toString().trim('"')
            if (text.isNotEmpty() && text != "null") result[k] = text
        }
        return result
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
                    deleted = readStringMap(data?.get("tombstones"))
                    pruneTombstones()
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

    private fun pruneTombstones() {
        if (deleted.size <= kMaxTombstones) return
        val entries = deleted.entries.sortedByDescending { it.value }.take(kMaxTombstones)
        val map = LinkedHashMap<String, String>()
        for (e in entries) map[e.key] = e.value
        deleted = map
    }

    private fun persist() {
        try {
            AppPaths.root.mkdirs()
            val data = buildJsonObject {
                put("version", 2)
                put("slots", buildJsonArray { sortLessonSlots(items).forEach { add(it.toJson()) } })
                put("tombstones", buildJsonObject { deleted.forEach { (k, v) -> put(k, v) } })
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

    private fun commit() {
        persist()
        bump()
        try {
            onLocalMutation?.invoke()
        } catch (e: Exception) {
            println("ÖTS: Ders programı değişiklik bildirimi hata verdi: $e")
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

    private fun normalize(candidate: LessonSlot): LessonSlot = candidate.copy(
        subject = candidate.subject.trim().replace(Regex("\\s+"), " "),
        room = candidate.room.trim(),
    )

    /**
     * Yeni ders(ler) ekler. Aynı ders için birden fazla saat (ör. blok ders) tek seferde
     * eklenebilir; tümü birlikte doğrulanır, biri çakışırsa hiçbiri eklenmez.
     * Başarılıysa null, değilse kullanıcıya gösterilecek hata mesajını döndürür.
     */
    fun addMany(candidates: List<LessonSlot>): String? {
        ensureLoaded()
        if (candidates.isEmpty()) return "Eklenecek ders yok."
        val now = Instant.now()
        val working = items.toMutableList()
        for (candidate in candidates) {
            val normalized = normalize(candidate).copy(updatedAt = now)
            validateLessonSlot(working, normalized, ignoreId = null)?.let { return it }
            working.add(normalized)
        }
        items.clear()
        items.addAll(working)
        // Yeni eklenen kimlikler varsa (silinmiş aynı kimlik) silme kaydından çıkar.
        val addedIds = candidates.map { it.id }.toSet()
        if (deleted.keys.any { it in addedIds }) {
            deleted = deleted.filterKeys { it !in addedIds }
        }
        commit()
        return null
    }

    /** Tek ders ekler. Başarılıysa null, değilse hata mesajını döndürür. */
    fun add(candidate: LessonSlot): String? = addMany(listOf(candidate))

    /** Var olan dersi günceller. Başarılıysa null, değilse hata mesajını döndürür. */
    fun update(candidate: LessonSlot): String? {
        ensureLoaded()
        val index = items.indexOfFirst { it.id == candidate.id }
        if (index < 0) return "Ders bulunamadı; silinmiş olabilir."
        val normalized = normalize(candidate).copy(updatedAt = Instant.now())
        validateLessonSlot(items, normalized, ignoreId = candidate.id)?.let { return it }
        items[index] = normalized
        commit()
        return null
    }

    fun remove(id: String) {
        ensureLoaded()
        val removed = items.removeAll { it.id == id }
        if (!removed) return
        deleted = deleted + (id to isoMillis(Instant.now()))
        pruneTombstones()
        commit()
    }

    fun clear() {
        ensureLoaded()
        if (items.isEmpty()) return
        val now = isoMillis(Instant.now())
        val map = LinkedHashMap(deleted)
        for (slot in items) map[slot.id] = now
        deleted = map
        pruneTombstones()
        items.clear()
        commit()
    }

    // ------------------------------------------------------ Eşleşme senkronizasyonu

    /** Eşleşme grubuna gönderilecek canlı ders kayıtları (JSON). */
    fun exportSyncItems(): List<JsonObject> {
        ensureLoaded()
        versionState.value
        return sortLessonSlots(items).map { it.toJson() }
    }

    /**
     * Sunucudan gelen birleştirme sonucunu uygular: yeni kayıtları ekler, daha yeni
     * olanları günceller, silinenleri kaldırır ve silme kayıtlarını günceller.
     */
    fun applySyncMerge(
        add: List<JsonObject>,
        update: List<JsonObject>,
        deleteIds: List<String>,
        tombstones: Map<String, String>,
    ) {
        ensureLoaded()
        var changed = false

        for (id in deleteIds) {
            if (items.removeAll { it.id == id }) changed = true
        }

        val updateById = HashMap<String, JsonObject>()
        for (item in update) {
            val id = item.stringOrNull("id")
            if (!id.isNullOrEmpty()) updateById[id] = item
        }
        if (updateById.isNotEmpty()) {
            for (i in items.indices) {
                val remote = updateById[items[i].id] ?: continue
                val parsed = LessonSlot.fromJson(remote) ?: continue
                items[i] = parsed
                changed = true
            }
        }

        for (item in add) {
            val parsed = LessonSlot.fromJson(item) ?: continue
            if (items.any { it.id == parsed.id }) continue
            if (deleted.containsKey(parsed.id)) continue
            items.add(parsed)
            changed = true
        }

        if (deleted != tombstones) {
            deleted = tombstones
            changed = true
        }
        if (!changed) return
        dedupeInPlace()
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
        deleted = emptyMap()
        loaded = false
        versionState.value++
    }
}
