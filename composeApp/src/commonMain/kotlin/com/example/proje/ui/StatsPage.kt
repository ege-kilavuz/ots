package com.example.proje.ui

import com.example.proje.util.*

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.proje.data.AccentPalette
import com.example.proje.data.AppSettings
import com.example.proje.data.HomeworkStore
import com.example.proje.data.ScheduleStore
import com.example.proje.data.ThemeMode
import com.example.proje.platform.rememberTextExportLauncher
import com.example.proje.platform.rememberTextImportLauncher
import com.example.proje.platform.shareText
import com.example.proje.service.NotificationService
import com.example.proje.service.StatsSummary
import com.example.proje.service.StudyPlanDay
import com.example.proje.service.buildStatsInsights
import com.example.proje.service.buildStudyPlan
import com.example.proje.service.computeStats
import com.example.proje.util.buildCalendarIcs
import com.example.proje.util.buildWeeklyListText
import com.example.proje.util.buildWeeklyPrintableHtml
import com.example.proje.util.formatLongDate
import com.example.proje.util.formatShortDate
import com.example.proje.util.kShortDayNames
import com.example.proje.util.today
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StatsPage(onBack: () -> Unit) {
    val store = HomeworkStore.instance
    store.version
    val settings = AppSettings.instance
    val scheme = MaterialTheme.colorScheme
    val base = remember { today() }
    val stats = remember(store.version, base) { computeStats(store.all, base) }
    val insights = remember(store.version, base) { buildStatsInsights(stats, base) }
    val plan = remember(store.version, base) { buildStudyPlan(store.all, base) }
    var message by remember { mutableStateOf<String?>(null) }
    var showSummaryTimePicker by remember { mutableStateOf(false) }
    var showScheduleEditor by remember { mutableStateOf(false) }

    val exportBackup = rememberTextExportLauncher { ok, _ ->
        message = if (ok) "JSON yedeği kaydedildi." else "Kaydetme iptal edildi."
    }
    // Not: JSON, ICS ve HTML dışa aktarımları için ayrı başlatıcılar kullanılır ki
    // her biri kendi tamamlanma mesajını göstersin.
    val importBackup = rememberTextImportLauncher { text ->
        if (text != null) {
            message = try {
                val r = store.importBackupJson(text)
                "Yedek içe aktarıldı: ${r.added} yeni, ${r.updated} güncellendi, ${r.skipped} atlandı."
            } catch (e: Exception) {
                e.message ?: "Yedek okunamadı."
            }
        }
    }
    val exportIcs = rememberTextExportLauncher { ok, _ ->
        message = if (ok) "Takvim dosyası (.ics) kaydedildi. Dosyayı takvim uygulamanda açabilirsin."
        else "Kaydetme iptal edildi."
    }
    val exportHtml = rememberTextExportLauncher { ok, _ ->
        message = if (ok) "Haftalık liste (HTML) kaydedildi. Tarayıcıda açıp yazdırabilir ya da PDF olarak kaydedebilirsin."
        else "Kaydetme iptal edildi."
    }

    if (showSummaryTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = settings.dailySummaryHour,
            initialMinute = settings.dailySummaryMinute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showSummaryTimePicker = false },
            title = { Text("Günlük özet saati") },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timeState)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    settings.setDailySummary(true, timeState.hour, timeState.minute)
                    NotificationService.instance.rescheduleDailySummary()
                    showSummaryTimePicker = false
                    message = "Günlük özet saati ${timeState.hour.toString().padStart(2, '0')}:${timeState.minute.toString().padStart(2, '0')} olarak ayarlandı."
                }) { Text("Tamam") }
            },
            dismissButton = {
                TextButton(onClick = { showSummaryTimePicker = false }) { Text("İptal") }
            },
        )
    }

    Scaffold(
        containerColor = scheme.background,
        topBar = {
            TopAppBar(
                title = { Text("İstatistik ve Ayarlar") },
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
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 48.dp),
            ) {
                message?.let { text ->
                    OtsCard(padding = PaddingValues(12.dp), color = scheme.primaryContainer.copy(alpha = 0.55f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                            )
                            TextButton(onClick = { message = null }) { Text("Tamam") }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                SectionTitle(Icons.Outlined.BarChart, "Genel Bakış")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatBox(
                        modifier = Modifier.weight(1f),
                        value = "${stats.pending}",
                        label = "Bekleyen",
                        color = scheme.primary,
                    )
                    StatBox(
                        modifier = Modifier.weight(1f),
                        value = "${stats.completed}",
                        label = "Tamamlanan",
                        color = doneColor(scheme),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatBox(
                        modifier = Modifier.weight(1f),
                        value = "${stats.overdue}",
                        label = "Gecikmiş",
                        color = scheme.error,
                    )
                    StatBox(
                        modifier = Modifier.weight(1f),
                        value = "${stats.total}",
                        label = "Toplam ödev",
                        color = scheme.tertiary,
                    )
                }
                Spacer(Modifier.height(10.dp))
                OtsCard(padding = PaddingValues(14.dp)) {
                    Column {
                        Text(
                            "🔥 Seri: ${stats.streakDays} gün",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.W800),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (stats.streakDays > 0) "Üst üste ödev tamamladığın gün sayısı. Seriyi bozmamak için bugün de bir ödev işaretle!"
                            else "Bugün bir ödev tamamlayarak serini başlat!",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, color = scheme.onSurfaceVariant),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row {
                            InfoStat(
                                modifier = Modifier.weight(1f),
                                value = "${stats.weekCompleted}",
                                label = "Bu hafta tamamlanan",
                            )
                            InfoStat(
                                modifier = Modifier.weight(1f),
                                value = "${stats.monthCompleted}",
                                label = "Bu ay tamamlanan",
                            )
                            InfoStat(
                                modifier = Modifier.weight(1f),
                                value = "${stats.weekDue}",
                                label = "Bu hafta teslim",
                            )
                        }
                        stats.busiestUpcoming?.let { (day, count) ->
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "En yoğun gün: ${formatLongDate(day)} ($count ödev)",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, fontWeight = FontWeight.W600, color = scheme.primary),
                            )
                        }
                    }
                }

                if (insights.isNotEmpty()) {
                    Spacer(Modifier.height(20.dp))
                    SectionTitle(Icons.Outlined.Lightbulb, "Akıllı İçgörüler")
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (insight in insights) {
                            OtsCard(padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(scheme.primaryContainer.copy(alpha = 0.72f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(insight.emoji, style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp))
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            insight.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.W700),
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            insight.detail,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, color = scheme.onSurfaceVariant, lineHeight = 17.sp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
                SectionTitle(Icons.Outlined.Schedule, "Son 7 Gün")
                Spacer(Modifier.height(10.dp))
                Last7DaysChart(stats)

                Spacer(Modifier.height(20.dp))
                SectionTitle(Icons.Outlined.MenuBook, "Derslere Göre Dağılım")
                Spacer(Modifier.height(10.dp))
                if (stats.bySubject.isEmpty()) {
                    OtsCard(padding = PaddingValues(14.dp)) {
                        Text("Henüz veri yok.", style = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurfaceVariant))
                    }
                } else {
                    OtsCard(padding = PaddingValues(14.dp)) {
                        Column {
                            for (item in stats.bySubject) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(subjectColor(item.subject)),
                                    )
                                    Spacer(Modifier.size(8.dp))
                                    Text(
                                        item.subject,
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.W600),
                                    )
                                    Text(
                                        "${item.done}/${item.total}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, color = scheme.onSurfaceVariant),
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { if (item.total == 0) 0f else item.done.toFloat() / item.total },
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
                                    color = subjectColor(item.subject),
                                    trackColor = scheme.surfaceContainerHighest,
                                )
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
                SectionTitle(Icons.Outlined.Schedule, "Akıllı Çalışma Planı")
                Spacer(Modifier.height(4.dp))
                Text(
                    "Bekleyen ödevlerini öncelik ve teslim tarihine göre önümüzdeki 7 güne dağıttık.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, color = scheme.onSurfaceVariant),
                )
                Spacer(Modifier.height(10.dp))
                StudyPlanSection(plan, base)

                Spacer(Modifier.height(20.dp))
                SectionTitle(Icons.Outlined.CalendarMonth, "Ders Programı")
                Spacer(Modifier.height(10.dp))
                ScheduleSettingsCard(ScheduleStore.instance, onOpen = { showScheduleEditor = true })

                Spacer(Modifier.height(20.dp))
                SectionTitle(Icons.Outlined.DarkMode, "Görünüm")
                Spacer(Modifier.height(10.dp))
                OtsCard(padding = PaddingValues(14.dp)) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(settings.accent.gradientStart, settings.accent.gradientEnd),
                                    ),
                                ),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Canlı görünüm",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.W800,
                                            color = Color.White,
                                        ),
                                    )
                                    Text(
                                        "Seçtiğin renk kartlara, grafiklere ve menülere yansır.",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 12.sp,
                                            color = Color.White.copy(alpha = 0.88f),
                                        ),
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    Icons.Outlined.DarkMode,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = Color.White.copy(alpha = 0.9f),
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "Tema",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.W700),
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            for (mode in ThemeMode.entries) {
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = { settings.updateThemeMode(mode) },
                                    label = { Text(mode.label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp)) },
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "Vurgu rengi",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.W700),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Uygulamanın ana rengini ve gradyanlarını kişiselleştir.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, color = scheme.onSurfaceVariant),
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            for (palette in AccentPalette.entries) {
                                FilterChip(
                                    selected = settings.accent == palette,
                                    onClick = { settings.updateAccent(palette) },
                                    label = { Text(palette.label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp)) },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(palette.gradientStart, palette.gradientEnd),
                                                    ),
                                                ),
                                        )
                                    },
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Canlı efektler",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.W700),
                                )
                                Text(
                                    "Karşılama kartındaki parıltılar ve yumuşak hareketler.",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, color = scheme.onSurfaceVariant),
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = settings.livelyAnimations,
                                onCheckedChange = { settings.updateLivelyAnimations(it) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
                SectionTitle(Icons.Outlined.Notifications, "Bildirimler")
                Spacer(Modifier.height(10.dp))
                OtsCard(padding = PaddingValues(14.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Günlük sabah özeti",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.W700),
                                )
                                Text(
                                    "Her sabah bugünkü ve gecikmiş ödevlerini özetler.",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, color = scheme.onSurfaceVariant),
                                )
                            }
                            Switch(
                                checked = settings.dailySummaryEnabled,
                                onCheckedChange = { enabled ->
                                    settings.setDailySummary(enabled)
                                    NotificationService.instance.rescheduleDailySummary()
                                },
                            )
                        }
                        if (settings.dailySummaryEnabled) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(onClick = { showSummaryTimePicker = true }) {
                                Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(8.dp))
                                Text(
                                    "Özet saati: ${settings.dailySummaryHour.toString().padStart(2, '0')}:${settings.dailySummaryMinute.toString().padStart(2, '0')} • Değiştir",
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Android'de hatırlatıcı bildirimlerini 10 dakika veya 1 saat erteleyebilirsin. " +
                                "Ana ekrana ÖTS widget'ı da ekleyebilirsin.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, color = scheme.onSurfaceVariant),
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))
                SectionTitle(Icons.Outlined.Backup, "Yedekleme ve Paylaşım")
                Spacer(Modifier.height(10.dp))
                OtsCard(padding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                exportBackup.save(
                                    "ots-yedek-${base}.json",
                                    "application/json",
                                    store.exportBackupJson(),
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("JSON yedeği dışa aktar")
                        }
                        OutlinedButton(
                            onClick = { importBackup.pick() },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("JSON yedeğinden içe aktar")
                        }
                        OutlinedButton(
                            onClick = {
                                exportIcs.save(
                                    "ots-takvim-${base}.ics",
                                    "text/calendar",
                                    buildCalendarIcs(store.all),
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("Tüm ödevleri takvime aktar (.ics)")
                        }
                        OutlinedButton(
                            onClick = {
                                val ok = shareText(buildWeeklyListText(store.all, base), "ÖTS Ödev Listesi")
                                message = if (ok) "Liste paylaşım penceresi açıldı." else "Paylaşım açılamadı."
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("Bekleyen ödev listesini paylaş")
                        }
                        OutlinedButton(
                            onClick = {
                                exportHtml.save(
                                    "ots-haftalik-${base}.html",
                                    "text/html",
                                    buildWeeklyPrintableHtml(store.all, base),
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("Yazdırılabilir haftalık liste (HTML / PDF)")
                        }
                        Spacer(Modifier.height(2.dp))
                        TextButton(onClick = { onBack() }) {
                            Text("Kapat")
                        }
                    }
                }
            }
        }
    }

    if (showScheduleEditor) {
        ScheduleEditorDialog(onDismiss = { showScheduleEditor = false })
    }
}

