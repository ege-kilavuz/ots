package com.example.proje.ui

import com.example.proje.util.*

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.proje.data.AccentPalette
import com.example.proje.data.AppSettings
import com.example.proje.data.HomeworkStore
import com.example.proje.data.ScheduleStore
import com.example.proje.model.Homework
import com.example.proje.model.Priority
import com.example.proje.model.QuestionItem
import com.example.proje.model.Reminder
import com.example.proje.model.Subtask
import com.example.proje.model.defaultReminders
import com.example.proje.model.newId
import com.example.proje.service.StatsSummary
import com.example.proje.service.SyncService
import com.example.proje.service.parseQuickAdd
import com.example.proje.service.resolveQuickAddDueDate
import com.example.proje.util.today
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.math.roundToInt

/** Sayfa arka planı için yumuşak vurgu gradyanı. */
@Composable
fun luminousBackground(): Brush {
    val scheme = MaterialTheme.colorScheme
    return androidx.compose.runtime.remember(scheme.primary, scheme.background) {
        Brush.verticalGradient(
            colors = listOf(scheme.primary.copy(alpha = 0.13f), scheme.background, scheme.background),
            startY = 0f,
            endY = 680f,
        )
    }
}

/** Yumuşak salınımlı dekoratif hareket fazı (0..1). Efektler kapalıysa sabit kalır. */
@Composable
fun rememberAmbientPhase(enabled: Boolean): Float {
    if (!enabled) return 0.5f
    val transition = rememberInfiniteTransition(label = "ambient")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "phase",
    )
    return phase
}

/** Saate göre karşılama metni. */
fun greetingText(hour: Int, name: String): String {
    val base = when (hour) {
        in 5..11 -> "Günaydın"
        in 12..17 -> "İyi günler"
        else -> "İyi akşamlar"
    }
    return if (name.isBlank()) "$base 👋" else "$base, $name 👋"
}

/** Gradyan kartların üzerindeki yumuşak dekoratif daireler. */
@Composable
fun AmbientBlobs(
    modifier: Modifier = Modifier,
    phase: Float,
    tint: Color = Color.White,
) {
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(150.dp)
                .graphicsLayer {
                    translationX = 42.dp.toPx() + phase * 16.dp.toPx()
                    translationY = -48.dp.toPx() - phase * 10.dp.toPx()
                }
                .background(tint.copy(alpha = 0.10f), CircleShape),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .size(120.dp)
                .graphicsLayer {
                    translationX = -42.dp.toPx() + phase * 12.dp.toPx()
                    translationY = 40.dp.toPx() - phase * 10.dp.toPx()
                }
                .background(tint.copy(alpha = 0.08f), CircleShape),
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(18.dp)
                .graphicsLayer {
                    translationX = -34.dp.toPx()
                    translationY = -26.dp.toPx() + phase * 12.dp.toPx()
                }
                .background(tint.copy(alpha = 0.22f), CircleShape),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(10.dp)
                .graphicsLayer {
                    translationX = -70.dp.toPx() + phase * 8.dp.toPx()
                    translationY = -34.dp.toPx()
                }
                .background(tint.copy(alpha = 0.28f), CircleShape),
        )
    }
}

