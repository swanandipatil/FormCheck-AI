package com.formcheck.ai.domain.analyzers

import com.formcheck.ai.domain.AngleUtils
import com.formcheck.ai.domain.Point3D
import kotlin.math.abs
import kotlin.math.atan2

object SquatAnalyzer {
    private val THRESHOLDS_KNEE_ANGLE_GOOD = 70.0..100.0
    private val THRESHOLDS_KNEE_ANGLE_BORDER = 55.0..115.0

    private val THRESHOLDS_HIP_ANGLE_GOOD = 70.0..120.0
    private val THRESHOLDS_HIP_ANGLE_BORDER = 55.0..135.0

    private val THRESHOLDS_BACK_LEAN_GOOD = 0.0..40.0
    private val THRESHOLDS_BACK_LEAN_BORDER = 0.0..55.0

    private const val THRESHOLDS_KNEE_TOE_LIMIT = 0.06
    private const val THRESHOLDS_DEPTH_PARALLEL_LIMIT = 0.02

    fun analyze(landmarks: List<Point3D>, phase: String): FormState {
        if (landmarks.size < 33) return FormState(isValid = false)

        val needed = listOf(11, 12, 23, 24, 25, 26, 27, 28)
        if (needed.any { landmarks[it].visibility < 0.4f }) {
            return FormState(isValid = false)
        }

        val shoulder = AngleUtils.getMidpoint(landmarks[11], landmarks[12])
        val hip = AngleUtils.getMidpoint(landmarks[23], landmarks[24])
        val lKnee = landmarks[25]
        val rKnee = landmarks[26]
        val lAnkle = landmarks[27]
        val rAnkle = landmarks[28]

        // Key angles
        val leftKneeAngle = AngleUtils.getAngle(landmarks[23], lKnee, lAnkle)
        val rightKneeAngle = AngleUtils.getAngle(landmarks[24], rKnee, rAnkle)
        val avgKneeAngle = (leftKneeAngle + rightKneeAngle) / 2.0

        val leftHipAngle = AngleUtils.getAngle(landmarks[11], landmarks[23], lKnee)
        val rightHipAngle = AngleUtils.getAngle(landmarks[12], landmarks[24], rKnee)
        val avgHipAngle = (leftHipAngle + rightHipAngle) / 2.0

        // Back lean: angle of spine vector from vertical
        val spineVecX = hip.x - shoulder.x
        val spineVecY = hip.y - shoulder.y
        val backLean = abs(atan2(spineVecX.toDouble(), spineVecY.toDouble()) * (180.0 / Math.PI))

        // Knee-over-toe check (x coordinate comparison)
        var kneeToeViolation = 0.0
        val lFoot = landmarks[31]
        val rFoot = landmarks[32]
        if (lFoot.visibility > 0.4f && rFoot.visibility > 0.4f) {
            val lKneeToe = lKnee.x - lFoot.x
            val rKneeToe = rKnee.x - rFoot.x
            kneeToeViolation = maxOf(abs(lKneeToe).toDouble(), abs(rKneeToe).toDouble())
        }

        // Depth: hip y level vs average knee y level (lower in screen = larger y)
        val avgKneeY = (lKnee.y + rKnee.y) / 2.0
        val hipDepth = hip.y - avgKneeY
        val atParallel = hipDepth >= -THRESHOLDS_DEPTH_PARALLEL_LIMIT

        val isSquatting = avgKneeAngle < 140.0

        val kneeScore = scoreAngle(avgKneeAngle, THRESHOLDS_KNEE_ANGLE_GOOD, THRESHOLDS_KNEE_ANGLE_BORDER)
        val hipScore = scoreAngle(avgHipAngle, THRESHOLDS_HIP_ANGLE_GOOD, THRESHOLDS_HIP_ANGLE_BORDER)
        val backScore = scoreLean(backLean, THRESHOLDS_BACK_LEAN_GOOD, THRESHOLDS_BACK_LEAN_BORDER)
        val kneeToeScore = if (kneeToeViolation > THRESHOLDS_KNEE_TOE_LIMIT) 0.3 else 1.0

        var depthScore = 1.0
        if (isSquatting) {
            depthScore = if (atParallel) 1.0 else if (hipDepth > -0.08) 0.6 else 0.2
        }

        val overallScore = ((kneeScore * 0.30 + backScore * 0.25 + kneeToeScore * 0.20 + hipScore * 0.15 + depthScore * 0.10) * 100).toInt()

        val checkpoints = mapOf(
            "kneeAlignment" to Checkpoint(kneeScore, "Knee alignment", "${avgKneeAngle.toInt()}°"),
            "backPosture" to Checkpoint(backScore, "Back posture", "${backLean.toInt()}° lean"),
            "kneeTravel" to Checkpoint(kneeToeScore, "Knee travel", if (kneeToeScore >= 0.8) "Good" else "Too far forward"),
            "squatDepth" to Checkpoint(depthScore, "Squat depth", if (atParallel) "Parallel / Deep" else "Shallow")
        )

        val jointColors = mapOf(
            "leftKnee" to colorFromScore(kneeScore),
            "rightKnee" to colorFromScore(kneeScore),
            "spine" to colorFromScore(backScore),
            "hip" to colorFromScore(hipScore)
        )

        val feedbackMessage = buildFeedback(kneeScore, backScore, kneeToeScore, depthScore, isSquatting)

        return FormState(
            isValid = true,
            phase = phase,
            angles = mapOf("knee" to avgKneeAngle, "hip" to avgHipAngle, "back" to backLean),
            checkpoints = checkpoints,
            overallScore = overallScore,
            jointColors = jointColors,
            feedbackMessage = feedbackMessage
        )
    }

    private fun scoreAngle(angle: Double, good: ClosedRange<Double>, border: ClosedRange<Double>): Double {
        if (angle in good) return 1.0
        if (angle in border) return 0.55
        return 0.15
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

    private fun buildFeedback(kneeScore: Double, backScore: Double, kneeToeScore: Double, depthScore: Double, isSquatting: Boolean): String {
        if (!isSquatting) return "Stand tall, feet shoulder-width apart, and prepare to squat."
        if (kneeToeScore < 0.5) return "Knees traveling too far forward. Push hips back and keep weight in your heels."
        if (backScore < 0.5) return "Excessive forward lean. Brace your core and keep your chest tall."
        if (kneeScore < 0.5) return "Knees collapsing inward. Focus on tracking knees over your 2nd and 3rd toes."
        if (depthScore < 0.5) return "Depth too shallow. Aim to get hips parallel to knees or below."
        return "Great form! Keep your chest tall and drive through your heels on the way up."
    }
}
