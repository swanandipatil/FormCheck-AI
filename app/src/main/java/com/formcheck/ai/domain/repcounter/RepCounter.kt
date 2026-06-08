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

/**
 * Robust rep-counting state machine with four accuracy guards:
 *
 * 1. **Consecutive-frame confirmation** — a state transition only fires after
 *    [REQUIRED_CONSECUTIVE_FRAMES] continuous frames satisfy the condition,
 *    eliminating single-frame noise spikes.
 *
 * 2. **Minimum depth tracking** — a rep is only counted if the minimum angle
 *    seen since entering DESCENDING went below [bottomThreshold] × [MIN_DEPTH_FRACTION],
 *    rejecting very shallow "touch-and-go" reps.
 *
 * 3. **Minimum rep duration** — the full DESCENDING→BOTTOM→ASCENDING→STANDING
 *    cycle must span at least [MIN_REP_DURATION_FRAMES] frames, blocking
 *    micro-bounce false counts.
 *
 * 4. **Hysteresis dead-zone** — a [HYSTERESIS_DEGREES] buffer is subtracted from
 *    (top threshold going down) and added to (top threshold going up), so the
 *    machine does not oscillate when the angle hovers near a boundary.
 */
class RepCounter(val exerciseType: String) {

    // ── Thresholds (loaded from registry or defaults) ────────────────────────
    private var bottomThreshold = 110.0
    private var topThreshold    = 145.0

    init {
        val info = ExerciseRulesRegistry.getInfo(exerciseType)
        if (info != null) {
            bottomThreshold = info.bottomThreshold
            topThreshold    = info.topThreshold
        }
    }

    // ── Guard configuration ───────────────────────────────────────────────────
    /** Frames that must consecutively satisfy a condition before the state transitions. */
    private val REQUIRED_CONSECUTIVE_FRAMES = 3

    /** Frames the angle must stay at / below bottom before ascending is accepted. */
    private val MIN_BOTTOM_FRAMES = 2

    /**
     * Minimum frames from rep-start to rep-completion.
     * At ~15–20 fps this is roughly 0.4 – 0.5 s minimum rep time.
     */
    private val MIN_REP_DURATION_FRAMES = 8

    /**
     * Fraction of [bottomThreshold] the angle must reach.
     * 0.90 → must go 10 % deeper than the nominal bottom threshold.
     */
    private val MIN_DEPTH_FRACTION = 0.90

    /**
     * Dead-zone around thresholds.
     * Going down: must cross (topThreshold - HYSTERESIS) before DESCENDING starts.
     * Going up:   must cross (topThreshold + HYSTERESIS) before rep is completed.
     */
    private val HYSTERESIS_DEGREES = 5.0

    // ── Runtime state ─────────────────────────────────────────────────────────
    private var phase = RepPhase.STANDING
    private var repCount    = 0
    private var lastRepScore = 0

    /** Running average score for the current rep. */
    private var scoreSum   = 0.0
    private var scoreCount = 0

    /** Tracks the deepest (lowest) angle seen in the current rep cycle. */
    private var minAngleInRep = Double.MAX_VALUE

    /** How many consecutive frames the *next* pending state has been observed. */
    private var consecutiveFrames = 0

    /** Frames spent at the BOTTOM (waiting for [MIN_BOTTOM_FRAMES]). */
    private var bottomFrameCount = 0

    /** Frame counter for the minimum-duration guard. */
    private var totalFrames       = 0L
    private var repStartFrame     = 0L

    // ─────────────────────────────────────────────────────────────────────────

