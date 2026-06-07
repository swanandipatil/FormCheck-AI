package com.formcheck.ai.domain.analyzers

import com.formcheck.ai.domain.AngleUtils
import com.formcheck.ai.domain.Point3D
import kotlin.math.abs
import kotlin.math.atan2

object LungeAnalyzer {
    private val THRESHOLDS_BACK_LEAN_GOOD = 0.0..15.0
    private val THRESHOLDS_BACK_LEAN_BORDER = 0.0..25.0

    fun analyze(landmarks: List<Point3D>, phase: String): FormState {
        if (landmarks.size < 33) return FormState(isValid = false)

        val needed = listOf(11, 12, 23, 24, 25, 26, 27, 28)
        if (needed.any { landmarks[it].visibility < 0.4f }) {
            return FormState(isValid = false)
        }

        val leftKneeAngle = AngleUtils.getAngle(landmarks[23], landmarks[25], landmarks[27])
        val rightKneeAngle = AngleUtils.getAngle(landmarks[24], landmarks[26], landmarks[28])

        val leftKneeScore = scoreKnee(leftKneeAngle)
        val rightKneeScore = scoreKnee(rightKneeAngle)

        // Back lean: angle of spine (shoulder midpoint to hip midpoint) vs vertical
        val shoulder = AngleUtils.getMidpoint(landmarks[11], landmarks[12])
        val hip = AngleUtils.getMidpoint(landmarks[23], landmarks[24])
        val spineVecX = hip.x - shoulder.x
        val spineVecY = hip.y - shoulder.y
        val backLean = abs(atan2(spineVecX.toDouble(), spineVecY.toDouble()) * (180.0 / Math.PI))
        val backScore = scoreLean(backLean, THRESHOLDS_BACK_LEAN_GOOD, THRESHOLDS_BACK_LEAN_BORDER)

        val kneeScore = (leftKneeScore + rightKneeScore) / 2.0
        val overallScore = ((kneeScore * 0.6 + backScore * 0.4) * 100).toInt()

        val isBending = leftKneeAngle < 140.0 || rightKneeAngle < 140.0

        val checkpoints = mapOf(
            "leftKneeFlex" to Checkpoint(leftKneeScore, "Left knee bend", "${leftKneeAngle.toInt()}°"),
            "rightKneeFlex" to Checkpoint(rightKneeScore, "Right knee bend", "${rightKneeAngle.toInt()}°"),
            "backPosture" to Checkpoint(backScore, "Torso posture", "${backLean.toInt()}° lean")
        )

        val jointColors = mapOf(
            "leftKnee" to colorFromScore(leftKneeScore),
            "rightKnee" to colorFromScore(rightKneeScore),
            "spine" to colorFromScore(backScore),
            "hip" to colorFromScore(backScore)
        )

        var feedbackMessage = "Step forward into a lunge and lower your hips straight down."
        if (isBending) {
            feedbackMessage = when {
                backScore < 0.5 -> "Keep your chest up and torso vertical. Avoid leaning too far forward."
                kneeScore < 0.5 -> "Lower your hips more until both knees are bent at roughly 90 degrees."
                else -> "Good lunge depth and posture. Drive back up through your front heel."
            }
        }

        return FormState(
            isValid = true,
            phase = phase,
            angles = mapOf("leftKnee" to leftKneeAngle, "rightKnee" to rightKneeAngle, "back" to backLean),
            checkpoints = checkpoints,
            overallScore = overallScore,
            jointColors = jointColors,
            feedbackMessage = feedbackMessage
        )
    }

    private fun scoreKnee(angle: Double): Double {
        if (angle > 145.0) return 1.0
        if (angle in 80.0..105.0) return 1.0
        if (angle in 65.0..120.0) return 0.6
        return 0.2
    }

    private fun scoreLean(lean: Double, good: ClosedRange<Double>, border: ClosedRange<Double>): Double {
        if (lean <= good.endInclusive) return 1.0
        if (lean <= border.endInclusive) return 0.55
        return 0.15
    }

    private fun colorFromScore(score: Double): String {
        return when {
            score >= 0.8 -> "#5DB872" // Success Green
            score >= 0.5 -> "#D4A017" // Warning Amber
            else -> "#C64545"         // Error Red
        }
    }
}
