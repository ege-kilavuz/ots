package com.example.proje.data

import androidx.compose.runtime.mutableStateOf
import com.example.proje.model.Homework
import com.example.proje.model.newId
import com.example.proje.platform.AppPaths
import com.example.proje.service.NotificationService
import com.example.proje.util.arrayOrNull
import com.example.proje.util.dateKey
import com.example.proje.util.daysFromToday
import com.example.proje.util.parseInstantOrNull
import com.example.proje.util.stringOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.time.Instant
import java.time.LocalDate

/** Ödevlerin cihazdaki tek kaynağı. */
class HomeworkStore private constructor() {
    companion object {
        val instance: HomeworkStore by lazy { HomeworkStore() }
    }

    private val items = ArrayList<Homework>()
    private val versionState = mutableStateOf(0)
    val version: Int get() = versionState.value

    private var isLoaded = false
    val loaded: Boolean get() = isLoaded

    /** Yerel bir değişiklik olduğunda çağrılır (eşleşme servisi bunu kullanır). */
    var onLocalMutation: (() -> Unit)? = null

    /** Silinen ödev eşleşme ödeviyse çağrılır. */
    var onGroupHomeworkDeleted: ((Homework) -> Unit)? = null

    /** Tüm ödevler (kopya liste). */
    val all: List<Homework> get() {
        versionState.value
        return items.toList()
    }

    private fun bump() {
        versionState.value++
    }

    private fun notifyAndSync() {
        bump()
        try {
            NotificationService.instance.rescheduleAll(items.toList())
        } catch (_: Exception) {
        }
        onLocalMutation?.invoke()
    }

    private fun persist() {
        try {
            AppPaths.root.mkdirs()
            val data = buildJsonObject {
                put("version", 1)
                put("homeworks", buildJsonArray { items.forEach { add(it.toJson()) } })
            }
            AppPaths.dataFile.writeText(data.toString(), Charsets.UTF_8)
        } catch (e: Exception) {
            println("ÖTS: Veriler kaydedilemedi: $e")
        }
    }

    fun load() {
        if (isLoaded) return
        try {
            AppPaths.root.mkdirs()
            AppPaths.photosDir.mkdirs()
            val file = AppPaths.dataFile
            if (file.exists()) {
                val raw = file.readText(Charsets.UTF_8)
                if (raw.isNotBlank()) {
                    val decoded = Json.parseToJsonElement(raw) as? JsonObject
                    val list = decoded?.arrayOrNull("homeworks")
                    if (list != null) {
                        items.clear()
                        items.addAll(list.mapNotNull { it as? JsonObject }.map { Homework.fromJson(it) })
                    }
                }
            }
        } catch (e: Exception) {
            println("ÖTS: Veriler yüklenemedi: $e")
        }
        isLoaded = true
        bump()
    }

    private fun importPhoto(sourcePath: String): String? {
        return try {
            val source = File(sourcePath)
            var ext = ".jpg"
            val name = source.name
            val dot = name.lastIndexOf('.')
            if (dot >= 0) {
                val candidate = name.substring(dot).lowercase()
                if (candidate.length <= 6) ext = candidate
            }
            val fileName = "img_${newId()}$ext"
            AppPaths.photosDir.mkdirs()
            source.copyTo(File(AppPaths.photosDir, fileName), overwrite = true)
            fileName
        } catch (e: Exception) {
            println("ÖTS: Fotoğraf kopyalanamadı: $e")
            null
        }
    }

    private fun deletePhotoFile(name: String?) {
        if (name == null) return
        try {
            val file = File(AppPaths.photosDir, name)
            if (file.exists()) file.delete()
        } catch (e: Exception) {
            println("ÖTS: Fotoğraf silinemedi: $e")
        }
    }

    /** Fotoğraf adına karşılık gelen dosyayı döndürür (yoksa null). */
    fun photoFile(name: String?): File? {
        if (name.isNullOrEmpty()) return null
        return File(AppPaths.photosDir, name)
    }

    // ---------------------------------------------------------------- Sorgular

    /** Belirli bir gündeki ödevler. Yapılmamışlar üstte, sonra oluşturulma sırası. */
    fun forDay(day: LocalDate): List<Homework> {
        versionState.value
        val key = dateKey(day)
        return items.filter { dateKey(it.dueDate) == key }.sortedWith(
            compareBy<Homework> { it.isDone }.thenBy { it.createdAt },
        )
    }

    /** Henüz tamamlanmamış tüm ödevler, teslim tarihine göre (en yakın önce). */
    val pending: List<Homework>
        get() {
            versionState.value
            return items.filter { !it.isDone }.sortedBy { it.dueDate }
        }

    /** Tamamlanmış ödevler, en yeni teslim tarihi üstte. */
    val completed: List<Homework>
        get() {
            versionState.value
            return items.filter { it.isDone }.sortedByDescending { it.dueDate }
        }

