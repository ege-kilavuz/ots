package com.example.proje.ui

import com.example.proje.util.*

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.proje.service.UpdateService
import com.example.proje.service.UpdateSource
import com.example.proje.service.formatFileSize
import kotlinx.coroutines.launch

/** Uygulama içi güncelleme ekranı: kaynak seçimi, sürüm denetimi, APK indirme/kurulum. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdatePage(onBack: () -> Unit) {
    val update = UpdateService.instance
    update.version
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val busy = update.isChecking || update.isDownloading

    fun toast(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        if (update.release == null && update.error == null && !update.isChecking) {
            update.check()
        }
    }

    fun selectSource(source: UpdateSource) {
        if (busy || update.selectedSource == source) return
        update.setSource(source)
        toast("Güncelleme kaynağı: ${source.label} (${source.repo})")
    }

    Scaffold(
        containerColor = scheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Güncellemeler") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = scheme.surface,
                    scrolledContainerColor = scheme.surface,
                ),
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = scheme.primaryContainer),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.SystemUpdate,
                                contentDescription = null,
                                tint = scheme.onPrimaryContainer,
                                modifier = Modifier.size(26.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Uygulama güncellemeleri",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = scheme.onPrimaryContainer,
                            )
                        }
                        Text(
                            "Yüklü sürüm: ${update.currentVersionName} (versionCode ${update.currentVersionCode})",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onPrimaryContainer,
                        )
                        Text(
                            "GitHub'da yayınlanan sürümleri denetleyip Android'de yeni APK'yı doğrudan uygulama içinden indirebilirsin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onPrimaryContainer,
                        )
                    }
                }

                Text(
                    "Güncelleme kaynağı",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onSurface,
                )
                Text(
                    "Hangi deponun yayınladığı sürümlerden güncelleme almak istediğini seç. Seçimin bu cihazda saklanır.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                for (source in UpdateSource.entries) {
                    val selected = update.selectedSource == source
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !busy) { selectSource(source) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { selectSource(source) },
                            enabled = !busy,
                        )
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 4.dp)
                                .clickable(enabled = !busy) { selectSource(source) },
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) scheme.secondaryContainer else scheme.surface,
                            ),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (selected) scheme.primary else scheme.outlineVariant,
                            ),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    source.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
                                )
                                Text(
                                    source.repo,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                                )
                                Text(
                                    source.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = { scope.launch { update.check() } },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (update.isChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = scheme.onPrimary,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (update.isChecking) "Denetleniyor..." else "Güncellemeleri denetle")
                }

                if (update.error == null && !update.isDownloading) {
                    update.statusMessage?.let { message ->
                        Text(
                            message,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = scheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }

                update.error?.let { message ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = scheme.errorContainer),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = scheme.onErrorContainer,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                message,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onErrorContainer,
                            )
                        }
                    }
                }

                update.release?.let { release ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = scheme.surface),
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Son sürüm",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = scheme.onSurfaceVariant,
                                    )
                                    Text(
                                        release.versionLabel,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = scheme.onSurface,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (update.updateAvailable) scheme.primaryContainer else scheme.secondaryContainer,
                                ) {
                                    Text(
                                        if (update.updateAvailable) "Yeni sürüm" else "Güncel",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (update.updateAvailable) scheme.onPrimaryContainer else scheme.onSecondaryContainer,
                                    )
                                }
                            }
                            if (release.name.isNotBlank() && release.name != release.tag) {
                                Text(
                                    release.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurface,
                                )
                            }
                            if (release.publishedAt.isNotBlank()) {
                                Text(
                                    "Yayınlanma: ${release.publishedAt.take(10)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            if (release.notes.isNotBlank()) {
                                HorizontalDivider(color = scheme.outlineVariant)
                                SelectionContainer {
                                    Text(
                                        release.notes.trim(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = scheme.onSurface,
                                    )
                                }
                            }

                            val apk = update.apkAsset
                            if (update.updateAvailable) {
                                if (apk != null) {
                                    val sizeText = formatFileSize(apk.size)
                                    Text(
                                        "APK: ${apk.name}" + if (sizeText.isNotEmpty()) " ($sizeText)" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                } else {
                                    Text(
                                        "Bu sürümde indirilebilecek bir APK dosyası yok.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.error,
                                    )
                                }
                            }

                            if (update.isDownloading) {
                                if (update.downloadProgress >= 0f) {
                                    LinearProgressIndicator(
                                        progress = { update.downloadProgress.coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                }
                                Text(
                                    if (update.downloadProgress >= 0f) {
                                        "İndiriliyor... %${(update.downloadProgress.coerceIn(0f, 1f) * 100).toInt()}"
                                    } else {
                                        "İndiriliyor..."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }

                            if (update.updateAvailable) {
                                if (update.androidInstallAvailable) {
                                    if (update.downloadedFile == null) {
                                        Button(
                                            onClick = { scope.launch { update.downloadUpdate() } },
                                            enabled = !busy && apk != null,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Icon(
                                                Icons.Outlined.Download,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(if (update.isDownloading) "İndiriliyor..." else "Güncellemeyi indir ve kur")
                                        }
                                    } else {
                                        Button(
                                            onClick = { update.installDownloaded() },
                                            enabled = !update.isDownloading,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Icon(
                                                Icons.Outlined.SystemUpdate,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text("Kurulumu başlat")
                                        }
                                        OutlinedButton(
                                            onClick = { scope.launch { update.downloadUpdate() } },
                                            enabled = !busy,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text("Güncellemeyi yeniden indir")
                                        }
                                    }
                                } else {
                                    Text(
                                        "Masaüstünde güncelleme paketi sürüm sayfasından indirilir.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                            }

                            if (release.htmlUrl.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { update.openReleasePage() },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(
                                        Icons.Outlined.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Sürüm sayfasını aç")
                                }
                            }

                            update.installMessage?.let { message ->
                                Text(
                                    message,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = scheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
