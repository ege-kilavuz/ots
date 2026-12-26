package com.example.proje.platform

import okio.FileSystem
import okio.Path.Companion.toPath

internal actual fun otsFsExists(path: String): Boolean =
    FileSystem.SYSTEM.exists(path.toPath())

internal actual fun otsFsMkdirs(path: String) {
    FileSystem.SYSTEM.createDirectories(path.toPath(), mustCreate = false)
}

internal actual fun otsFsDelete(path: String) {
    FileSystem.SYSTEM.delete(path.toPath(), mustExist = false)
}

internal actual fun otsFsLength(path: String): Long =
    FileSystem.SYSTEM.metadataOrNull(path.toPath())?.size ?: 0L

internal actual fun otsFsLastModified(path: String): Long =
    FileSystem.SYSTEM.metadataOrNull(path.toPath())?.lastModifiedAtMillis ?: 0L

internal actual fun otsFsRead(path: String): ByteArray =
    FileSystem.SYSTEM.read(path.toPath()) { readByteArray() }

internal actual fun otsFsWrite(path: String, bytes: ByteArray) {
    FileSystem.SYSTEM.write(path.toPath()) { write(bytes) }
}

internal actual fun otsFsCopy(from: String, to: String) {
    FileSystem.SYSTEM.copy(from.toPath(), to.toPath())
}

internal actual fun otsFsMove(from: String, to: String) {
    FileSystem.SYSTEM.atomicMove(from.toPath(), to.toPath())
}
