package com.kai.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The Mimo mark: an organic red→gold blob on a dark tile, matching the
 * adaptive launcher icon (mipmap-anydpi-v26).
 */
@Composable
fun MimoLogo(
    size: Dp,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Color(0xFF0B0B0D)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val scale = this.size.minDimension / 108f
            val blob = buildMimoBlobPath(scale)

            drawPath(
                path = blob,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFE53935), Color(0xFFF57C00), Color(0xFFFFC400)),
                    start = Offset(36f * scale, 38f * scale),
                    end = Offset(72f * scale, 70f * scale),
                ),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = 6.2f * scale,
                center = Offset(40f * scale, 35f * scale),
            )
        }
    }
}