/** Karşılama kartındaki çizim: süzülen kontrol listesi ve parıltılar. */
@Composable
fun WelcomeIllustration(modifier: Modifier = Modifier) {
    val palette = LocalAccentPalette.current
    val scheme = MaterialTheme.colorScheme
    val phase = rememberAmbientPhase(AppSettings.instance.livelyAnimations)
    val cardColor = Color.White.copy(alpha = 0.96f)
    val lineColor = scheme.onSurfaceVariant.copy(alpha = 0.26f)
    val checkColors = listOf(palette.gradientStart, palette.gradientEnd, subjectColor("Matematik"))

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val bob = (phase - 0.5f) * 6.dp.toPx()

        drawCircle(
            color = Color.White.copy(alpha = 0.16f),
            radius = w * 0.10f,
            center = Offset(w * 0.12f, h * 0.22f + bob),
        )
        drawCircle(
            color = Color(0xFFFFE082),
            radius = w * 0.055f,
            center = Offset(w * 0.88f, h * 0.18f - bob),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.22f),
            radius = w * 0.04f,
            center = Offset(w * 0.90f, h * 0.78f + bob),
        )

        translate(top = 6.dp.toPx()) {
            rotate(degrees = -5f + phase * 2f, pivot = Offset(w * 0.5f, h * 0.5f)) {
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.14f),
                    topLeft = Offset(w * 0.18f, h * 0.14f),
                    size = Size(w * 0.64f, h * 0.74f),
                    cornerRadius = CornerRadius(w * 0.09f, w * 0.09f),
                )
            }
        }

        translate(top = bob) {
            rotate(degrees = -5f + phase * 2f, pivot = Offset(w * 0.5f, h * 0.5f)) {
                val left = w * 0.18f
                val top = h * 0.14f
                val width = w * 0.64f
                val height = h * 0.74f
                drawRoundRect(
                    color = cardColor,
                    topLeft = Offset(left, top),
                    size = Size(width, height),
                    cornerRadius = CornerRadius(w * 0.09f, w * 0.09f),
                )
                drawRoundRect(
                    color = palette.gradientStart.copy(alpha = 0.28f),
                    topLeft = Offset(left + width * 0.14f, top + height * 0.12f),
                    size = Size(width * 0.46f, height * 0.06f),
                    cornerRadius = CornerRadius(99f, 99f),
                )
                for (i in 0..2) {
                    val cy = top + height * (0.32f + i * 0.21f)
                    val cx = left + width * 0.22f
                    val r = w * 0.052f
                    drawCircle(
                        color = checkColors[i % checkColors.size],
                        radius = r,
                        center = Offset(cx, cy),
                    )
                    val s = r * 0.48f
                    drawLine(
                        color = Color.White,
                        start = Offset(cx - s * 0.6f, cy),
                        end = Offset(cx - s * 0.1f, cy + s * 0.6f),
                        strokeWidth = w * 0.018f,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(cx - s * 0.1f, cy + s * 0.6f),
                        end = Offset(cx + s * 0.8f, cy - s * 0.5f),
                        strokeWidth = w * 0.018f,
                        cap = StrokeCap.Round,
                    )
                    drawRoundRect(
                        color = lineColor,
                        topLeft = Offset(left + width * 0.40f, cy - r * 0.45f),
                        size = Size(width * (0.40f - i * 0.06f), height * 0.045f),
                        cornerRadius = CornerRadius(99f, 99f),
                    )
                    drawRoundRect(
                        color = lineColor.copy(alpha = 0.45f),
                        topLeft = Offset(left + width * 0.40f, cy + r * 0.25f),
                        size = Size(width * (0.28f - i * 0.03f), height * 0.035f),
                        cornerRadius = CornerRadius(99f, 99f),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroChip(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = 0.18f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.W600,
                color = Color.White,
            ),
        )
    }
}

/** Ana sayfa üstündeki canlı özet kartı: karşılama, günün durumu, ilerleme halkası ve seri. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeHero(
    stats: StatsSummary,
    todayItems: List<Homework>,
    onOpenStats: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val phase = rememberAmbientPhase(AppSettings.instance.livelyAnimations)
    val name = SyncService.instance.displayNameValue.trim()
    val greeting = greetingText(LocalTime.now().hour, name)
    val todayTotal = todayItems.size
    val todayDone = todayItems.count { it.isDone }
    val todayPending = todayTotal - todayDone
    val ratio = when {
        todayTotal > 0 -> todayDone.toFloat() / todayTotal
        stats.total > 0 -> stats.completed.toFloat() / stats.total
        else -> 0f
    }
    val animatedRatio by animateFloatAsState(
        targetValue = ratio.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "heroProgress",
    )
    val headline = when {
        todayPending > 0 && stats.overdue > 0 -> "Bugün $todayPending ödev, ${stats.overdue} gecikmiş"
        todayPending > 0 -> "Bugün $todayPending ödev seni bekliyor"
        stats.overdue > 0 -> "${stats.overdue} gecikmiş ödevini tamamla"
        todayTotal > 0 -> "Bugün her şey tamam 🎉"
        stats.pending > 0 -> "Bugün için ödev yok, harika!"
        else -> "Yeni ödev eklemeye hazır mısın?"
    }
    val subline = when {
        todayPending > 0 && stats.overdue > 0 -> "Önce gecikmişleri hallet, ardından bugünkülere geç."
        stats.pending > 0 -> "Toplam ${stats.pending} bekleyen ödev • Seri: ${stats.streakDays} gün"
        stats.completed > 0 -> "Tamamlanan ${stats.completed} ödev • Seri: ${stats.streakDays} gün"
        else -> "Bugünkü planını oluşturmak için ilk ödevini ekle."
    }
    val ringLabel = when {
        todayTotal > 0 -> "Bugün"
        stats.total > 0 -> "Genel"
        else -> "Başla"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(accentBrush()),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.16f)))),
        )
        AmbientBlobs(Modifier.matchParentSize(), phase)
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    greeting,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.W600,
                        color = Color.White.copy(alpha = 0.90f),
                    ),
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable(onClick = onOpenStats)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Outlined.BarChart,
                        contentDescription = "İstatistikler",
                        modifier = Modifier.size(15.dp),
                        tint = Color.White,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "İstatistik",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.W600,
                            color = Color.White,
                        ),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        headline,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.W800,
                            color = Color.White,
                            lineHeight = 26.sp,
                        ),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        subline,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.86f),
                            lineHeight = 18.sp,
                        ),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(modifier = Modifier.size(82.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { animatedRatio },
                            modifier = Modifier.fillMaxSize(),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.25f),
                            strokeWidth = 7.dp,
                            strokeCap = StrokeCap.Round,
                        )
                        Text(
                            "${(animatedRatio * 100).roundToInt()}%",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.W800,
                                color = Color.White,
                            ),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        ringLabel,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.W600,
                            color = Color.White.copy(alpha = 0.85f),
                        ),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                HeroChip("🔥 ${stats.streakDays} gün seri")
                HeroChip("📚 ${stats.pending} bekliyor")
                HeroChip("✅ ${stats.completed} tamamlandı")
                if (stats.weekDue > 0) HeroChip("📅 Bu hafta ${stats.weekDue} teslim")
            }
        }
    }
}

/** Boş uygulamada ilk açılış: karşılama kartı, hızlı başlangıç önerileri ve özellik önizlemeleri. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeHome(
    onAdd: () -> Unit,
    onQuickAdd: (String) -> Unit,
    onAddSamples: () -> Unit,
    onOpenStats: (() -> Unit)? = null,
    quickAddBar: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalAccentPalette.current
    val phase = rememberAmbientPhase(AppSettings.instance.livelyAnimations)
    val name = SyncService.instance.displayNameValue.trim()
    val greeting = greetingText(LocalTime.now().hour, name)
    val samples = listOf(
        "Matematik 20 sayfa yarın 19:00",
        "Fizik raporu cuma 18:00",
        "İngilizce kelime çalışması bugün 20:00",
        "Tarih özet çıkar 3 gün sonra",
    )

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
        AmbientBlobs(Modifier.matchParentSize(), phase)
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        greeting,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.W600,
                            color = Color.White.copy(alpha = 0.88f),
                        ),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Ödevlerin artık düzenli,\nsen sadece başla 🚀",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.W800,
                            color = Color.White,
                            lineHeight = 28.sp,
                        ),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Hatırlatıcılar, grafikli takip, hızlı ekleme ve eşleşme ile ödev takibi çok daha keyifli.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.86f),
                            lineHeight = 18.sp,
                        ),
                    )
                }
                Spacer(Modifier.width(8.dp))
                WelcomeIllustration(Modifier.size(112.dp))
            }
            Spacer(Modifier.height(16.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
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

    if (quickAddBar != null) {
        Spacer(Modifier.height(14.dp))
        quickAddBar()
    }

    Spacer(Modifier.height(18.dp))
    SectionTitle(Icons.Outlined.Star, "Hızlı başla")
    Spacer(Modifier.height(4.dp))
    Text(
        "Bir öneriye dokun; dersi, tarihi ve saati otomatik ayarlayıp hemen ekleyelim:",
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, color = scheme.onSurfaceVariant, lineHeight = 18.sp),
    )
    Spacer(Modifier.height(10.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (sample in samples) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(scheme.primaryContainer.copy(alpha = 0.72f))
                    .border(1.dp, scheme.primary.copy(alpha = 0.20f), RoundedCornerShape(999.dp))
                    .clickable { onQuickAdd(sample) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = scheme.primary,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    sample,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.W600,
                        color = scheme.onSurface,
                    ),
                )
            }
        }
    }

    Spacer(Modifier.height(20.dp))
    SectionTitle(Icons.Outlined.Lightbulb, "Neler yapabilirsin?")
    Spacer(Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FeatureCard(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            icon = Icons.Outlined.NotificationsActive,
            tint = todayColor(scheme),
            title = "Akıllı hatırlatıcılar",
            desc = "Teslimden önce bildirim, erteleme ve sabah özeti",
        )
        FeatureCard(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            icon = Icons.Outlined.BarChart,
            tint = palette.primaryLight,
            title = "Grafikli istatistik",
            desc = "Seri, haftalık grafik ve akıllı çalışma planı",
        )
    }
    Spacer(Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FeatureCard(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            icon = Icons.Outlined.Checklist,
            tint = doneColor(scheme),
            title = "Öncelik & alt görev",
            desc = "Adımlara böl, ilerlemeni çubukla takip et",
        )
        FeatureCard(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            icon = Icons.Outlined.Group,
            tint = scheme.tertiary,
            title = "Eşleşme",
            desc = "Arkadaşlarınla ortak ödev, yorum ve sorumlu paylaşımı",
        )
    }

    if (onOpenStats != null) {
        val settings = AppSettings.instance
        Spacer(Modifier.height(14.dp))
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
                            Icons.Outlined.Lightbulb,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = scheme.primary,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Başlangıç rengini seç",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.W700),
                        )
                        Text(
                            "Tek dokunuşla uygulamanın havasını değiştir; sonra Ayarlar'dan istediğin an güncelleyebilirsin.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, color = scheme.onSurfaceVariant, lineHeight = 16.sp),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    for (palette in AccentPalette.entries) {
                        val selected = settings.accent == palette
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 40.dp else 34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(listOf(palette.gradientStart, palette.gradientEnd)),
                                    )
                                    .then(
                                        if (selected) {
                                            Modifier.border(2.5.dp, scheme.onSurface, CircleShape)
                                        } else {
                                            Modifier.border(1.dp, scheme.outlineVariant.copy(alpha = 0.7f), CircleShape)
                                        },
                                    )
                                    .clickable { settings.updateAccent(palette) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = "${palette.label} seçili",
                                        modifier = Modifier.size(18.dp),
                                        tint = Color.White,
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                palette.label,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = if (selected) FontWeight.W800 else FontWeight.W500,
                                    color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onOpenStats,
                    modifier = Modifier.align(Alignment.End),
                ) { Text("Tüm özelleştirmeler") }
            }
        }
    }
}

@Composable
private fun FeatureCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    tint: Color,
    title: String,
    desc: String,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(scheme.surface)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .padding(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.24f), tint.copy(alpha = 0.08f)))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = tint)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.W700, lineHeight = 17.sp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            desc,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, color = scheme.onSurfaceVariant, lineHeight = 15.sp),
        )
    }
}

/** Liste ve karşılama ekranlarında kullanılan hızlı ekleme çubuğu. */
@Composable
fun QuickAddBar(
    value: String,
    onValueChange: (String) -> Unit,
    onAdd: () -> Unit,
    speechAvailable: Boolean,
    onSpeech: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    OtsCard(modifier = modifier, padding = PaddingValues(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(
                        "Hızlı ekle: Fizik 20 sayfa yarın 19:00",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                        ),
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                trailingIcon = if (speechAvailable) {
                    {
                        IconButton(onClick = onSpeech) {
                            Icon(Icons.Outlined.Mic, contentDescription = "Sesle ekle", tint = scheme.primary)
                        }
                    }
                } else {
                    null
                },
            )
            Spacer(Modifier.size(4.dp))
            IconButton(onClick = onAdd, enabled = value.isNotBlank()) {
                Icon(Icons.Rounded.Add, contentDescription = "Hızlı ekle", tint = scheme.primary)
            }
        }
    }
}

