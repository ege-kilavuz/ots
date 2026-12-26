package com.example.proje

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.example.proje.data.AppSettings
import com.example.proje.ui.OtsApp
import com.example.proje.ui.OtsTheme
import kotlinx.browser.document

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    AppSettings.instance.load()
    val container = document.body ?: document.documentElement ?: error("Sayfa gövdesi bulunamadı")
    ComposeViewport(container) {
        OtsTheme { OtsApp() }
    }
}
