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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.proje.data.HomeworkStore
import com.example.proje.data.ScheduleStore
import com.example.proje.kMaarifSubjects
import com.example.proje.model.LessonSlot
import com.example.proje.model.kMaxLessonPeriod
import com.example.proje.model.newId
import com.example.proje.service.SyncService
import com.example.proje.service.foldTurkish
import com.example.proje.service.groupLessonSlots
import com.example.proje.util.kDayNames
import com.example.proje.util.today
import kotlinx.datetime.LocalDate

/**
 * Tam ekran ders programı düzenleyicisi. Ödev formundan ya da İstatistik ve Ayarlar
 * ekranından açılır; formun üzerinde açıldığı için formdaki yarım kalan giriş kaybolmaz.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleEditorDialog(onDismiss: () -> Unit) {
    val schedule = ScheduleStore.instance
    val store = HomeworkStore.instance
    val sync = SyncService.instance
    schedule.version
    store.version
    sync.version
    val scheme = MaterialTheme.colorScheme
    val inGroup = sync.inGroup

    var showSlotDialog by remember { mutableStateOf(false) }
    var editingSlot by remember { mutableStateOf<LessonSlot?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    // Ders önerileri: programdaki dersler + Maarif listesi + grup dersleri + ödevlerde geçen dersler.
    val subjectSuggestions = remember(schedule.version, store.version, sync.version) {
        val seen = HashSet<String>()
        val result = ArrayList<String>()
        val candidates = ArrayList<String>()
        candidates.addAll(schedule.subjects())
        candidates.addAll(sync.groupSubjects)
        candidates.addAll(store.all.map { it.subject.trim() })
        candidates.addAll(kMaarifSubjects)
        for (item in candidates) {
            val clean = item.trim().replace(Regex("\\s+"), " ")
            if (clean.isEmpty()) continue
            if (seen.add(foldTurkish(clean))) result.add(clean)
        }
        result
    }

    if (confirmClear) {
        ConfirmDialog(
            title = "Ders programı temizlensin mi?",
            message = "Programdaki tüm dersler silinir. Ödevler ve teslim tarihleri etkilenmez; " +
                "yalnızca yeni ödevlerde otomatik tarih önerisi artık kullanılmaz.",
            confirmLabel = "Temizle",
            confirmColor = scheme.error,
            onDismiss = { confirmClear = false },
            onConfirm = {
                confirmClear = false
                schedule.clear()
            },
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = scheme.background) {
            Scaffold(
                containerColor = scheme.background,
                topBar = {
                    TopAppBar(
                        title = { Text("Ders Programı") },
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Rounded.Close, contentDescription = "Kapat")
                            }
                        },
                        actions = {
                            if (schedule.all.isNotEmpty()) {
                                TextButton(onClick = { confirmClear = true }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Temizle")
                                }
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
                            .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 40.dp),
                    ) {
                        OtsCard(padding = PaddingValues(14.dp), color = scheme.primaryContainer.copy(alpha = 0.5f)) {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    Icons.Outlined.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = scheme.primary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Haftalık ders programını gir. Aynı ders haftada birden fazla güne ve/veya aynı gün " +
                                        "birden fazla ders saatine eklenebilir (ör. blok ders için eklerken birden fazla saat seç). " +
                                        "Ödev eklerken ders adını seçtiğinde teslim tarihi otomatik olarak o dersin bir sonraki " +
                                        "gününe ayarlanır (bugünden sonraki ilk ders günü). Tarihi istersen elle değiştirebilirsin.",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.sp,
                                        lineHeight = 18.2.sp,
                                        color = scheme.onSurfaceVariant,
                                    ),
                                )
                            }
                        }
                        if (inGroup) {
                            Spacer(Modifier.height(10.dp))
                            OtsCard(
                                padding = PaddingValues(14.dp),
                                color = scheme.tertiaryContainer.copy(alpha = 0.55f),
                            ) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Icon(
                                        Icons.Outlined.Groups,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = scheme.onTertiaryContainer,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "Eşleşme grubunun (${sync.currentGroupCode}) ders programı ortaktır: burada " +
                                            "eklediğin, düzenlediğin ya da sildiğin dersler gruptaki arkadaşlarına da eşitlenir. " +
                                            "Arkadaşının eklediği dersler sana geldiğinde ödev formundaki otomatik teslim " +
                                            "tarihi de o programa göre hesaplanır.",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 13.sp,
                                            lineHeight = 18.2.sp,
                                            color = scheme.onTertiaryContainer,
                                        ),
                                    )
                                }
                            }
                        }
                        sync.groupScheduleError?.let { error ->
                            Spacer(Modifier.height(8.dp))
                            OtsCard(padding = PaddingValues(12.dp), color = scheme.errorContainer) {
                                Text(
                                    error,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.5.sp,
                                        lineHeight = 17.sp,
                                        color = scheme.onErrorContainer,
                                    ),
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        FilledTonalButton(
                            onClick = {
                                editingSlot = null
                                showSlotDialog = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 12.dp),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Ders ekle")
                        }
                        Spacer(Modifier.height(14.dp))

                        if (schedule.all.isEmpty()) {
                            OtsCard(padding = PaddingValues(0.dp)) {
                                EmptyState(
                                    icon = Icons.Outlined.CalendarMonth,
                                    title = "Henüz ders yok",
                                    message = "Örneğin Pazartesi 1. derse Matematik ekle; Matematik ödevi eklerken " +
                                        "teslim tarihi otomatik olarak bir sonraki Pazartesi'ye ayarlanır.",
                                )
                            }
                        } else {
                            for (day in 1..7) {
                                val daySlots = schedule.forDay(day)
                                if (daySlots.isEmpty()) continue
                                Text(
                                    kDayNames.getOrElse(day - 1) { "" },
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.W700,
                                        color = scheme.primary,
                                    ),
                                )
                                Spacer(Modifier.height(6.dp))
                                OtsCard(padding = PaddingValues(0.dp)) {
                                    Column {
                                        daySlots.forEachIndexed { index, slot ->
                                            if (index > 0) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 14.dp)
                                                        .height(1.dp)
                                                        .background(scheme.outlineVariant.copy(alpha = 0.5f)),
                                                )
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 12.dp, top = 6.dp, end = 4.dp, bottom = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                val subjectAccent = subjectColor(slot.subject)
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(subjectAccent.copy(alpha = 0.16f)),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        "${slot.period}.",
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.W800,
                                                            color = subjectAccent,
                                                        ),
                                                    )
                                                }
                                                Spacer(Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        slot.subject,
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontSize = 15.sp,
                                                            fontWeight = FontWeight.W600,
                                                        ),
                                                    )
                                                    val detail = buildString {
                                                        append(slot.periodLabel)
                                                        if (slot.room.isNotBlank()) append(" • ${slot.room}")
                                                    }
                                                    Text(
                                                        detail,
                                                        style = MaterialTheme.typography.bodySmall.copy(
                                                            fontSize = 12.sp,
                                                            color = scheme.onSurfaceVariant,
                                                        ),
                                                    )
                                                }
                                                IconButton(onClick = {
                                                    editingSlot = slot
                                                    showSlotDialog = true
                                                }) {
                                                    Icon(
                                                        Icons.Outlined.Edit,
                                                        contentDescription = "${slot.subject} dersini düzenle",
                                                        tint = scheme.onSurfaceVariant,
                                                    )
                                                }
                                                IconButton(onClick = { schedule.remove(slot.id) }) {
                                                    Icon(
                                                        Icons.Outlined.Delete,
                                                        contentDescription = "${slot.subject} dersini sil",
                                                        tint = scheme.error,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSlotDialog) {
        LessonSlotDialog(
            initial = editingSlot,
            subjectSuggestions = subjectSuggestions,
            onDismiss = {
                showSlotDialog = false
                editingSlot = null
            },
            onSave = { candidates ->
                val error = if (editingSlot == null) schedule.addMany(candidates) else schedule.update(candidates.first())
                if (error == null) {
                    showSlotDialog = false
                    editingSlot = null
                }
                error
            },
            onDelete = editingSlot?.let { slot ->
                {
                    schedule.remove(slot.id)
                    showSlotDialog = false
                    editingSlot = null
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LessonSlotDialog(
    initial: LessonSlot?,
    subjectSuggestions: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<LessonSlot>) -> String?,
    onDelete: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val editing = initial != null
    var subject by remember { mutableStateOf(initial?.subject ?: "") }
    var day by remember { mutableStateOf(initial?.dayOfWeek ?: 1) }
    var periods by remember { mutableStateOf(setOf(initial?.period ?: 1)) }
    var room by remember { mutableStateOf(initial?.room ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    val typed = subject.trim()
    val matches = remember(typed, subjectSuggestions) {
        if (typed.isEmpty()) {
            subjectSuggestions.take(8)
        } else {
            val key = foldTurkish(typed)
            subjectSuggestions.filter { foldTurkish(it).contains(key) && !it.equals(typed, ignoreCase = true) }.take(8)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing) "Dersi düzenle" else "Ders ekle") },
        text = {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = subject,
                    onValueChange = {
                        subject = it
                        if (error != null) error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Ders adı") },
                    placeholder = { Text("Örn: Matematik") },
                    leadingIcon = { Icon(Icons.Outlined.MenuBook, contentDescription = null) },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { message -> { Text(message) } },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(8.dp),
                )
                if (matches.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for (item in matches) {
                            FilterChip(
                                selected = typed.equals(item, ignoreCase = true),
                                onClick = {
                                    subject = item
                                    if (error != null) error = null
                                },
                                label = { Text(item, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp)) },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Gün",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.W700),
                )
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    for (d in 1..7) {
                        FilterChip(
                            selected = day == d,
                            onClick = { day = d },
                            label = {
                                Text(
                                    kDayNames.getOrElse(d - 1) { "" },
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                )
                            },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Ders saati",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.W700),
                    )
                    if (!editing) {
                        Text(
                            if (periods.size > 1) "${periods.size} saat seçili" else "Birden fazla seçilebilir",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, color = scheme.primary),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    for (p in 1..kMaxLessonPeriod) {
                        val selected = p in periods
                        FilterChip(
                            selected = selected,
                            onClick = {
                                error = null
                                if (editing) {
                                    periods = setOf(p)
                                } else {
                                    // Aynı ders aynı gün birden fazla saatte olabilir (blok ders).
                                    periods = if (selected) {
                                        if (periods.size > 1) periods - p else periods
                                    } else {
                                        periods + p
                                    }
                                }
                            },
                            label = { Text("$p", style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp)) },
                        )
                    }
                }
                if (!editing) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Aynı ders birden fazla saat sürüyorsa saatleri birlikte seç; her saat ayrı kayıt olarak eklenir.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, color = scheme.onSurfaceVariant, lineHeight = 16.sp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it.take(40) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Derslik / sınıf (isteğe bağlı)") },
                    placeholder = { Text("Örn: A-101") },
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val candidates = periods.sorted().map { p ->
                        LessonSlot(
                            id = initial?.id ?: newId(),
                            dayOfWeek = day,
                            period = p,
                            subject = subject,
                            room = room,
                        )
                    }
                    val result = onSave(candidates)
                    if (result != null) error = result
                },
            ) { Text(if (editing) "Kaydet" else if (periods.size > 1) "Ekle (${periods.size})" else "Ekle") }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = scheme.error),
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sil")
                    }
                }
                TextButton(onClick = onDismiss) { Text("Vazgeç") }
            }
        },
    )
}

/** Ana ekranlarda kullanılacak kısa özet: "12 ders saati kayıtlı • Bugün: 3-5. Matematik, Fizik". */
@Composable
fun scheduleSummaryLine(schedule: ScheduleStore, today: LocalDate): String {
    schedule.version
    val all = schedule.all
    if (all.isEmpty()) return "Henüz ders eklenmedi"
    val todayBlocks = groupLessonSlots(schedule.forDay(today.dayOfWeek.value))
    val lessonText = "${all.size} ders saati kayıtlı"
    return if (todayBlocks.isEmpty()) "$lessonText • Bugün ders yok"
    else "$lessonText • Bugün: ${todayBlocks.joinToString(", ") { it.summaryLabel }}"
}

