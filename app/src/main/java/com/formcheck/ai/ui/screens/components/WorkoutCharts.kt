package com.formcheck.ai.ui.screens.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcheck.ai.data.RepLog
import com.formcheck.ai.data.WorkoutSessionEntity
import com.formcheck.ai.ui.theme.CoralPrimary
import com.formcheck.ai.ui.theme.ErrorRed
import com.formcheck.ai.ui.theme.Hairline
import com.formcheck.ai.ui.theme.InkText
import com.formcheck.ai.ui.theme.MutedText
import com.formcheck.ai.ui.theme.SuccessGreen
import com.formcheck.ai.ui.theme.SurfaceCard
import com.formcheck.ai.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WorkoutTrendChart(
    sessions: List<WorkoutSessionEntity>,
    modifier: Modifier = Modifier,
    labelColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val textMeasurer = rememberTextMeasurer()
    val sortedSessions = remember(sessions) {
        sessions.sortedBy { it.timestamp }.takeLast(7)
    }

    if (sortedSessions.isEmpty()) {
        Box(
            modifier = modifier
                .background(SurfaceCard, RoundedCornerShape(12.dp))
                .border(1.dp, Hairline, RoundedCornerShape(12.dp))
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Complete workouts to generate trend insights.",
                color = MutedText,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        val paddingLeft = 100f
        val paddingRight = 40f
        val paddingTop = 40f
        val paddingBottom = 80f

        val chartWidth = width - paddingLeft - paddingRight
        val chartHeight = height - paddingTop - paddingBottom

        // Draw horizontal grid lines (50%, 100%)
        val dashedEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)

        // 100% line
        val y100 = paddingTop
        drawLine(
            color = Hairline,
            start = Offset(paddingLeft, y100),
            end = Offset(width - paddingRight, y100),
            strokeWidth = 2f,
            pathEffect = dashedEffect
        )
        drawText(
            textMeasurer = textMeasurer,
            text = "100%",
            style = TextStyle(color = MutedText, fontSize = 10.sp, fontFamily = FontFamily.Monospace),
            topLeft = Offset(10f, y100 - 15f)
        )

        // 50% line
        val y50 = paddingTop + chartHeight / 2f
        drawLine(
            color = Hairline,
            start = Offset(paddingLeft, y50),
            end = Offset(width - paddingRight, y50),
            strokeWidth = 2f,
            pathEffect = dashedEffect
        )
        drawText(
            textMeasurer = textMeasurer,
            text = "50%",
            style = TextStyle(color = MutedText, fontSize = 10.sp, fontFamily = FontFamily.Monospace),
            topLeft = Offset(10f, y50 - 15f)
        )

        // Calculate points
        val points = mutableListOf<Offset>()
        val dateFormat = SimpleDateFormat("MM/dd", Locale.US)

        for (i in sortedSessions.indices) {
            val session = sortedSessions[i]
            val score = session.avgScore.coerceIn(0, 100)

            val x = if (sortedSessions.size > 1) {
                paddingLeft + i * (chartWidth / (sortedSessions.size - 1))
            } else {
                paddingLeft + chartWidth / 2f
            }

            val y = paddingTop + chartHeight - (score / 100f) * chartHeight
            points.add(Offset(x, y))

            // Draw X label (Exercise initial + short date)
            val exerciseInitial = when (session.exercise.lowercase(Locale.US)) {
                "squat" -> "S"
                "pushup" -> "P"
                "lunge" -> "L"
                else -> "W"
            }
            val dateStr = dateFormat.format(Date(session.timestamp))
            val labelText = "$exerciseInitial $dateStr"
            val textLayoutResult = textMeasurer.measure(
                text = labelText,
                style = TextStyle(
                    color = labelColor,
                    fontSize = 9.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            )
            drawText(
                textMeasurer = textMeasurer,
                text = labelText,
                style = TextStyle(
                    color = labelColor,
                    fontSize = 9.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                    textAlign = TextAlign.Center
                ),
                topLeft = Offset(x - textLayoutResult.size.width / 2f, height - paddingBottom + 10f)
            )
        }

        // Draw trend line and gradient area underneath it
        if (points.isNotEmpty()) {
            val path = Path().apply {
                moveTo(points[0].x, points[0].y)
                for (i in 1 until points.size) {
                    lineTo(points[i].x, points[i].y)
                }
            }

            // Fill gradient under the path
            val fillPath = Path().apply {
                addPath(path)
                if (points.size > 1) {
                    lineTo(points.last().x, paddingTop + chartHeight)
                    lineTo(points.first().x, paddingTop + chartHeight)
                } else {
                    // If single point, close from bounds
                    lineTo(points.first().x, paddingTop + chartHeight)
                }
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(CoralPrimary.copy(alpha = 0.25f), Color.Transparent),
                    startY = paddingTop,
                    endY = paddingTop + chartHeight
                )
            )

            // Draw line
            if (points.size > 1) {
                drawPath(
                    path = path,
                    color = CoralPrimary,
                    style = Stroke(
                        width = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            // Draw data dots
            points.forEachIndexed { index, offset ->
                val score = sortedSessions[index].avgScore
                val dotColor = when {
                    score >= 80 -> SuccessGreen
                    score >= 50 -> WarningAmber
                    else -> ErrorRed
                }

                // White outer halo
                drawCircle(
                    color = Color.White,
                    radius = 6.dp.toPx(),
                    center = offset
                )
                // Color point
                drawCircle(
                    color = dotColor,
                    radius = 4.dp.toPx(),
                    center = offset
                )
            }
        }
    }
}

@Composable
fun RepProgressionBarChart(
    repHistory: List<RepLog>,
    modifier: Modifier = Modifier,
    labelColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val textMeasurer = rememberTextMeasurer()

    if (repHistory.isEmpty()) {
        Box(
            modifier = modifier
                .background(SurfaceCard, RoundedCornerShape(12.dp))
                .border(1.dp, Hairline, RoundedCornerShape(12.dp))
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No rep-by-rep progression data logged.",
                color = MutedText,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        val paddingLeft = 40f
        val paddingRight = 20f
        val paddingTop = 20f
        val paddingBottom = 60f

        val chartWidth = width - paddingLeft - paddingRight
        val chartHeight = height - paddingTop - paddingBottom

        // Draw horizontal grid line at 80% (threshold for good form)
        val dashedEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
        val y80 = paddingTop + chartHeight - 0.8f * chartHeight
        drawLine(
            color = SuccessGreen.copy(alpha = 0.3f),
            start = Offset(paddingLeft, y80),
            end = Offset(width - paddingRight, y80),
            strokeWidth = 2f,
            pathEffect = dashedEffect
        )

        val barCount = repHistory.size
        val totalSpacing = chartWidth * 0.3f // 30% of chart width for spacing
        val totalBarWidth = chartWidth * 0.7f // 70% of chart width for bars
        val barWidth = totalBarWidth / barCount
        val spacing = if (barCount > 1) totalSpacing / (barCount - 1) else 0f

        for (i in repHistory.indices) {
            val rep = repHistory[i]
            val score = rep.score.coerceIn(0, 100)

            val x = paddingLeft + i * (barWidth + spacing)
            val barHeight = (score / 100f) * chartHeight
            val y = paddingTop + chartHeight - barHeight

            val color = when {
                score >= 80 -> SuccessGreen
                score >= 50 -> WarningAmber
                else -> ErrorRed
            }

            // Draw full background bar track
            drawRoundRect(
                color = Hairline.copy(alpha = 0.4f),
                topLeft = Offset(x, paddingTop),
                size = Size(barWidth, chartHeight),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )

            // Draw filled bar
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )

            // Label text (R1, R2...)
            val labelText = "R${i + 1}"
            val textLayoutResult = textMeasurer.measure(
                text = labelText,
                style = TextStyle(
                    color = labelColor,
                    fontSize = 8.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            )

            drawText(
                textMeasurer = textMeasurer,
                text = labelText,
                style = TextStyle(
                    color = labelColor,
                    fontSize = 8.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                    textAlign = TextAlign.Center
                ),
                topLeft = Offset(x + (barWidth - textLayoutResult.size.width) / 2f, height - paddingBottom + 10f)
            )
        }
    }
}
