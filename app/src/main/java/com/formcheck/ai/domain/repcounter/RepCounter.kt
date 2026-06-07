package com.formcheck.ai.domain.repcounter

import com.formcheck.ai.domain.analyzers.ExerciseRulesRegistry

enum class RepPhase {
    STANDING,
    DESCENDING,
    BOTTOM,
    ASCENDING;

    override fun toString(): String {
        return name.lowercase()
    }
}

data class RepTickResult(
    val phase: RepPhase,
    val repCount: Int,
    val lastRepScore: Int,
    val justCompleted: Boolean
)

class RepCounter(val exerciseType: String) {
    private var phase = RepPhase.STANDING
    private var repCount = 0
    private var lastRepScore = 0

    private var bottomThreshold = 110.0
    private var topThreshold = 145.0

    init {
        val info = ExerciseRulesRegistry.getInfo(exerciseType)
        if (info != null) {
            bottomThreshold = info.bottomThreshold
            topThreshold = info.topThreshold
        }
    }

    private var scoreSum = 0.0
    private var scoreCount = 0

    fun tick(angleValue: Double, currentScore: Double): RepTickResult {
        var justCompleted = false

        if (phase != RepPhase.STANDING) {
            scoreSum += currentScore
            scoreCount++
        }

        when (phase) {
            RepPhase.STANDING -> {
                if (angleValue < topThreshold) {
                    phase = RepPhase.DESCENDING
                    scoreSum = currentScore
                    scoreCount = 1
                }
            }
            RepPhase.DESCENDING -> {
                if (angleValue < bottomThreshold) {
                    phase = RepPhase.BOTTOM
                } else if (angleValue > topThreshold + 5.0) {
                    phase = RepPhase.STANDING
                    scoreSum = 0.0
                    scoreCount = 0
                }
            }
            RepPhase.BOTTOM -> {
                if (angleValue > bottomThreshold) {
                    phase = RepPhase.ASCENDING
                }
            }
            RepPhase.ASCENDING -> {
                if (angleValue > topThreshold) {
                    phase = RepPhase.STANDING
                    repCount++
                    justCompleted = true
                    lastRepScore = if (scoreCount > 0) {
                        (scoreSum / scoreCount).toInt()
                    } else {
                        currentScore.toInt()
                    }
                    scoreSum = 0.0
                    scoreCount = 0
                }
            }
        }

        return RepTickResult(
            phase = phase,
            repCount = repCount,
            lastRepScore = lastRepScore,
            justCompleted = justCompleted
        )
    }

    fun getRepCount(): Int = repCount
    fun getPhase(): RepPhase = phase
}
