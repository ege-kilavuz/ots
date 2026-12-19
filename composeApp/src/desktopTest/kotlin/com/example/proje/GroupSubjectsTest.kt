package com.example.proje

import com.example.proje.platform.AppPaths
import com.example.proje.service.SyncException
import com.example.proje.service.SyncService
import com.example.proje.service.kMaxGroupSubjects
import com.example.proje.service.kMaxSubjectLength
import com.example.proje.service.mergeGroupSubjects
import com.example.proje.service.normalizeSubjectName
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GroupSubjectsTest {
    @Test
    fun subjectNameIsTrimmedAndWhitespaceCollapsed() {
        assertEquals("Robotik Kodlama", normalizeSubjectName("  Robotik   Kodlama \t"))
        assertEquals("", normalizeSubjectName("   "))
    }

    @Test
    fun mergeGroupsSubjectsFromBothSidesWithoutDuplicates() {
        val merged = mergeGroupSubjects(
            local = listOf("Yapay Zekâ", "robotik kodlama"),
            remote = listOf("Robotik  Kodlama", "  Satranç ", "matematik"),
        )
        assertEquals(listOf("matematik", "Robotik Kodlama", "Satranç", "Yapay Zekâ"), merged)
    }

    @Test
    fun mergeAcceptsOnlyValidSubjectsUpToLimit() {
        val merged = mergeGroupSubjects(
            local = listOf("", "   ", "a".repeat(kMaxSubjectLength + 1), "Geçerli Ders"),
            remote = emptyList(),
        )
        assertEquals(listOf("Geçerli Ders"), merged)

        val many = (1..(kMaxGroupSubjects + 20)).map { "Ders %03d".format(it) }
        assertEquals(kMaxGroupSubjects, mergeGroupSubjects(many, emptyList()).size)
    }

    @Test
    fun mergeIsOrderIndependent() {
        val a = listOf("Bilişim", "Müzik")
        val b = listOf("Müzik", "Bilişim")
        assertEquals(mergeGroupSubjects(a, b), mergeGroupSubjects(b, a))
    }

    @Test
    fun addingGroupSubjectRequiresMembership() {
        val dir = Files.createTempDirectory("ots-group-subjects-test").toFile()
        AppPaths.setRoot(dir)
        AppPaths.syncFile.writeText("{}", Charsets.UTF_8)
        SyncService.instance.load()

        assertFalse(SyncService.instance.inGroup)
        assertTrue(SyncService.instance.groupSubjects.isEmpty())

        val error = assertFailsWith<SyncException> {
            SyncService.instance.addGroupSubject("Robotik Kodlama")
        }
        assertTrue(error.message.orEmpty().contains("eşleşme grubuna"))
        assertTrue(SyncService.instance.groupSubjects.isEmpty())
    }
}
