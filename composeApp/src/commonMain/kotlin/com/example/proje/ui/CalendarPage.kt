package com.example.proje.ui

import com.example.proje.util.*

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.proje.data.HomeworkStore
import com.example.proje.data.ScheduleStore
import com.example.proje.model.Homework
import com.example.proje.service.groupLessonSlots
import com.example.proje.util.dateKey
import com.example.proje.util.daysFromToday
import com.example.proje.util.formatLongDate
import com.example.proje.util.formatMonthYear
import com.example.proje.util.kDayNames
import com.example.proje.util.kShortDayNames
import com.example.proje.util.today
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarPage(
    store: HomeworkStore,
    onOpenDetail: (String) -> Unit,
    onAddForDay: (LocalDate) -> Unit,
    onSeeAll: (HomeworkFilter) -> Unit,
) {
    // Depo sürümüne abone ol.
    store.version
    val schedule = ScheduleStore.instance
    schedule.version
    val scheme = MaterialTheme.colorScheme
    val now = remember { today() }
    var displayedMonth by remember { mutableStateOf(now.withDayOfMonth(1)) }
    var selectedDay by remember { mutableStateOf(now) }
    var celebrationTrigger by remember { mutableStateOf(0) }
    var celebrationMessage by remember { mutableStateOf("") }

    if (store.all.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 170.dp),
            ) {
                CalendarWelcome(
                    onAdd = { onAddForDay(today()) },
                    onAddSamples = { addSampleHomeworks(store) },
                )
            }
        }
        return
    }

    val grouped = remember(store.version) {
        val map = HashMap<String, MutableList<Homework>>()
        for (hw in store.all) {
            map.getOrPut(dateKey(hw.dueDate)) { ArrayList() }.add(hw)
        }
        map
    }
    val selectedItems = store.forDay(selectedDay)
    val isTodaySelected = dateKey(selectedDay) == dateKey(today())
    val todayCount = store.forDay(today()).count { !it.isDone }
    val overdueCount = store.overdue.size
    val upcomingCount = store.pending.count {
        val diff = daysFromToday(it.dueDate)
        diff in 1..7
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 170.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Today,
                    color = todayColor(scheme),
                    count = todayCount,
                    label = "Bugün",
                    onTap = { onSeeAll(HomeworkFilter.TODAY) },
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Warning,
                    color = scheme.error,
                    count = overdueCount,
                    label = "Gecikmiş",
                    onTap = { onSeeAll(HomeworkFilter.OVERDUE) },
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.DateRange,
                    color = scheme.primary,
                    count = upcomingCount,
                    label = "7 günde",
                    onTap = { onSeeAll(HomeworkFilter.WEEK) },
                )
            }
            Spacer(Modifier.height(12.dp))
            MonthCalendar(
                displayedMonth = displayedMonth,
                selectedDay = selectedDay,
                grouped = grouped,
                onDaySelected = { selectedDay = it },
                onMonthChanged = { displayedMonth = it },
                onToday = {
                    val t = today()
                    displayedMonth = t.withDayOfMonth(1)
                    selectedDay = t
                },
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LegendDot(scheme.error, "Gecikmiş")
                LegendDot(todayColor(scheme), "Bugün")
                LegendDot(scheme.primary, "Yaklaşan")
                LegendDot(doneColor(scheme), "Tamamlanan")
            }
            val selectedLessons = schedule.forDay(selectedDay.dayOfWeek.value)
            if (selectedLessons.isNotEmpty()) {
                val selectedLessonBlocks = groupLessonSlots(selectedLessons)
                Spacer(Modifier.height(10.dp))
                OtsCard(padding = PaddingValues(12.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = scheme.primary,
                            )
                            Spacer(Modifier.size(6.dp))
                            Text(
                                "${kDayNames.getOrElse(selectedDay.dayOfWeek.value - 1) { "" }} dersleri",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.W700,
                                    color = scheme.onSurface,
                                ),
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                if (selectedLessonBlocks.size == selectedLessons.size) {
                                    "${selectedLessons.size} ders"
                                } else {
                                    "${selectedLessonBlocks.size} ders • ${selectedLessons.size} saat"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    color = scheme.onSurfaceVariant,
                                ),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LessonChipsRow(selectedLessons)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        formatLongDate(selectedDay),
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, fontWeight = FontWeight.W700),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (selectedItems.isEmpty()) "Bu güne ait ödev yok"
                        else "${selectedItems.size} ödev${if (isTodaySelected) " • Bugün" else ""}",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, color = scheme.onSurfaceVariant),
                    )
                }
                Spacer(Modifier.size(8.dp))
                FilledTonalButton(onClick = { onAddForDay(selectedDay) }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Bu güne ekle")
                }
            }
            Spacer(Modifier.height(10.dp))
            if (selectedItems.isEmpty()) {
                OtsCard(padding = PaddingValues(0.dp)) {
                    EmptyState(
                        icon = Icons.Outlined.EventAvailable,
                        title = "Bu gün boş görünüyor",
                        message = "Seçtiğin güne ödev eklemek için \"Bu güne ekle\" butonunu kullanabilirsin.",
                    )
                }
            } else {
                for (hw in selectedItems) {
                    Box(Modifier.padding(bottom = 10.dp)) {
                        HomeworkCard(
                            homework = hw,
                            onTap = { onOpenDetail(hw.id) },
                            onToggleDone = {
                                val wasDone = hw.isDone
                                store.toggleDone(hw.id)
                                if (!wasDone) {
                                    celebrationMessage = completionCelebrationMessage(store)
                                    celebrationTrigger += 1
                                }
                            },
                            onReschedule = { newDate -> store.rescheduleHomework(hw.id, newDate) },
                        )
                    }
                }
            }
        }
        CelebrationOverlay(
            trigger = celebrationTrigger,
            message = celebrationMessage,
            onFinished = { celebrationTrigger = 0 },
        )
    }
}

