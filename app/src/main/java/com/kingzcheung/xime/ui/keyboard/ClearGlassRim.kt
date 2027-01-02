package com.kingzcheung.xime.ui.keyboard

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A restrained neutral rim over the translucent keycap, with no refraction or animation. */
internal fun Modifier.clearGlassRim(radius: Dp, dark: Boolean): Modifier = drawWithCache {
    val stroke = 1.dp.toPx().coerceAtMost(size.minDimension)
    val inset = stroke / 2f
    val corners = CornerRadius((radius.toPx().coerceAtMost(size.minDimension / 2f) - inset).coerceAtLeast(0f))
    val edge = Brush.verticalGradient(listOf(
        Color.White.copy(alpha = if (dark) .30f else .72f),
        Color.White.copy(alpha = if (dark) .05f else .20f),
        Color.Black.copy(alpha = if (dark) .14f else .09f),
    ))
    onDrawWithContent {
        if (size.width > stroke && size.height > stroke) {
            drawRoundRect(edge, topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke), cornerRadius = corners,
                style = Stroke(stroke))
        }
        drawContent()
    }
}
