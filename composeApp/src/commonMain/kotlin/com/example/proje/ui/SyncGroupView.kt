package com.example.proje.ui

import com.example.proje.util.*

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.proje.service.SyncService
import com.example.proje.util.buildGroupQrPayload
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GroupView(
    sync: SyncService,
    name: String,
    onNameChange: (String) -> Unit,
    busy: Boolean,
    onSaveName: () -> Unit,
    onSyncNow: () -> Unit,
    onLeave: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val code = sync.currentGroupCode.orEmpty()
    val qrPayload = remember(code) { buildGroupQrPayload(code) }
    val schedule = com.example.proje.data.ScheduleStore.instance
    schedule.version
    val todayLessons = schedule.forDay(LocalDate.now().dayOfWeek.value)
    val names = sync.memberNames
    val others = sync.otherMemberNames
    val last = sync.lastSyncAtValue

    // Kod kartı
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(scheme.primary, scheme.tertiary)))
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Group, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "Eşleşme kodun",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = scheme.onPrimary.copy(alpha = 0.9f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.W600,
                ),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                code,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineLarge.copy(
                    color = scheme.onPrimary,
                    fontSize = 38.sp,
                    fontWeight = FontWeight.W900,
                    letterSpacing = 6.sp,
                ),
            )
            FilledTonalIconButton(onClick = onCopy) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Kodu kopyala")
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Arkadaşın Eşleşme sekmesindeki \"QR ile katıl\" ile aşağıdaki QR kodu okutabilir ya da kodu elle yazabilir. " +
                "Katıldığında ikiniz de \"Eşleşme Ödevi Ekle\" ile ortak ödev ekleyebilirsiniz.",
            style = MaterialTheme.typography.bodySmall.copy(
                color = scheme.onPrimary.copy(alpha = 0.92f),
                fontSize = 13.sp,
                lineHeight = 18.2.sp,
            ),
        )
    }
    Spacer(Modifier.height(14.dp))

    // QR ile davet
    SyncCardBox {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.QrCode2,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = scheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "QR kodla davet et",
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.W700),
                    )
                    Text(
                        "Arkadaşın kamerayla okutarak birkaç saniyede gruba katılır.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, color = scheme.onSurfaceVariant),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .size(214.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White)
                    .padding(8.dp),
            ) {
                QrCodeView(
                    text = qrPayload,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    contentDescription = "Eşleşme kodu QR kodu: $code",
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Kod: $code",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.W800,
                    letterSpacing = 2.sp,
                    color = scheme.onSurface,
                ),
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onShare,
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 10.dp),
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Paylaş")
                }
                OutlinedButton(
                    onClick = onCopy,
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 10.dp),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Kopyala")
                }
            }
        }
    }
    Spacer(Modifier.height(16.dp))

    // Üyeler
    SyncCardBox {
        Column {
            SyncSectionHeader(Icons.Outlined.Person, "Gruptakiler (${sync.memberCount})")
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                names.forEachIndexed { i, memberName ->
                    val isSelf = i == 0
                    val rawName = sync.displayNameValue.trim().ifEmpty { "Öğrenci" }
                    AssistChip(
                        onClick = {},
                        shape = RoundedCornerShape(999.dp),
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = if (isSelf) scheme.primaryContainer.copy(alpha = 0.6f)
                            else scheme.surfaceContainerHighest.copy(alpha = 0.6f),
                        ),
                        border = null,
                        leadingIcon = {
                            Icon(
                                if (isSelf) Icons.Rounded.Star else Icons.Rounded.Person,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = if (isSelf) scheme.primary else scheme.onSurfaceVariant,
                            )
                        },
                        label = { Text(if (isSelf) "$rawName (sen)" else memberName) },
                    )
                }
            }
            if (others.isEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Henüz kimse katılmadı. Yukarıdaki kodu arkadaşınla paylaş; koda katıldığında burada görünecek.",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            color = scheme.onSurfaceVariant,
                            lineHeight = 16.875.sp,
                        ),
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(14.dp))

    // Adını değiştir
    SyncCardBox {
        Column {
            SyncSectionHeader(Icons.Outlined.Person, "Görünen adın")
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Örn: Ahmet") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(4.dp),
                )
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onSaveName, enabled = !busy) { Text("Güncelle") }
            }
        }
    }
    Spacer(Modifier.height(14.dp))

    // Senkronizasyon durumu
    SyncCardBox {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (sync.isSyncing) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        Icons.Outlined.CloudDone,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = scheme.primary,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "Senkronizasyon",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.W700),
                )
                if (last != null) {
                    Text(
                        "Son: ${formatSyncTime(last)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, color = scheme.onSurfaceVariant),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            val lastError = sync.lastErrorValue
            if (lastError != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(scheme.errorContainer)
                        .padding(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = scheme.onErrorContainer,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        lastError,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            color = scheme.onErrorContainer,
                            lineHeight = 17.55.sp,
                        ),
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
            Text(
                "Ortak ödevler her 15 saniyede bir ve her değişiklikte otomatik olarak eşitlenir. " +
                    "İnternet yokken eklediğin ödevler, bağlantı gelince arkadaşına iletilir.",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp,
                    color = scheme.onSurfaceVariant,
                    lineHeight = 18.2.sp,
                ),
            )
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(
                onClick = onSyncNow,
                enabled = !busy && !sync.isSyncing,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp),
            ) {
                Icon(Icons.Rounded.Sync, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (sync.isSyncing) "Senkronize ediliyor..." else "Şimdi Senkronize Et")
            }
        }
    }
    Spacer(Modifier.height(14.dp))

    // Ortak ders programı
    SyncCardBox {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                    tint = scheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Ortak ders programı",
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.W700),
                    )
                    Text(
                        if (schedule.all.isEmpty()) "Henüz ders eklenmedi"
                        else "${schedule.all.size} ders saati kayıtlı • gruptakilerle eşitlenir",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, color = scheme.onSurfaceVariant),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            if (todayLessons.isNotEmpty()) {
                Text(
                    "Bugünkü dersler",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.W700, color = scheme.onSurfaceVariant),
                )
                Spacer(Modifier.height(6.dp))
                LessonChipsRow(todayLessons)
                Spacer(Modifier.height(8.dp))
            }
            Text(
                "Ders programı gruptaki herkesle ortaktır: bir arkadaşın ders ekleyince, düzenleyince ya da silince " +
                    "sende de güncellenir. Ortak ödev eklerken teslim tarihi bu programdaki bir sonraki ders gününe göre " +
                    "otomatik önerilir. Düzenlemek için İstatistik ve Ayarlar → Ders Programı'nı kullan.",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.5.sp,
                    lineHeight = 17.5.sp,
                    color = scheme.onSurfaceVariant,
                ),
            )
            sync.groupScheduleError?.let { error ->
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(scheme.errorContainer)
                        .padding(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = scheme.onErrorContainer,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        error,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            color = scheme.onErrorContainer,
                            lineHeight = 17.sp,
                        ),
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(14.dp))

    // Bilgi notu
    SyncCardBox(color = scheme.secondaryContainer.copy(alpha = 0.45f)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.Lightbulb,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                    tint = scheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Text("Nasıl çalışır?", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.W700))
            }
            Spacer(Modifier.height(8.dp))
            GroupBullet("Eşleşme ödevleri gruptaki herkeste görünür; biri ekleyince, düzenleyince ya da silince diğerlerinde de güncellenir.")
            GroupBullet("\"Ödev Ekle\" ile eklediğin kişisel ödevler sadece sende kalır. Formda istersen \"Eşleşme ödevi\" türünü seçebilirsin.")
            GroupBullet("\"Tamamlandı\" işareti herkeste ayrı kalır; fotoğraf da ortak ödeve eklenince grubunla paylaşılır.")
            GroupBullet("Fotoğraf, soru-cevaplar ve notlar grup üyeleriyle paylaşılır; eklenen ya da kaldırılan fotoğraf diğerlerine de yansır.")
        }
    }
    Spacer(Modifier.height(16.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        OutlinedButton(onClick = onLeave, enabled = !busy) {
            Icon(Icons.Outlined.Logout, contentDescription = null, tint = scheme.error)
            Spacer(Modifier.width(8.dp))
            Text("Eşleşmeden ayrıl", color = scheme.error)
        }
    }
}

@Composable
private fun GroupBullet(text: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(5.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(scheme.primary),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.2.sp),
        )
    }
}

internal fun formatSyncTime(time: Instant): String {
    val local = time.atZone(TimeZone.currentSystemDefault())
    val now = LocalDate.now()
    val hm = "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
    if (local.year == now.year && local.monthValue == now.monthValue && local.dayOfMonth == now.dayOfMonth) {
        return "bugün $hm"
    }
    return "${local.dayOfMonth.toString().padStart(2, '0')}.${local.monthValue.toString().padStart(2, '0')} $hm"
}
