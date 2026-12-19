package com.example.proje.util

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/** Dart'taki `json['x'] as String?` karşılığı: yalnızca JSON metin değerlerini döndürür. */
fun JsonObject.stringOrNull(key: String): String? {
    val e = this[key] as? JsonPrimitive ?: return null
    return if (e.isString) e.content else null
}

/** Dart'taki `(json['x'] as num?)?.toInt()` karşılığı. */
fun JsonObject.intOrNull(key: String): Int? {
    val e = this[key] as? JsonPrimitive ?: return null
    if (e is JsonNull || e.isString) return null
    return e.content.toIntOrNull()
}

/** Dart'taki `(json['x'] as bool?)` karşılığı. */
fun JsonObject.boolOrNull(key: String): Boolean? {
    val e = this[key] as? JsonPrimitive ?: return null
    if (e is JsonNull || e.isString) return null
    return e.booleanOrNull
}

/** Dart'taki `json['x'] as List?` karşılığı. */
fun JsonObject.arrayOrNull(key: String): JsonArray? = this[key] as? JsonArray

/** Dart'taki `json['x'] as Map?` karşılığı. */
fun JsonObject.objectOrNull(key: String): JsonObject? = this[key] as? JsonObject

/** Nesnenin kopyasını verir; [key] alanı çıkarılmış olur. */
fun JsonObject.without(key: String): JsonObject = JsonObject(this - key)

/** JSON metin değeri olarak [value] ekler (null ise JSON null). */
fun JsonObject.stringOrNullElement(key: String): JsonElement =
    this[key]?.takeIf { it !is JsonNull } ?: JsonNull