/** Doğal dil metninden ödev oluşturup depoya ekler. Başarılıysa true döner. */
fun addHomeworkFromQuickText(store: HomeworkStore, raw: String): Boolean {
    val parsed = parseQuickAdd(raw, today()) ?: return false
    val reminders = if (parsed.hour != null) {
        listOf(Reminder(0, parsed.hour, parsed.minute ?: 0))
    } else {
        defaultReminders()
    }
    // Metinde açık tarih yoksa teslim tarihi ders programına göre bir sonraki ders günü olur.
    val dueDate = resolveQuickAddDueDate(parsed, parsed.dueDate, ScheduleStore.instance.all)
    store.addHomework(
        Homework(
            id = newId(),
            title = parsed.title,
            subject = parsed.subject,
            dueDate = dueDate,
            reminders = reminders,
        ),
    )
    return true
}

/** İlk kullanımda uygulamayı doldurmak için hazır örnek ödevler. */
fun addSampleHomeworks(store: HomeworkStore) {
    val base = today()
    val zone = TimeZone.currentSystemDefault()
    val samples = listOf(
        Homework(
            id = newId(),
            title = "Matematik • Türev soruları",
            subject = "Matematik",
            dueDate = base,
            note = "Türev kurallarını tekrar et ve karışık test çöz.",
            reminders = emptyList(),
            priority = Priority.HIGH,
            subtasks = listOf(
                Subtask(newId(), "Konu tekrarı", true),
                Subtask(newId(), "20 soru çöz", false),
                Subtask(newId(), "Yanlışları incele", false),
            ),
            questions = listOf(
                QuestionItem(newId(), "Türev tanımı nedir?", "(f(x+h) - f(x)) / h limiti"),
            ),
        ),
        Homework(
            id = newId(),
            title = "Fizik • Deney raporu",
            subject = "Fizik",
            dueDate = base.plusDays(1),
            note = "Serbest düşme deneyi raporunu tamamla.",
            reminders = emptyList(),
            priority = Priority.MEDIUM,
            subtasks = listOf(
                Subtask(newId(), "Deney verilerini topla", true),
                Subtask(newId(), "Grafik çiz", false),
                Subtask(newId(), "Sonuç ve yorum yaz", false),
            ),
        ),
        Homework(
            id = newId(),
            title = "İngilizce • Kelime kartları",
            subject = "İngilizce",
            dueDate = base.plusDays(2),
            note = "Ünite kelimelerini kartlarla tekrar et.",
            reminders = emptyList(),
            priority = Priority.LOW,
            subtasks = listOf(
                Subtask(newId(), "40 kelimeyi tekrar et", false),
                Subtask(newId(), "Kısa cümle kur", false),
            ),
        ),
        Homework(
            id = newId(),
            title = "Tarih • Kurtuluş Savaşı özeti",
            subject = "Tarih",
            dueDate = base.plusDays(5),
            note = "Kronoloji çizelgesiyle birlikte 1 sayfa özet çıkar.",
            reminders = emptyList(),
            priority = Priority.MEDIUM,
        ),
        Homework(
            id = newId(),
            title = "Kimya • Periyodik tablo testi",
            subject = "Kimya",
            dueDate = base,
            note = "Tamamlandı: 20 soruda 18 doğru.",
            reminders = emptyList(),
            isDone = true,
            completedAt = base.atTime(18, 30).atZone(zone),
            priority = Priority.LOW,
            subtasks = listOf(
                Subtask(newId(), "Testi çöz", true),
                Subtask(newId(), "Kontrol et", true),
            ),
        ),
    )
    store.addHomeworks(samples)
}