    /** Teslim tarihi geçmiş ve tamamlanmamış ödevler. */
    val overdue: List<Homework>
        get() = pending.filter { daysFromToday(it.dueDate) < 0 }

    /** Belirli bir güne ait ödevlerden yapılmış ve yapılmamış sayısı. */
    fun countsForDay(day: LocalDate): Pair<Int, Int> {
        val key = dateKey(day)
        var pendingCount = 0
        var doneCount = 0
        for (h in items) {
            if (dateKey(h.dueDate) != key) continue
            if (h.isDone) doneCount++ else pendingCount++
        }
        return pendingCount to doneCount
    }

    // -------------------------------------------------------------------- CRUD

    fun addHomework(homework: Homework, photoSourcePath: String? = null) {
        if (photoSourcePath != null) {
            homework.photoName = importPhoto(photoSourcePath)
        }
        items.add(homework)
        notifyAndSync()
        persist()
    }

    fun updateHomework(
        homework: Homework,
        newPhotoSourcePath: String? = null,
        removePhoto: Boolean = false,
    ) {
        val index = items.indexOfFirst { it.id == homework.id }
        if (index < 0) return
        val oldPhoto = items[index].photoName

        if (newPhotoSourcePath != null) {
            val name = importPhoto(newPhotoSourcePath)
            if (name != null) {
                homework.photoName = name
                deletePhotoFile(oldPhoto)
            } else {
                homework.photoName = if (removePhoto) null else oldPhoto
            }
        } else if (removePhoto) {
            homework.photoName = null
            deletePhotoFile(oldPhoto)
        } else {
            homework.photoName = oldPhoto
        }

        items[index] = homework
        notifyAndSync()
        persist()
    }

    fun deleteHomework(id: String) {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return
        val removed = items.removeAt(index)
        deletePhotoFile(removed.photoName)
        if (removed.isGroupHomework) {
            onGroupHomeworkDeleted?.invoke(removed)
        }
        notifyAndSync()
        persist()
    }

    /** Eşleşme grubundan ayrılırken o gruba ait ödevleri cihazdan kaldırır. */
    fun removeGroupHomeworks(groupCode: String) {
        val removed = items.filter { it.groupCode == groupCode }
        if (removed.isEmpty()) return
        for (hw in removed) {
            items.remove(hw)
            deletePhotoFile(hw.photoName)
        }
        bump()
        try {
            NotificationService.instance.rescheduleAll(items.toList())
        } catch (_: Exception) {
        }
        persist()
    }

    /** Eşleşme senkronizasyonundan gelen birleştirme sonucunu uygular. */
    fun applySyncMerge(
        groupCode: String,
        add: List<JsonObject>,
        update: List<JsonObject>,
        deleteIds: List<String>,
    ) {
        var changed = false

        for (id in deleteIds) {
            val index = items.indexOfFirst { it.id == id }
            if (index >= 0) {
                val removed = items.removeAt(index)
                deletePhotoFile(removed.photoName)
                changed = true
            }
        }

        val updateById = HashMap<String, JsonObject>()
        for (item in update) {
            val id = item.stringOrNull("id")
            if (!id.isNullOrEmpty()) updateById[id] = item
        }
        if (updateById.isNotEmpty()) {
            for (hw in items) {
                val remote = updateById[hw.id] ?: continue
                val rawUpdated = remote.stringOrNull("updatedAt") ?: continue
                val remoteTime = parseInstantOrNull(rawUpdated) ?: continue
                if (remoteTime.isAfter(hw.updatedAt)) {
                    hw.applySyncJson(remote)
                    changed = true
                }
            }
        }

        for (item in add) {
            val id = item.stringOrNull("id")
            if (id.isNullOrEmpty()) continue
            if (items.any { it.id == id }) continue
            val merged = buildJsonObject {
                for ((k, v) in item) {
                    if (k != "groupCode" && k != "isDone") put(k, v)
                }
                put("groupCode", groupCode)
                put("isDone", false)
            }
            items.add(Homework.fromJson(merged))
            changed = true
        }

        if (!changed) return
        bump()
        try {
            NotificationService.instance.rescheduleAll(items.toList())
        } catch (_: Exception) {
        }
        persist()
    }

    /** Kimliğe göre ödev bulur (yoksa null). */
    fun findById(id: String): Homework? {
        versionState.value
        return items.firstOrNull { it.id == id }
    }

    /** Belirli bir eşleşme grubuna ait ödevler. */
    fun groupHomeworks(groupCode: String): List<Homework> {
        versionState.value
        return items.filter { it.groupCode == groupCode }
    }

    fun toggleDone(id: String) {
        val hw = items.firstOrNull { it.id == id } ?: return
        hw.isDone = !hw.isDone
        notifyAndSync()
        persist()
    }

    /** Testlerde depoyu sıfırdan yüklemek için. */
    fun resetForTests() {
        items.clear()
        isLoaded = false
        versionState.value++
    }

    fun touchNow(): Instant = Instant.now()
}
