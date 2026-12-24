package com.example.proje

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.proje.platform.AppPaths
import com.example.proje.platform.PlatformContext
import com.example.proje.service.SyncService
import com.example.proje.ui.OtsApp
import com.example.proje.ui.OtsTheme
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PlatformContext.init(applicationContext)
        AppPaths.setRoot(File(filesDir, "ots_data").absolutePath)
        com.example.proje.data.AppSettings.instance.load()

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }

        setContent {
            OtsTheme { OtsApp() }
        }
    }

    override fun onResume() {
        super.onResume()
        try {
            SyncService.instance.requestSync()
        } catch (_: Exception) {
        }
    }
}
