package com.example.proje

/** Uygulamanın kısa adı (logo, başlık, bildirimlerde kullanılır). */
const val kAppName = "ÖTS"

/** Uygulamanın açık adı. */
const val kAppLongName = "Ödev Takip Sistemi"

/**
 * Uygulamayla birlikte gelen sabit Firebase projesi.
 * Kullanıcıların eşleşme özelliği için Project ID / API Key girmesine gerek kalmaz.
 * (Web API anahtarı Firebase için gizli bir değer değildir; erişim Firestore
 * güvenlik kurallarıyla korunur.)
 */
const val kFirebaseProjectId = "ots-odev"
const val kFirebaseApiKey = "AIzaSyDnr82-CZPEZ-0cQMeuSQ4hii-KidxFzh8"

/** Uygulamada sabit bir Firebase projesi tanımlı mı? */
val kHasBuiltInFirebase: Boolean = kFirebaseProjectId.isNotBlank() && kFirebaseApiKey.isNotBlank()

/** Ödev eklerken hızlı seçim için önerilen dersler. */
val kSuggestedSubjects: List<String> = listOf(
    "Matematik",
    "Türkçe",
    "Fen Bilimleri",
    "Sosyal Bilgiler",
    "İngilizce",
    "Din Kültürü",
    "Bilişim Teknolojileri",
    "Beden Eğitimi",
    "Görsel Sanatlar",
    "Müzik",
)
