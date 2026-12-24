package com.example.proje.service

import com.example.proje.util.*

import com.example.proje.util.isoMillis
import com.example.proje.util.parseInstantOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.datetime.Instant

/** Eşleşme grubundaki ödev listelerini birleştiren saf (ağ/cihaz bağımsız) fonksiyonlar. */

class SyncMergeResult(
    /** Cihazda olmayan, eklenecek canlı öğeler. */
    val toAdd: List<JsonObject>,
    /** Sunucudaki sürümü cihazdakinden daha yeni olan öğeler. */
    val toUpdate: List<JsonObject>,
    /** Arkadaşın sildiği, cihazdan kaldırılacak öğelerin kimlikleri. */
    val toDeleteIds: List<String>,
    /** Sunucuya yazılacak birleşik liste (canlı öğeler + silme kayıtları). */
    val toPush: List<JsonObject>,
    /** Güncellenmiş yerel silme kayıtları (id -> ISO zaman). */
    val tombstones: Map<String, String>,
    /** Sunucudaki liste ile birleşik liste farklı mı (yazma gerekli mi)? */
    val pushNeeded: Boolean,
)

const val kMaxTombstones = 200

/** Bir eşleşme grubuna eklenebilecek en fazla özel ders sayısı. */
const val kMaxGroupSubjects = 100

/** Grup ders adının en fazla uzunluğu. */
const val kMaxSubjectLength = 60

private val kEpoch: Instant = Instant.EPOCH

private fun ts(value: JsonElement?): Instant {
    if (value is JsonPrimitive && value.isString) {
        return parseInstantOrNull(value.content) ?: kEpoch
    }
    return kEpoch
}

private fun idOf(obj: JsonObject): String {
    val e = obj["id"]
    return if (e is JsonPrimitive && e.isString) e.content else ""
}

private val byId: Comparator<JsonObject> = compareBy { idOf(it) }

/** Anahtarları sıralayarak iki JSON yapısını karşılaştırmak için kararlı (deterministik) bir metin üretir. */
fun canonicalJson(value: JsonElement?): String = when (value) {
    null, is JsonNull -> "null"
    is JsonObject -> {
        val keys = value.keys.sorted()
        keys.joinToString(separator = ",", prefix = "{", postfix = "}") { k ->
            "${quote(k)}:${canonicalJson(value[k])}"
        }
    }
    is JsonArray -> value.joinToString(separator = ",", prefix = "[", postfix = "]") { canonicalJson(it) }
    is JsonPrimitive -> if (value.isString) quote(value.content) else value.content
}

private fun quote(s: String): String = JsonPrimitive(s).toString()

/**
 * Yerel ve sunucudaki eşleşme ödevlerini iki yönlü birleştirir.
 *
 * Kurallar:
 *  * Her öğe için `updatedAt` değeri daha yeni olan sürüm kazanır.
 *  * Silme işlemi de bir zaman damgası taşır; öğe silindikten sonra
 *    düzenlenmişse düzenleme kazanır ve öğe geri gelir.
 *  * Tamamlanma durumu (`isDone`) ve fotoğraf senkronize edilmez.
 */