@Composable
private fun StatBox(
    modifier: Modifier = Modifier,
    value: String,
    label: String,
    color: Color,
) {
    val scheme = MaterialTheme.colorScheme
    OtsCard(modifier = modifier, padding = PaddingValues(12.dp)) {
        Column(horizontalAlignment = Alignment.Start) {
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.W800,
                    color = color,
                ),
            )
            Text(
                label,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, color = scheme.onSurfaceVariant),
            )
        }
    }
}

@Composable
private fun InfoStat(modifier: Modifier = Modifier, value: String, label: String) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = modifier) {
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.W800))
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, color = scheme.onSurfaceVariant))
    }
}

@Composable
private fun Last7DaysChart(stats: StatsSummary) {
    val scheme = MaterialTheme.colorScheme
    val maxValue = maxOf(
        stats.last7Days.maxOfOrNull { maxOf(it.completed, it.due) } ?: 0,
        1,
    )
    OtsCard(padding = PaddingValues(14.dp)) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().height(120.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                for (day in stats.last7Days) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Text(
                            if (day.completed > 0) "${day.completed}" else "",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.W700, color = doneColor(scheme)),
                        )
                        Box(
                            modifier = Modifier
                                .width(16.dp)
                                .height((6 + (day.completed * 70 / maxValue)).dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (day.completed > 0) doneColor(scheme) else scheme.surfaceContainerHighest),
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (day in stats.last7Days) {
                    Text(
                        kShortDayNames.getOrElse(day.date.dayOfWeek.value - 1) { "" },
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = scheme.onSurfaceVariant),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Son 7 günde tamamlanan ödev sayısı",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, color = scheme.onSurfaceVariant),
            )
        }
    }
}

@Composable
private fun StudyPlanSection(plan: List<StudyPlanDay>, base: LocalDate) {
    val scheme = MaterialTheme.colorScheme
    if (plan.all { it.items.isEmpty() }) {
        OtsCard(padding = PaddingValues(14.dp)) {
            Text(
                "Bekleyen ödev yok; çalışma planı boş. 🎉",
                style = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurfaceVariant),
            )
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (day in plan) {
            if (day.items.isEmpty()) continue
            OtsCard(padding = PaddingValues(12.dp)) {
                Column {
                    Text(
                        when (day.date) {
                            base -> "Bugün"
                            base.plusDays(1) -> "Yarın"
                            else -> formatLongDate(day.date)
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.W800, color = scheme.primary),
                    )
                    Spacer(Modifier.height(6.dp))
                    for (item in day.items) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(subjectColor(item.subject)),
                            )
                            Spacer(Modifier.size(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    item.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.W600),
                                )
                                Text(
                                    "${item.subject.ifBlank { "Genel" }} • Teslim: ${formatShortDate(item.dueDate)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, color = scheme.onSurfaceVariant),
                                )
                            }
                            Text(
                                item.priority.label,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.W700,
                                    color = priorityColor(item.priority),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}