/** Henüz hiç ödevi olmayan kullanıcı için sıcak takvim karşılaması. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalendarWelcome(
    onAdd: () -> Unit,
    onAddSamples: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(accentBrush()),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.18f)))),
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.DateRange,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = Color.White,
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Takvimin hazır! 📅",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.W800,
                    color = Color.White,
                ),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "İlk ödevini ekleyince günler renklenmeye başlayacak. Teslim tarihleri, gecikmiş uyarıları ve haftalık planın burada tek bakışta görünecek.",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.5.sp,
                    color = Color.White.copy(alpha = 0.9f),
                    lineHeight = 19.sp,
                ),
            )
            Spacer(Modifier.height(18.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onAdd,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF2B2545),
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("İlk ödevini ekle", fontWeight = FontWeight.W700)
                }
                OutlinedButton(
                    onClick = onAddSamples,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Outlined.Star, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Örnek ödevlerle dene", fontWeight = FontWeight.W700)
                }
            }
        }
    }
    Spacer(Modifier.height(18.dp))
    SectionTitle(Icons.Rounded.DateRange, "Takvimde seni neler bekliyor?")
    Spacer(Modifier.height(10.dp))
    OtsCard(padding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CalendarWelcomeRow(Icons.Rounded.Today, "Bugünün ödevleri", "Bugün teslim edilecekler turuncu vurguyla görünür.")
            CalendarWelcomeRow(Icons.Rounded.Warning, "Gecikmiş uyarısı", "Tarihi geçen ödevler kırmızı işaretlenir, tek dokunuşla erteleyebilirsin.")
            CalendarWelcomeRow(Icons.Outlined.EventAvailable, "Günlük plan", "Bir güne dokun; o güne ait ödevleri gör veya yeni ödev ekle.")
        }
    }
}

@Composable
private fun CalendarWelcomeRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    desc: String,
) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(scheme.primaryContainer.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp), tint = scheme.primary)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.W700))
            Text(
                desc,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, color = scheme.onSurfaceVariant, lineHeight = 17.sp),
            )
        }
    }
}

@Composable
private fun StatCard(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    count: Int,
    label: String,
    onTap: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = modifier.clip(RoundedCornerShape(16.dp)).then(
            if (onTap != null) Modifier.clickable(onClick = onTap) else Modifier,
        ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(color.copy(alpha = 0.13f))
                    .padding(7.dp),
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = color)
            }
            Spacer(Modifier.size(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "$count",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.W800,
                        color = if (count > 0) color else scheme.onSurfaceVariant,
                        lineHeight = 21.sp,
                    ),
                )
                Text(
                    label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, color = scheme.onSurfaceVariant),
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Spacer(Modifier.size(5.dp))
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, color = scheme.onSurfaceVariant))
    }
}

@Composable
fun MonthCalendar(
    displayedMonth: LocalDate,
    selectedDay: LocalDate,
    grouped: Map<String, List<Homework>>,
    onDaySelected: (LocalDate) -> Unit,
    onMonthChanged: (LocalDate) -> Unit,
    onToday: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val first = displayedMonth.withDayOfMonth(1)
    val yearMonth = YearMonth.from(first)
    val daysInMonth = yearMonth.lengthOfMonth()
    val leading = first.dayOfWeek.value - 1 // Pazartesi = 0
    val totalCells = ((leading + daysInMonth + 6) / 7) * 7
    val todayDate = today()
    val selectedKey = dateKey(selectedDay)
    val todayKey = dateKey(todayDate)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onMonthChanged(first.minusMonths(1).withDayOfMonth(1)) }) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Önceki ay")
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        formatMonthYear(first),
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, fontWeight = FontWeight.W700),
                    )
                }
                TextButton(onClick = onToday) { Text("Bugün") }
                IconButton(onClick = { onMonthChanged(first.plusMonths(1).withDayOfMonth(1)) }) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Sonraki ay")
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                for (name in kShortDayNames) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            name,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.W600,
                                color = scheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                for (row in 0 until totalCells / 7) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        for (col in 0 until 7) {
                            val index = row * 7 + col
                            val dayNumber = index - leading + 1
                            if (dayNumber < 1 || dayNumber > daysInMonth) {
                                Spacer(Modifier.weight(1f).aspectRatio(1.15f))
                            } else {
                                val date = LocalDate.of(first.year, first.monthValue, dayNumber)
                                val key = dateKey(date)
                                val items = grouped[key].orEmpty()
                                val isSelected = key == selectedKey
                                val isToday = key == todayKey
                                val shape = RoundedCornerShape(12.dp)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1.15f)
                                        .clip(shape)
                                        .background(if (isSelected) scheme.primary else Color.Transparent)
                                        .then(
                                            if (isToday && !isSelected) {
                                                Modifier.border(1.6.dp, scheme.primary, shape)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .clickable { onDaySelected(date) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            "$dayNumber",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = 14.sp,
                                                fontWeight = if (isSelected || isToday) FontWeight.W700 else FontWeight.W500,
                                                color = when {
                                                    isSelected -> scheme.onPrimary
                                                    isToday -> scheme.primary
                                                    else -> scheme.onSurface
                                                },
                                            ),
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        if (items.isNotEmpty()) {
                                            Row(
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                for (hw in items.take(3)) {
                                                    Box(
                                                        modifier = Modifier
                                                            .padding(horizontal = 1.dp)
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (isSelected) scheme.onPrimary
                                                                else dotColor(hw, scheme),
                                                            ),
                                                    )
                                                }
                                            }
                                        } else {
                                            Spacer(Modifier.height(5.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun dotColor(hw: Homework, scheme: androidx.compose.material3.ColorScheme): Color {
    if (hw.isDone) return doneColor(scheme)
    return subjectColor(hw.subject)
}
