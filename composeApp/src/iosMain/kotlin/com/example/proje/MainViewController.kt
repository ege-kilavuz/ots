package com.example.proje

import androidx.compose.ui.window.ComposeUIViewController
import com.example.proje.data.AppSettings
import com.example.proje.platform.AppEnvironment
import com.example.proje.platform.IosNotificationScheduler
import com.example.proje.ui.OtsApp
import com.example.proje.ui.OtsTheme
import platform.UIKit.UIViewController

fun MainViewController(): UIViewController {
    AppEnvironment.notificationScheduler = IosNotificationScheduler()
    AppSettings.instance.load()
    return ComposeUIViewController {
        OtsTheme { OtsApp() }
    }
}
