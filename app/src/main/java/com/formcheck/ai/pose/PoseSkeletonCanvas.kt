package com.formcheck.ai.pose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import com.formcheck.ai.domain.Point3D
import com.formcheck.ai.domain.analyzers.FormState

@Composable
fun PoseSkeletonCanvas(
    landmarks: List<Point3D>,
    formState: FormState?,
    srcWidth: Int,
    srcHeight: Int,
    isFrontCamera: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (landmarks.isEmpty() || srcWidth == 0 || srcHeight == 0) return

    val connections = listOf(
        Pair(11, 12), Pair(11, 13), Pair(13, 15), Pair(12, 14), Pair(14, 16), // arms
        Pair(11, 23), Pair(12, 24), Pair(23, 24),                            // torso
        Pair(23, 25), Pair(25, 27), Pair(24, 26), Pair(26, 28),              // legs
        Pair(27, 31), Pair(28, 32)                                            // feet
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val canvasWidth = size.width
        val canvasHeight = size.height

        val scaleX = canvasWidth / srcWidth.toFloat()
        val scaleY = canvasHeight / srcHeight.toFloat()
        val scale = maxOf(scaleX, scaleY)

        val dx = (canvasWidth - srcWidth * scale) / 2f
        val dy = (canvasHeight - srcHeight * scale) / 2f

        fun getScreenOffset(pt: Point3D): Offset {
            var x = pt.x * scale + dx
            val y = pt.y * scale + dy
            if (isFrontCamera) {
                x = canvasWidth - x
            }
            return Offset(x, y)
        }

        // Draw connections
        connections.forEach { (a, b) ->
            if (a < landmarks.size && b < landmarks.size) {
                val lmA = landmarks[a]
                val lmB = landmarks[b]
                if (lmA.visibility > 0.5f && lmB.visibility > 0.5f) {
                    val ptA = getScreenOffset(lmA)
                    val ptB = getScreenOffset(lmB)

                    val colorHex = formState?.jointColors?.get(getJointGroup(a, b)) ?: "#888888"
                    val color = try {
                        Color(android.graphics.Color.parseColor(colorHex))
                    } catch (e: Exception) {
                        Color.Gray
                    }

                    drawLine(
                        color = color,
                        start = ptA,
                        end = ptB,
                        strokeWidth = 8f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // Draw joint dots
        landmarks.forEachIndexed { i, lm ->
            if (lm.visibility > 0.5f) {
                val pt = getScreenOffset(lm)
                val colorHex = formState?.jointColors?.get(getJointGroup(i, i)) ?: "#888888"
                val color = try {
                    Color(android.graphics.Color.parseColor(colorHex))
                } catch (e: Exception) {
                    Color.Gray
                }

                drawCircle(
                    color = color,
                    radius = 12f,
                    center = pt
                )
            }
        }
    }
}

private fun getJointGroup(a: Int, b: Int): String {
    val isLeg = listOf(23, 24, 25, 26, 27, 28, 29, 30, 31, 32).contains(a)
    val isSpine = listOf(11, 12, 23, 24).contains(a)
    val isElbow = listOf(13, 14, 15, 16).contains(a)
    return when {
        isLeg -> if (b >= 25) "leftKnee" else "rightKnee"
        isSpine -> "spine"
        isElbow -> if (b >= 14) "rightElbow" else "leftElbow"
        else -> "other"
    }
}