    fun tick(angleValue: Double, currentScore: Double): RepTickResult {
        totalFrames++
        var justCompleted = false

        // Accumulate score whenever we are mid-rep
        if (phase != RepPhase.STANDING) {
            scoreSum   += currentScore
            scoreCount++
            // Track deepest angle seen in this rep
            if (angleValue < minAngleInRep) minAngleInRep = angleValue
        }

        when (phase) {

            // ── STANDING: wait for the angle to drop consistently below the
            //    entry threshold (with hysteresis) before starting descent.
            RepPhase.STANDING -> {
                val entryThreshold = topThreshold - HYSTERESIS_DEGREES
                if (angleValue < entryThreshold) {
                    consecutiveFrames++
                    if (consecutiveFrames >= REQUIRED_CONSECUTIVE_FRAMES) {
                        phase = RepPhase.DESCENDING
                        consecutiveFrames = 0
                        bottomFrameCount  = 0
                        minAngleInRep     = angleValue
                        repStartFrame     = totalFrames
                        scoreSum   = currentScore * REQUIRED_CONSECUTIVE_FRAMES
                        scoreCount = REQUIRED_CONSECUTIVE_FRAMES
                    }
                } else {
                    consecutiveFrames = 0   // angle bounced back up — reset streak
                }
            }

            // ── DESCENDING: watch for either reaching the bottom or aborting
            //    back to standing (angle rises above top threshold + hysteresis).
            RepPhase.DESCENDING -> {
                when {
                    angleValue < bottomThreshold -> {
                        // Entered the bottom zone — confirm with consecutive frames
                        consecutiveFrames++
                        if (consecutiveFrames >= REQUIRED_CONSECUTIVE_FRAMES) {
                            phase = RepPhase.BOTTOM
                            consecutiveFrames = 0
                            bottomFrameCount  = consecutiveFrames
                        }
                    }
                    angleValue > topThreshold + HYSTERESIS_DEGREES -> {
                        // Aborted — rose back to the top without completing bottom
                        phase = RepPhase.STANDING
                        consecutiveFrames = 0
                        resetRepState()
                    }
                    else -> {
                        // Still descending — reset bottom-zone streak
                        consecutiveFrames = 0
                    }
                }
            }

            // ── BOTTOM: wait for a minimum dwell time, then accept ascent.
            RepPhase.BOTTOM -> {
                bottomFrameCount++
                if (angleValue > bottomThreshold && bottomFrameCount >= MIN_BOTTOM_FRAMES) {
                    consecutiveFrames++
                    if (consecutiveFrames >= REQUIRED_CONSECUTIVE_FRAMES) {
                        phase = RepPhase.ASCENDING
                        consecutiveFrames = 0
                    }
                } else if (angleValue <= bottomThreshold) {
                    // Still at bottom — reset ascent streak
                    consecutiveFrames = 0
                }
            }

            // ── ASCENDING: confirm the user has returned to the top.
            //    Apply depth guard and duration guard before counting the rep.
            RepPhase.ASCENDING -> {
                val exitThreshold = topThreshold + HYSTERESIS_DEGREES
                if (angleValue > exitThreshold) {
                    consecutiveFrames++
                    if (consecutiveFrames >= REQUIRED_CONSECUTIVE_FRAMES) {
                        phase = RepPhase.STANDING
                        consecutiveFrames = 0

                        val repDuration = totalFrames - repStartFrame
                        val reachedDepth = minAngleInRep < bottomThreshold * MIN_DEPTH_FRACTION

                        if (repDuration >= MIN_REP_DURATION_FRAMES && reachedDepth) {
                            // ✅ Valid rep!
                            repCount++
                            justCompleted = true
                            lastRepScore = if (scoreCount > 0) {
                                (scoreSum / scoreCount).toInt()
                            } else {
                                currentScore.toInt()
                            }
                        }
                        // Either way, reset state for the next rep
                        resetRepState()
                    }
                } else {
                    consecutiveFrames = 0
                }
            }
        }

        return RepTickResult(
            phase         = phase,
            repCount      = repCount,
            lastRepScore  = lastRepScore,
            justCompleted = justCompleted
        )
    }

    private fun resetRepState() {
        scoreSum      = 0.0
        scoreCount    = 0
        minAngleInRep = Double.MAX_VALUE
        bottomFrameCount = 0
    }

    fun getRepCount(): Int = repCount
    fun getPhase(): RepPhase = phase
}
