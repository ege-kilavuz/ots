package com.example.proje

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.example.proje.platform.AppPaths
import com.example.proje.ui.OtsApp
import com.example.proje.ui.OtsTheme
import java.io.File

fun main() {
    val home = System.getProperty("user.home") ?: "."
    AppPaths.setRoot(File(home, "Documents${File.separator}ots_data").absolutePath)
    com.example.proje.data.AppSettings.instance.load()

    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "ÖTS – Ödev Takip Sistemi",
            state = rememberWindowState(width = 480.dp, height = 860.dp),
        ) {
            OtsTheme { OtsApp() }
        }
    }
}