/** İstatistik ve Ayarlar ekranındaki ders programı kartı. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScheduleSettingsCard(schedule: ScheduleStore, onOpen: () -> Unit) {
    schedule.version
    val scheme = MaterialTheme.colorScheme
    val base = remember { today() }
    val todaySlots = schedule.forDay(base.dayOfWeek.value)
    OtsCard(padding = PaddingValues(14.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = scheme.primary,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Haftalık ders programı",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.W700),
                    )
                    Text(
                        scheduleSummaryLine(schedule, base),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, color = scheme.onSurfaceVariant),
                    )
                }
            }
            if (todaySlots.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                LessonChipsRow(todaySlots)
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.EditCalendar, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (schedule.all.isEmpty()) "Ders programı ekle" else "Ders programını düzenle")
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Ödev eklerken ders adını seçtiğinde teslim tarihi otomatik olarak o dersin bir sonraki gününe ayarlanır.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, color = scheme.onSurfaceVariant, lineHeight = 16.sp),
            )
        }
    }
}

/**
 * Bir günün derslerini ana ekranlarda gösterir. Üst üste (ardışık saatlerde) gelen
 * aynı ders tek blokta "3-5. ders" olarak birleştirilir; bloklar ders saatine göre
 * alt alta listelenir. Ekran okuyucular için her satır tek bir açıklama olarak okunur.
 */
@Composable
internal fun LessonChipsRow(slots: List<LessonSlot>, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val blocks = remember(slots) { groupLessonSlots(slots) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (block in blocks) {
            val accent = subjectColor(block.subject)
            val subtitle = buildString {
                if (block.isRange) {
                    append("${block.periodCount} saat")
                }
                if (block.room.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append(block.room)
                }
            }
            val spoken = buildString {
                append(block.periodLessonLabel)
                append(", ")
                append(block.subject)
                if (block.isRange) append(", ${block.periodCount} saat")
                if (block.room.isNotBlank()) {
                    append(", derslik ")
                    append(block.room)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.12f))
                    .semantics(mergeDescendants = true) { contentDescription = spoken }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.18f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        block.periodLessonLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.W800,
                            color = accent,
                        ),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        block.subject,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.W600,
                            color = scheme.onSurface,
                        ),
                    )
                    if (subtitle.isNotEmpty()) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.5.sp,
                                color = scheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        }
    }
}
