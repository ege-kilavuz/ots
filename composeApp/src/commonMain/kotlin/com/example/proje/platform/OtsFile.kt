package com.example.proje.platform

import okio.FileSystem
import okio.Path.Companion.toPath

/**
 * Platformdan bağımsız dosya yolu (Android, masaüstü ve iOS).
 *
 * Dosya işlemleri okio üzerinden yapılır; tüm platformlarda aynı davranır.
 */
class OtsFile(val path: String) {
    constructor(parent: OtsFile, child: String) : this(joinPaths(parent.path, child))

    val absolutePath: String get() = path

    val name: String
        get() = path.trimEnd('/', '\\').substringAfterLast('/').substringAfterLast('\\')

    val parent: OtsFile?
        get() {
            val trimmed = path.trimEnd('/', '\\')
            val idx = maxOf(trimmed.lastIndexOf('/'), trimmed.lastIndexOf('\\'))
            if (idx <= 0) return null
            return OtsFile(trimmed.substring(0, idx))
        }

    fun child(relative: String): OtsFile = OtsFile(this, relative)

    fun exists(): Boolean = try {
        FileSystem.SYSTEM.exists(path.toPath())
    } catch (_: Exception) {
        false
    }

    fun mkdirs(): Boolean = try {
        FileSystem.SYSTEM.createDirectories(path.toPath(), mustCreate = false)
        true
    } catch (_: Exception) {
        false
    }

    fun delete(): Boolean = try {
        FileSystem.SYSTEM.delete(path.toPath(), mustExist = false)
        true
    } catch (_: Exception) {
        false
    }

    fun length(): Long = try {
        FileSystem.SYSTEM.metadataOrNull(path.toPath())?.size ?: 0L
    } catch (_: Exception) {
        0L
    }

    /** Son değişiklik zamanı (epoch milisaniye); yoksa 0. */
    fun lastModified(): Long = try {
        FileSystem.SYSTEM.metadataOrNull(path.toPath())?.lastModifiedAtMillis ?: 0L
    } catch (_: Exception) {
        0L
    }

    fun readText(): String =
        FileSystem.SYSTEM.read(path.toPath()) { readUtf8() }

    fun writeText(text: String) {
        FileSystem.SYSTEM.write(path.toPath()) { writeUtf8(text) }
    }

    fun readBytes(): ByteArray =
        FileSystem.SYSTEM.read(path.toPath()) { readByteArray() }

    fun writeBytes(bytes: ByteArray) {
        FileSystem.SYSTEM.write(path.toPath()) { write(bytes) }
    }

    fun copyTo(target: OtsFile, overwrite: Boolean = true): OtsFile {
        if (overwrite) {
            try {
                FileSystem.SYSTEM.delete(target.path.toPath(), mustExist = false)
            } catch (_: Exception) {
            }
        }
        FileSystem.SYSTEM.copy(path.toPath(), target.path.toPath())
        return target
    }

    /** Bu dosyayı (geçici dosya) hedefin yerine taşır. */
    fun moveReplacing(target: OtsFile) {
        try {
            FileSystem.SYSTEM.delete(target.path.toPath(), mustExist = false)
        } catch (_: Exception) {
        }
        try {
            FileSystem.SYSTEM.atomicMove(path.toPath(), target.path.toPath())
        } catch (_: Exception) {
            copyTo(target, overwrite = true)
            delete()
        }
    }

    override fun toString(): String = path

    companion object {
        private fun joinPaths(parentPath: String, childName: String): String {
            val cleanChild = childName.trimStart('/', '\\')
            if (parentPath.isEmpty()) return cleanChild
            return parentPath.trimEnd('/', '\\') + "/" + cleanChild
        }
    }
}
