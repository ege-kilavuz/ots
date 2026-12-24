package com.example.proje.ui

import com.example.proje.util.*

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.proje.data.AppSettings
import com.example.proje.data.HomeworkStore
import com.example.proje.service.computeStats
import com.example.proje.util.today
import kotlinx.datetime.LocalDate
import kotlin.math.sin
import kotlin.random.Random

/** Ödev tamamlandıktan sonra gösterilecek kısa kutlama mesajını üretir. */
fun completionCelebrationMessage(store: HomeworkStore, base: LocalDate = today()): String {
    store.version
    val stats = computeStats(store.all, base)
    val todayItems = store.forDay(base)
    val todayPending = todayItems.count { !it.isDone }
    return when {
        todayItems.isNotEmpty() && todayPending == 0 -> "Bugünün tüm ödevleri tamam! 🎉"
        stats.streakDays > 1 && stats.streakDays % 7 == 0 -> "${stats.streakDays} günlük seri! Muhteşemsin 🔥"
        stats.streakDays > 1 -> "${stats.streakDays} günlük seri 🔥"
        else -> "Ödev tamamlandı! 🎉"
    }
}

private data class ConfettiPiece(
    val x: Float,
    val delay: Float,
    val fallSpeed: Float,
    val drift: Float,
    val sway: Float,
    val phase: Float,
    val width: Float,
    val height: Float,
    val rotation: Float,
    val color: Color,
)

/** Tamamlama anında kısa süreli konfeti ve tebrik mesajı gösterir. */
@Composable
fun CelebrationOverlay(
    trigger: Int,
    message: String,
    onFinished: () -> Unit,
) {
    if (trigger <= 0) return
    // Canlı efektler kapalıysa animasyon gösterilmez.
    if (!AppSettings.instance.livelyAnimations) {
        LaunchedEffect(trigger) { onFinished() }
        return
    }
    val progress = remember(trigger) { Animatable(0f) }
    LaunchedEffect(trigger) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(durationMillis = 1500, easing = LinearEasing))
        onFinished()
    }
    val palette = remember(trigger) {
        listOf(
            Color(0xFFF59E0B),
            Color(0xFFEC4899),
            Color(0xFF3B82F6),
            Color(0xFF10B981),
            Color(0xFF8B5CF6),
            Color(0xFFF97316),
        )
    }
    val particles = remember(trigger) {
        val rnd = Random(trigger * 7919 + 17)
        List(46) {
            ConfettiPiece(
                x = rnd.nextFloat(),
                delay = rnd.nextFloat() * 0.22f,
                fallSpeed = 0.65f + rnd.nextFloat() * 0.55f,
                drift = (rnd.nextFloat() - 0.5f) * 0.34f,
                sway = 0.35f + rnd.nextFloat() * 0.85f,
                phase = rnd.nextFloat() * 6.28f,
                width = 5f + rnd.nextFloat() * 6f,
                height = 8f + rnd.nextFloat() * 8f,
                rotation = (rnd.nextFloat() - 0.5f) * 900f,
                color = palette[rnd.nextInt(palette.size)],
            )
        }
    }
    val scheme = MaterialTheme.colorScheme
    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val t = progress.value
            val w = size.width
            val h = size.height
            val unit = 1.dp.toPx()
            for (p in particles) {
                val local = ((t - p.delay) / (1f - p.delay)).coerceIn(0f, 1f)
                if (local <= 0f) continue
                val px = w * p.x + p.drift * w * local + sin(local * 7f * p.sway + p.phase) * 14f * unit
                val py = -24f * unit + (h * 0.72f) * p.fallSpeed * local + local * local * 90f * unit
                val alpha = if (t < 0.65f) 1f else ((1f - t) / 0.35f).coerceIn(0f, 1f)
                rotate(degrees = local * p.rotation, pivot = Offset(px, py)) {
                    drawRoundRect(
                        color = p.color.copy(alpha = alpha),
                        topLeft = Offset(px, py),
                        size = Size(p.width * unit, p.height * unit),
                        cornerRadius = CornerRadius(2f * unit, 2f * unit),
                    )
                }
            }
        }
        val bannerAlpha = when {
            progress.value < 0.12f -> (progress.value / 0.12f).coerceIn(0f, 1f)
            progress.value > 0.76f -> ((1f - progress.value) / 0.24f).coerceIn(0f, 1f)
            else -> 1f
        }
        val scale = 0.86f + 0.14f * (progress.value / 0.18f).coerceAtMost(1f)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 86.dp, start = 24.dp, end = 24.dp)
                .graphicsLayer {
                    this.alpha = bannerAlpha
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(999.dp))
                .background(scheme.inverseSurface)
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            Text(
                text = message,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.W800,
                    color = scheme.inverseOnSurface,
                ),
            )
        }
    }
}