fun mergeGroupItems(
    localItems: List<JsonObject>,
    remoteItems: List<JsonObject>,
    localTombstones: Map<String, String>,
): SyncMergeResult {
    // 1) Girdileri normalize et.
    val local = LinkedHashMap<String, JsonObject>()
    for (raw in localItems) {
        val id = idOf(raw)
        if (id.isNotEmpty()) local[id] = raw
    }

    val remoteLive = LinkedHashMap<String, JsonObject>()
    val remoteTomb = LinkedHashMap<String, Instant>()
    for (raw in remoteItems) {
        val id = idOf(raw)
        if (id.isEmpty()) continue
        if (raw["deleted"] == JsonPrimitive(true)) {
            val t = ts(raw["updatedAt"])
            val existing = remoteTomb[id]
            if (existing == null || t.isAfter(existing)) remoteTomb[id] = t
        } else {
            val live = JsonObject(raw - "deleted")
            val existing = remoteLive[id]
            if (existing == null || ts(live["updatedAt"]).isAfter(ts(existing["updatedAt"]))) {
                remoteLive[id] = live
            }
        }
    }
    val normalisedRemote = ArrayList<JsonObject>()
    normalisedRemote.addAll(remoteLive.values)
    for ((id, time) in remoteTomb) {
        normalisedRemote.add(
            buildJsonObject {
                put("id", id)
                put("deleted", true)
                put("updatedAt", isoMillis(time))
            },
        )
    }
    normalisedRemote.sortWith(byId)

    // 2) Silme kayıtlarını birleştir (en yeni silme zamanı kazanır).
    val tomb = LinkedHashMap<String, Instant>()
    for ((key, value) in localTombstones) {
        parseInstantOrNull(value)?.let { tomb[key] = it }
    }
    for ((id, time) in remoteTomb) {
        val existing = tomb[id]
        if (existing == null || time.isAfter(existing)) tomb[id] = time
    }

    // 3) Yerel silme kaydı sunucudaki canlı sürümden yeni mi?
    for (id in remoteLive.keys.toList()) {
        val t = tomb[id] ?: continue
        if (t.isBefore(ts(remoteLive[id]!!["updatedAt"]))) {
            tomb.remove(id)
        }
    }

    // 4) Sunucudaki silme kayıtlarına karşı yerel öğeleri kontrol et.
    val toDelete = mutableSetOf<String>()
    for (id in local.keys.toList()) {
        val t = tomb[id] ?: continue
        val localTime = ts(local[id]!!["updatedAt"])
        if (localTime.isAfter(t)) {
            tomb.remove(id)
        } else {
            toDelete.add(id)
            local.remove(id)
        }
    }

    // 5) Canlı öğeleri birleştir.
    val merged = LinkedHashMap<String, JsonObject>()
    val toAdd = ArrayList<JsonObject>()
    val toUpdate = ArrayList<JsonObject>()
    val ids = LinkedHashSet<String>().apply {
        addAll(local.keys)
        addAll(remoteLive.keys)
    }
    for (id in ids) {
        if (tomb.containsKey(id)) continue
        val l = local[id]
        val r = remoteLive[id]
        when {
            l != null && r != null -> {
                if (ts(r["updatedAt"]).isAfter(ts(l["updatedAt"]))) {
                    merged[id] = r
                    toUpdate.add(r)
                } else {
                    merged[id] = l
                }
            }
            l != null -> merged[id] = l
            r != null -> {
                merged[id] = r
                toAdd.add(r)
            }
        }
    }

    // 6) Eski silme kayıtlarını temizle (en fazla kMaxTombstones adet tut).
    if (tomb.size > kMaxTombstones) {
        val entries = tomb.entries.sortedByDescending { it.value }.take(kMaxTombstones)
        tomb.clear()
        for (e in entries) tomb[e.key] = e.value
    }

    // 7) Sunucuya yazılacak listeyi oluştur.
    val toPush = ArrayList<JsonObject>()
    toPush.addAll(merged.values)
    for ((id, time) in tomb) {
        toPush.add(
            buildJsonObject {
                put("id", id)
                put("deleted", true)
                put("updatedAt", isoMillis(time))
            },
        )
    }
    toPush.sortWith(byId)

    val pushNeeded = canonicalJson(JsonArray(toPush)) != canonicalJson(JsonArray(normalisedRemote))

    toAdd.sortWith(byId)
    toUpdate.sortWith(byId)

    return SyncMergeResult(
        toAdd = toAdd,
        toUpdate = toUpdate,
        toDeleteIds = toDelete.toList(),
        toPush = toPush,
        tombstones = tomb.mapValues { isoMillis(it.value) },
        pushNeeded = pushNeeded,
    )
}

/** Ders adını sadeleştirir: baştaki/sondaki boşlukları atar, iç boşlukları teke indirir. */
fun normalizeSubjectName(raw: String): String = raw.trim().replace(Regex("\\s+"), " ")

/**
 * Eşleşme grubuna eklenen özel dersleri birleştirir.
 *
 * Kurallar:
 *  * Adlar sadeleştirilir; boş ya da [kMaxSubjectLength] sınırından uzun olanlar atılır.
 *  * Aynı ders büyük/küçük harf farkıyla birden fazla kez eklenmez.
 *  * Sıra alfabetiktir; böylece iki cihaz aynı kümeden aynı listeyi üretir.
 *  * Toplam en fazla [kMaxGroupSubjects] ders tutulur.
 */
fun mergeGroupSubjects(local: List<String>, remote: List<String>): List<String> {
    val merged = ArrayList<String>()
    for (candidate in remote + local) {
        val name = normalizeSubjectName(candidate)
        if (name.isEmpty() || name.length > kMaxSubjectLength) continue
        if (merged.any { it.equals(name, ignoreCase = true) }) continue
        merged.add(name)
    }
    merged.sortWith(compareBy<String> { it.lowercase() }.thenBy { it })
    return if (merged.size > kMaxGroupSubjects) merged.take(kMaxGroupSubjects) else merged
}
