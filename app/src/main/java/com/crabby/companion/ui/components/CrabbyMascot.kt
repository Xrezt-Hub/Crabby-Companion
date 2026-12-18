package com.crabby.companion.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.crabby.companion.ui.theme.LocalCrabbyPalette

@Composable
fun CrabbyMascot(
    size: Dp = 64.dp,
    animate: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalCrabbyPalette.current
    val bobOffset = if (animate) {
        val transition = rememberInfiniteTransition(label = "crabby_bob")
        val y by transition.animateFloat(
            initialValue = -2.5f,
            targetValue = 2.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bob_y"
        )
        y
    } else 0f

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val dy = bobOffset * (h / 100f)

        val shellColor = palette.primary
        val clawColor = palette.primary.copy(alpha = 0.88f)
        val legColor = palette.primary.copy(alpha = 0.65f)
        val bellyColor = Color.White.copy(alpha = 0.16f)
        val darkInk = palette.background

        val legStroke = Stroke(width = w * 0.055f, cap = StrokeCap.Round)
        drawLine(legColor, Offset(w * 0.30f, h * 0.62f + dy), Offset(w * 0.14f, h * 0.72f + dy), strokeWidth = legStroke.width, cap = StrokeCap.Round)
        drawLine(legColor, Offset(w * 0.34f, h * 0.69f + dy), Offset(w * 0.20f, h * 0.82f + dy), strokeWidth = legStroke.width, cap = StrokeCap.Round)
        drawLine(legColor, Offset(w * 0.70f, h * 0.62f + dy), Offset(w * 0.86f, h * 0.72f + dy), strokeWidth = legStroke.width, cap = StrokeCap.Round)
        drawLine(legColor, Offset(w * 0.66f, h * 0.69f + dy), Offset(w * 0.80f, h * 0.82f + dy), strokeWidth = legStroke.width, cap = StrokeCap.Round)

        drawCircle(clawColor, radius = w * 0.12f, center = Offset(w * 0.22f, h * 0.34f + dy))
        drawCircle(darkInk, radius = w * 0.05f, center = Offset(w * 0.25f, h * 0.28f + dy))

        drawCircle(clawColor, radius = w * 0.12f, center = Offset(w * 0.78f, h * 0.34f + dy))
        drawCircle(darkInk, radius = w * 0.05f, center = Offset(w * 0.75f, h * 0.28f + dy))

        drawLine(clawColor, Offset(w * 0.26f, h * 0.42f + dy), Offset(w * 0.34f, h * 0.50f + dy), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
        drawLine(clawColor, Offset(w * 0.74f, h * 0.42f + dy), Offset(w * 0.66f, h * 0.50f + dy), strokeWidth = w * 0.07f, cap = StrokeCap.Round)

        drawRoundRect(
            color = shellColor,
            topLeft = Offset(w * 0.22f, h * 0.34f + dy),
            size = Size(w * 0.56f, h * 0.44f),
            cornerRadius = CornerRadius(w * 0.24f, w * 0.24f)
        )

        drawRoundRect(
            color = bellyColor,
            topLeft = Offset(w * 0.31f, h * 0.52f + dy),
            size = Size(w * 0.38f, h * 0.20f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
        )

        val leftEye = Offset(w * 0.40f, h * 0.48f + dy)
        val rightEye = Offset(w * 0.60f, h * 0.48f + dy)
        drawCircle(darkInk, radius = w * 0.048f, center = leftEye)
        drawCircle(darkInk, radius = w * 0.048f, center = rightEye)
        drawCircle(Color.White, radius = w * 0.018f, center = leftEye - Offset(w * 0.015f, h * 0.015f))
        drawCircle(Color.White, radius = w * 0.018f, center = rightEye - Offset(w * 0.015f, h * 0.015f))

        val smilePath = Path().apply {
            moveTo(w * 0.44f, h * 0.58f + dy)
            quadraticTo(w * 0.50f, h * 0.64f + dy, w * 0.56f, h * 0.58f + dy)
        }
        drawPath(smilePath, color = darkInk, style = Stroke(width = w * 0.032f, cap = StrokeCap.Round))
    }
}
