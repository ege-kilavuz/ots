package com.example.proje.ui

import com.example.proje.util.*

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.proje.util.generateQrMatrix

/**
 * QR kodunu Compose Canvas üzerine çizer. Zemin her temada beyaz kalır ki
 * kamera ile okutmak kolay olsun. Modül çevresinde 4 modüllük sessiz bölge bırakılır.
 */
@Composable
fun QrCodeView(
    text: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val matrix = remember(text) { generateQrMatrix(text) }
    if (matrix == null) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(
                "QR kod oluşturulamadı",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    val description = contentDescription ?: "QR kod"
    Canvas(modifier.fillMaxSize().semantics { this.contentDescription = description }) {
        val quietZone = 4f
        val totalModules = matrix.size + quietZone * 2f
        val cell = size.minDimension / totalModules
        if (cell <= 0f) return@Canvas
        val offsetX = (size.width - cell * totalModules) / 2f
        val offsetY = (size.height - cell * totalModules) / 2f
        drawRect(
            color = Color.White,
            topLeft = Offset(offsetX, offsetY),
            size = Size(cell * totalModules, cell * totalModules),
        )
        val dark = Color(0xFF14131A)
        // Alt piksel boşlukları oluşmasın diye modüller hafifçe büyük çizilir.
        val drawSize = Size(cell + 0.4f, cell + 0.4f)
        for (y in 0 until matrix.size) {
            for (x in 0 until matrix.size) {
                if (!matrix.isDark(x, y)) continue
                drawRect(
                    color = dark,
                    topLeft = Offset(
                        offsetX + (x + quietZone) * cell,
                        offsetY + (y + quietZone) * cell,
                    ),
                    size = drawSize,
                )
            }
        }
    }
}
