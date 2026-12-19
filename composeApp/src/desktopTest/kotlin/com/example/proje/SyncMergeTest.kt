package com.example.proje

import com.example.proje.service.mergeGroupItems
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SyncMergeTest {
    private fun liveItem(
        id: String,
        title: String,
        updatedAt: String,
        addedBy: String = "Ali",
    ): JsonObject = buildJsonObject {
        put("id", id)
        put("title", title)
        put("subject", "Matematik")
        put("dueDate", "2026-12-25")
        put("note", "Sayfa 45-48")
        put("questions", "[]")
        put("reminders", "[]")
        put("addedBy", addedBy)
        put("updatedAt", updatedAt)
    }

    private fun deletedItem(id: String, updatedAt: String): JsonObject = buildJsonObject {
        put("id", id)
        put("deleted", true)
        put("updatedAt", updatedAt)
    }

    private fun ids(items: List<JsonObject>): List<String> =
        items.map { (it["id"] as JsonPrimitive).content }

    @Test
    fun remoteNewItemAddedNoPushNeeded() {
        val result = mergeGroupItems(
            localItems = emptyList(),
            remoteItems = listOf(liveItem("a", "Arkadaşın ödevi", "2026-12-18T10:00:00.000Z")),
            localTombstones = emptyMap(),
        )
        assertEquals(listOf("a"), ids(result.toAdd))
        assertTrue(result.toUpdate.isEmpty())
        assertTrue(result.toDeleteIds.isEmpty())
        assertFalse(result.pushNeeded)
    }

    @Test
    fun localNewItemPushed() {
        val result = mergeGroupItems(
            localItems = listOf(liveItem("a", "Benim ödevim", "2026-12-18T10:00:00.000Z", addedBy = "Ben")),
            remoteItems = emptyList(),
            localTombstones = emptyMap(),
        )
        assertTrue(result.toAdd.isEmpty())
        assertTrue(result.pushNeeded)
        assertEquals("Benim ödevim", (result.toPush.single()["title"] as JsonPrimitive).content)
        assertFalse(result.toPush.single().containsKey("deleted"))
    }

    @Test
    fun newerVersionWins() {
        val older = liveItem("a", "Eski", "2026-12-18T10:00:00.000Z")
        val newer = liveItem("a", "Yeni", "2026-12-18T11:00:00.000Z")

        val remoteNewer = mergeGroupItems(listOf(older), listOf(newer), emptyMap())
        assertEquals("Yeni", (remoteNewer.toUpdate.single()["title"] as JsonPrimitive).content)
        assertFalse(remoteNewer.pushNeeded)

        val localNewer = mergeGroupItems(listOf(newer), listOf(older), emptyMap())
        assertTrue(localNewer.toUpdate.isEmpty())
        assertTrue(localNewer.pushNeeded)
        assertEquals("Yeni", (localNewer.toPush.single()["title"] as JsonPrimitive).content)
    }

    @Test
    fun remoteDeletedRemovedLocally() {
        val result = mergeGroupItems(
            localItems = listOf(liveItem("a", "Silinecek", "2026-12-18T10:00:00.000Z")),
            remoteItems = listOf(deletedItem("a", "2026-12-18T11:00:00.000Z")),
            localTombstones = emptyMap(),
        )
        assertEquals(listOf("a"), result.toDeleteIds)
        assertTrue(result.toAdd.isEmpty())
        assertFalse(result.pushNeeded)
        assertEquals("2026-12-18T11:00:00.000Z", result.tombstones["a"])
    }

    @Test
    fun localDeleteOverridesRemoteLive() {
        val result = mergeGroupItems(
            localItems = emptyList(),
            remoteItems = listOf(liveItem("a", "Hâlâ sunucuda", "2026-12-18T10:00:00.000Z")),
            localTombstones = mapOf("a" to "2026-12-18T12:00:00.000Z"),
        )
        assertTrue(result.toAdd.isEmpty())
        assertTrue(result.toUpdate.isEmpty())
        assertTrue(result.pushNeeded)
        assertTrue(result.toPush.any { (it["id"] as JsonPrimitive).content == "a" && it["deleted"] == JsonPrimitive(true) })
    }

    @Test
    fun remoteEditAfterLocalDeleteRevivesItem() {
        val result = mergeGroupItems(
            localItems = emptyList(),
            remoteItems = listOf(liveItem("a", "Düzenlendi", "2026-12-18T13:00:00.000Z")),
            localTombstones = mapOf("a" to "2026-12-18T12:00:00.000Z"),
        )
        assertEquals("Düzenlendi", (result.toAdd.single()["title"] as JsonPrimitive).content)
        assertFalse(result.tombstones.containsKey("a"))
        assertFalse(result.pushNeeded)
    }

    @Test
    fun localEditAfterRemoteDeleteRevivesItem() {
        val localEdited = liveItem("a", "Yerelde düzenlendi", "2026-12-18T13:00:00.000Z")
        val result = mergeGroupItems(
            localItems = listOf(localEdited),
            remoteItems = listOf(deletedItem("a", "2026-12-18T12:00:00.000Z")),
            localTombstones = emptyMap(),
        )
        assertTrue(result.toDeleteIds.isEmpty())
        assertFalse(result.tombstones.containsKey("a"))
        assertTrue(result.pushNeeded)
        assertTrue(
            result.toPush.any {
                (it["id"] as JsonPrimitive).content == "a" && it["deleted"] != JsonPrimitive(true)
            },
        )
    }

    @Test
    fun identicalStateNeedsNoPush() {
        val items = listOf(
            liveItem("b", "B", "2026-12-18T10:00:00.000Z"),
            liveItem("a", "A", "2026-12-18T10:00:00.000Z"),
        )
        val result = mergeGroupItems(items, items.reversed(), emptyMap())
        assertTrue(result.toAdd.isEmpty())
        assertTrue(result.toUpdate.isEmpty())
        assertTrue(result.toDeleteIds.isEmpty())
        assertFalse(result.pushNeeded)
    }
}
