package com.example.proje

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MaarifSubjectsTest {
    @Test
    fun subjectListHasNoDuplicatesAndIsReadyForChips() {
        assertEquals(kMaarifSubjects.size, kMaarifSubjects.distinct().size, "Ders listesinde tekrar var")
        assertTrue(kMaarifSubjects.all { it.isNotBlank() && it == it.trim() })
        assertTrue(kMaarifSubjects.size >= kCollapsedSubjectCount)
    }

    @Test
    fun commonMaarifSubjectsArePresent() {
        val expected = listOf(
            "Türkçe",
            "Türk Dili ve Edebiyatı",
            "Matematik",
            "Fen Bilimleri",
            "Fizik",
            "Kimya",
            "Biyoloji",
            "Sosyal Bilgiler",
            "Tarih",
            "Coğrafya",
            "Felsefe",
            "İngilizce",
            "Din Kültürü ve Ahlak Bilgisi",
            "T.C. İnkılap Tarihi ve Atatürkçülük",
            "Almanca",
            "Fransızca",
            "Arapça",
            "Bilişim Teknolojileri ve Yazılım",
            "Teknoloji ve Tasarım",
            "Beden Eğitimi ve Oyun",
            "Beden Eğitimi ve Spor",
            "Görsel Sanatlar",
            "Müzik",
            "Hukuk ve Adalet",
            "Düşünme Eğitimi",
            "Afet Bilinci",
            "Robotik Kodlama",
            "Yapay Zekâ Uygulamaları",
            "Kur'an-ı Kerim",
            "Peygamberimizin Hayatı",
        )
        for (subject in expected) {
            assertTrue(subject in kMaarifSubjects, "Eksik ders: $subject")
        }
    }
}
