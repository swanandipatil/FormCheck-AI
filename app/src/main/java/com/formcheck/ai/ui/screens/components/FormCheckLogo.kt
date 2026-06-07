package com.formcheck.ai.ui.screens.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.formcheck.ai.ui.theme.CoralPrimary
import com.formcheck.ai.ui.theme.SuccessGreen

@Composable
fun FormCheckLogo(
    modifier: Modifier = Modifier.size(28.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // 1. Draw head (representing human presence/focus)
        val headRadius = w * 0.14f
        val headCenter = Offset(w * 0.45f, h * 0.28f)
        drawCircle(
            color = CoralPrimary,
            radius = headRadius,
            center = headCenter
        )

        // 2. Draw spine/body line (representing perfect upright alignment)
        val bodyStart = Offset(w * 0.45f, h * 0.42f)
        val bodyEnd = Offset(w * 0.45f, h * 0.70f)
        drawLine(
            color = CoralPrimary,
            start = bodyStart,
            end = bodyEnd,
            strokeWidth = w * 0.08f,
            cap = StrokeCap.Round
        )

        // 3. Draw a SuccessGreen checkmark indicating correct form check
        // Left short leg of check starts slightly lower-left, apex is at the hip/center, right long leg rises to the right
        val checkStart = Offset(w * 0.20f, h * 0.58f)
        val checkCorner = Offset(w * 0.40f, h * 0.78f)
        val checkEnd = Offset(w * 0.85f, h * 0.32f)

        val path = Path().apply {
            moveTo(checkStart.x, checkStart.y)
            lineTo(checkCorner.x, checkCorner.y)
            lineTo(checkEnd.x, checkEnd.y)
        }

        drawPath(
            path = path,
            color = SuccessGreen,
            style = Stroke(
                width = w * 0.09f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}
