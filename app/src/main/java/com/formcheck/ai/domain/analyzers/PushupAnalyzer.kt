package com.formcheck.ai.domain.analyzers

import com.formcheck.ai.domain.AngleUtils
import com.formcheck.ai.domain.Point3D

object PushupAnalyzer {
    private val THRESHOLDS_PLANK_ANGLE_GOOD = 160.0..180.0
    private val THRESHOLDS_PLANK_ANGLE_BORDER = 145.0..180.0

    fun analyze(landmarks: List<Point3D>, phase: String): FormState {
        if (landmarks.size < 33) return FormState(isValid = false)

        val needed = listOf(11, 12, 13, 14, 15, 16, 23, 24, 27, 28)
        if (needed.any { landmarks[it].visibility < 0.4f }) {
            return FormState(isValid = false)
        }

        val leftElbowAngle = AngleUtils.getAngle(landmarks[11], landmarks[13], landmarks[15])
        val rightElbowAngle = AngleUtils.getAngle(landmarks[12], landmarks[14], landmarks[16])
        val avgElbowAngle = (leftElbowAngle + rightElbowAngle) / 2.0

        val leftPlankAngle = AngleUtils.getAngle(landmarks[11], landmarks[23], landmarks[27])
        val rightPlankAngle = AngleUtils.getAngle(landmarks[12], landmarks[24], landmarks[28])
        val avgPlankAngle = (leftPlankAngle + rightPlankAngle) / 2.0

        val isDescending = avgElbowAngle < 155.0

        val elbowScore = scoreElbow(avgElbowAngle)
        val plankScore = scorePlank(avgPlankAngle, THRESHOLDS_PLANK_ANGLE_GOOD, THRESHOLDS_PLANK_ANGLE_BORDER)

        val overallScore = ((elbowScore * 0.5 + plankScore * 0.5) * 100).toInt()

        val checkpoints = mapOf(
            "elbowFlex" to Checkpoint(elbowScore, "Push-up depth", "${avgElbowAngle.toInt()}°"),
            "plankLine" to Checkpoint(plankScore, "Plank posture", "${avgPlankAngle.toInt()}°")
        )

        val jointColors = mapOf(
            "leftElbow" to colorFromScore(elbowScore),
            "rightElbow" to colorFromScore(elbowScore),
            "spine" to colorFromScore(plankScore),
            "hip" to colorFromScore(plankScore)
        )

        val feedbackMessage = when {
            isDescending -> {
                when {
                    plankScore < 0.5 -> "Sagging hips or high hips! Keep your core braced and body in a straight line."
                    elbowScore < 0.5 -> "Lower your chest more! Aim to bend your elbows to 90 degrees."
                    else -> "Excellent plank alignment! Drive back up by pushing the floor away."
                }
            }
            phase == "standing" || avgElbowAngle >= 155.0 -> {
                "Start position. Keep your body straight and begin descending."
            }
            else -> "Get into plank position: hands under shoulders, straight body line."
        }

        return FormState(
            isValid = true,
            phase = phase,
            angles = mapOf("elbow" to avgElbowAngle, "plank" to avgPlankAngle),
            checkpoints = checkpoints,
            overallScore = overallScore,
            jointColors = jointColors,
            feedbackMessage = feedbackMessage
        )
    }

    private fun scoreElbow(angle: Double): Double {
        if (angle > 145.0) return 1.0
        if (angle in 70.0..105.0) return 1.0
        if (angle in 55.0..125.0) return 0.6
        return 0.2
    }

    private fun scorePlank(angle: Double, good: ClosedRange<Double>, border: ClosedRange<Double>): Double {
        if (angle in good) return 1.0
        if (angle in border) return 0.55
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
