package com.formcheck.ai.domain.analyzers

import com.formcheck.ai.domain.AngleUtils
import com.formcheck.ai.domain.Point3D
import kotlin.math.abs
import kotlin.math.atan2

data class ExerciseInfo(
    val key: String,
    val name: String,
    val description: String,
    val category: String, // "warmup", "upper", "lower", "core"
    val isStaticHold: Boolean = false,
    val defaultGoal: Int = 10, // reps, or seconds for hold
    val bottomThreshold: Double = 110.0,
    val topThreshold: Double = 145.0
)

object ExerciseRulesRegistry {

    val exercises = listOf(
        // Warmups
        ExerciseInfo("jumping_jacks", "Jumping Jacks", "Cardio warmup. Spread your legs and touch hands overhead.", "warmup", false, 15, 75.0, 130.0),
        ExerciseInfo("arm_circles", "Arm Circles", "Rotate shoulders in a circle with arms fully extended.", "warmup", false, 15, 60.0, 120.0),
        ExerciseInfo("torso_twists", "Torso Twists", "Twist your torso side-to-side keeping hips forward.", "warmup", false, 15, 140.0, 175.0),
        ExerciseInfo("hip_circles", "Hip Circles", "Rotate your hips in a circular motion to loosen lower back.", "warmup", false, 15, 155.0, 175.0),
        ExerciseInfo("high_knees", "High Knees", "Drive your knees high up to hip level alternately.", "warmup", false, 20, 95.0, 140.0),
        ExerciseInfo("butt_kicks", "Butt Kicks", "Kick your heels back alternately to touch your glutes.", "warmup", false, 20, 85.0, 140.0),

        // Upper Body
        ExerciseInfo("pushup", "Push-up", "Standard push-up. Focus on elbow depth and plank alignment.", "upper", false, 10, 105.0, 150.0),
        ExerciseInfo("pike_pushup", "Pike Push-up", "Elevated hip push-up focusing on shoulder strength.", "upper", false, 8, 105.0, 145.0),
        ExerciseInfo("tricep_dips", "Tricep Dips", "Bending elbows behind your body to work your triceps.", "upper", false, 12, 110.0, 145.0),
        ExerciseInfo("shoulder_taps", "Shoulder Taps", "Plank position alternately tapping opposite shoulder.", "upper", false, 16, 80.0, 140.0),
        ExerciseInfo("bicep_curl", "Bicep Curls", "Simulated bicep curls. Flex elbows fully at the top.", "upper", false, 12, 65.0, 140.0),

        // Lower Body
        ExerciseInfo("squat", "Squat", "Tracks knee alignment, back lean, knee travel, and squat depth.", "lower", false, 10, 110.0, 145.0),
        ExerciseInfo("lunge", "Lunge", "Tracks double knee bend angles and back posture verticality.", "lower", false, 10, 110.0, 145.0),
        ExerciseInfo("sumo_squat", "Sumo Squat", "Wide stance squat targeting adductors and glutes.", "lower", false, 10, 110.0, 145.0),
        ExerciseInfo("glute_bridge", "Glute Bridge", "Lying down, drive hips upwards squeezing your glutes.", "lower", false, 12, 120.0, 160.0),
        ExerciseInfo("side_lunges", "Side Lunges", "Lateral lunge bending one knee while keeping other leg straight.", "lower", false, 10, 115.0, 145.0),
        ExerciseInfo("calf_raises", "Calf Raises", "Lift your heels high off the floor on your tiptoes.", "lower", false, 15, 100.0, 130.0),

        // Core
        ExerciseInfo("plank", "Plank", "Static plank hold. Keep a straight spine and brace your core.", "core", true, 30, 150.0, 175.0),
        ExerciseInfo("side_plank", "Side Plank", "Lying on side, elevate hips keeping head-hip-feet aligned.", "core", true, 30, 150.0, 170.0),
        ExerciseInfo("bicycle_crunches", "Bicycle Crunches", "Lying down, alternate touching elbow to opposite knee.", "core", false, 20, 85.0, 135.0),
        ExerciseInfo("mountain_climbers", "Mountain Climbers", "Push-up plank position alternately tucking knees to chest.", "core", false, 20, 90.0, 140.0),
        ExerciseInfo("bird_dog", "Bird Dog", "On all fours, extend opposite arm and leg in a straight line.", "core", false, 10, 120.0, 165.0)
    )

    private val exerciseMap = exercises.associateBy { it.key }

    fun getInfo(key: String): ExerciseInfo? = exerciseMap[key]

    fun analyze(key: String, landmarks: List<Point3D>, phase: String): FormState {
        // Delegate to specific analyzers for heavy tasks
        return when (key) {
            "squat" -> SquatAnalyzer.analyze(landmarks, phase)
            "pushup" -> PushupAnalyzer.analyze(landmarks, phase)
            "lunge" -> LungeAnalyzer.analyze(landmarks, phase)
            else -> analyzeGeneric(key, landmarks, phase)
        }
    }

    private fun analyzeGeneric(key: String, landmarks: List<Point3D>, phase: String): FormState {
        if (landmarks.size < 33) return FormState(isValid = false)

        val info = getInfo(key) ?: return FormState(isValid = false)

        // General joint visibility check
        val standardJoints = listOf(11, 12, 23, 24, 25, 26, 27, 28) // shoulder, hip, knee, ankle
        if (standardJoints.any { landmarks[it].visibility < 0.35f }) {
            return FormState(isValid = false)
        }

        // Custom Calculations based on Exercise Type
        var overallScore = 80
        val checkpoints = mutableMapOf<String, Checkpoint>()
        val jointColors = mutableMapOf<String, String>()
        var feedbackMessage = "Keep moving in a controlled pace."
        val angles = mutableMapOf<String, Double>()

        when (key) {
            "jumping_jacks" -> {
                // Check hands overhead vs leg spread
                val leftArmAngle = AngleUtils.getAngle(landmarks[23], landmarks[11], landmarks[15])
                val rightArmAngle = AngleUtils.getAngle(landmarks[24], landmarks[12], landmarks[16])
                val avgArmAngle = (leftArmAngle + rightArmAngle) / 2.0
                angles["arms"] = 180.0 - avgArmAngle

                val ankleDist = AngleUtils.getDistance(landmarks[27], landmarks[28])
                val shoulderDist = AngleUtils.getDistance(landmarks[11], landmarks[12])
                val spreadRatio = if (shoulderDist > 0) ankleDist / shoulderDist else 1.0

                val handsUp = avgArmAngle > 110.0
                val legsWide = spreadRatio > 1.4

                val syncScore = if ((handsUp && legsWide) || (!handsUp && !legsWide)) 1.0 else 0.5
                overallScore = (syncScore * 100).toInt()

                checkpoints["armRaise"] = Checkpoint(if (handsUp) 1.0 else 0.6, "Arm raise", "${avgArmAngle.toInt()}°")
                checkpoints["legSpread"] = Checkpoint(if (legsWide) 1.0 else 0.6, "Leg spread", String.format("%.1fx shoulder width", spreadRatio))

                feedbackMessage = if (handsUp && !legsWide) {
                    "Spread your feet wider as your arms raise up!"
                } else if (!handsUp && legsWide) {
                    "Bring your feet together as your arms lower down!"
                } else {
                    "Great coordination! Keep up the jumping rhythm."
                }

                val scoreColor = if (overallScore >= 80) "#5DB872" else "#D4A017"
                jointColors["leftElbow"] = scoreColor
                jointColors["rightElbow"] = scoreColor
                jointColors["leftKnee"] = scoreColor
                jointColors["rightKnee"] = scoreColor
            }

            "arm_circles" -> {
                val leftArmAngle = AngleUtils.getAngle(landmarks[23], landmarks[11], landmarks[15])
                val rightArmAngle = AngleUtils.getAngle(landmarks[24], landmarks[12], landmarks[16])
                val avgArmAngle = (leftArmAngle + rightArmAngle) / 2.0
                val leftElbowAngle = AngleUtils.getAngle(landmarks[11], landmarks[13], landmarks[15])
                val rightElbowAngle = AngleUtils.getAngle(landmarks[12], landmarks[14], landmarks[16])
                val avgElbow = (leftElbowAngle + rightElbowAngle) / 2.0
                angles["elbows"] = 180.0 - avgArmAngle

                // We want arms straight (close to 180)
                val straightScore = if (avgElbow > 155.0) 1.0 else if (avgElbow > 130.0) 0.6 else 0.2
                overallScore = (straightScore * 100).toInt()

                checkpoints["armStraight"] = Checkpoint(straightScore, "Arm extension", "${avgElbow.toInt()}°")

                feedbackMessage = if (straightScore < 0.6) {
                    "Straighten your elbows! Stretch your arms out fully."
                } else {
                    "Good circular range. Keep rotating smoothly."
                }

                val scoreColor = if (straightScore >= 0.8) "#5DB872" else "#D4A017"
                jointColors["leftElbow"] = scoreColor
                jointColors["rightElbow"] = scoreColor
            }

            "torso_twists" -> {
                // Twist level tracked via left/right hip/shoulder alignment offsets
                val shoulder = AngleUtils.getMidpoint(landmarks[11], landmarks[12])
                val hip = AngleUtils.getMidpoint(landmarks[23], landmarks[24])
                val spineVecX = hip.x - shoulder.x
                val spineVecY = hip.y - shoulder.y
                val lean = abs(atan2(spineVecX.toDouble(), spineVecY.toDouble()) * (180.0 / Math.PI))
                angles["twist"] = 180.0 - lean

                val uprightScore = if (lean < 15.0) 1.0 else if (lean < 30.0) 0.6 else 0.2
                overallScore = (uprightScore * 100).toInt()

                checkpoints["upright"] = Checkpoint(uprightScore, "Torso verticality", "${lean.toInt()}° lean")

                feedbackMessage = if (uprightScore < 0.6) {
                    "Keep your chest tall and spine straight. Avoid leaning!"
                } else {
                    "Twist from the core while keeping your feet planted."
                }

                jointColors["spine"] = if (uprightScore >= 0.8) "#5DB872" else "#D4A017"
            }

            "hip_circles" -> {
                val leftHipAngle = AngleUtils.getAngle(landmarks[11], landmarks[23], landmarks[25])
                val rightHipAngle = AngleUtils.getAngle(landmarks[12], landmarks[24], landmarks[26])
                val avgHip = (leftHipAngle + rightHipAngle) / 2.0
                angles["hip"] = avgHip

                // Hip angle will fluctuate slightly, we just check posture
                val postureScore = if (avgHip in 150.0..180.0) 1.0 else 0.5
                overallScore = (postureScore * 100).toInt()

                checkpoints["hipFlex"] = Checkpoint(postureScore, "Hip flexibility", "${avgHip.toInt()}°")
                feedbackMessage = "Rotate hips wide to warm up the pelvis and lower back."
                jointColors["hip"] = if (postureScore >= 0.8) "#5DB872" else "#D4A017"
            }

            "high_knees" -> {
                // Alternating knee elevation. Look at hip-knee angles
                val leftHipKneeAngle = AngleUtils.getAngle(landmarks[11], landmarks[23], landmarks[25])
                val rightHipKneeAngle = AngleUtils.getAngle(landmarks[12], landmarks[24], landmarks[26])
                val minAngle = minOf(leftHipKneeAngle, rightHipKneeAngle)
                angles["knee_lift"] = minAngle

                val liftScore = if (minAngle < 105.0) 1.0 else if (minAngle < 130.0) 0.6 else 0.3
                overallScore = (liftScore * 100).toInt()

                checkpoints["kneeLift"] = Checkpoint(liftScore, "Knee drive height", "${(180.0 - minAngle).toInt()}° lift")

                feedbackMessage = if (liftScore < 0.6) {
                    "Drive your knees higher! Aim for hip height."
                } else {
                    "Nice high drive! Stay light on your feet."
                }

                val scoreColor = if (liftScore >= 0.8) "#5DB872" else "#D4A017"
                jointColors["leftKnee"] = scoreColor
                jointColors["rightKnee"] = scoreColor
            }

            "butt_kicks" -> {
                // Alternate knee flexion backward
                val leftKnee = AngleUtils.getAngle(landmarks[23], landmarks[25], landmarks[27])
                val rightKnee = AngleUtils.getAngle(landmarks[24], landmarks[26], landmarks[28])
                val minKnee = minOf(leftKnee, rightKnee)
                angles["knee_flex"] = minKnee

                val kickScore = if (minKnee < 95.0) 1.0 else if (minKnee < 125.0) 0.6 else 0.3
                overallScore = (kickScore * 100).toInt()

                checkpoints["heelFlex"] = Checkpoint(kickScore, "Knee flexion", "${minKnee.toInt()}° bend")

                feedbackMessage = if (kickScore < 0.6) {
                    "Kick your heels back further, closer to your glutes!"
                } else {
                    "Great hamstring stretch. Keep a steady tempo."
                }

                val scoreColor = if (kickScore >= 0.8) "#5DB872" else "#D4A017"
                jointColors["leftKnee"] = scoreColor
                jointColors["rightKnee"] = scoreColor
            }

            "pike_pushup" -> {
                val leftElbow = AngleUtils.getAngle(landmarks[11], landmarks[13], landmarks[15])
                val rightElbow = AngleUtils.getAngle(landmarks[12], landmarks[14], landmarks[16])
                val avgElbow = (leftElbow + rightElbow) / 2.0
                angles["elbow"] = avgElbow

                val leftHip = AngleUtils.getAngle(landmarks[11], landmarks[23], landmarks[27])
                val rightHip = AngleUtils.getAngle(landmarks[12], landmarks[24], landmarks[28])
                val avgHip = (leftHip + rightHip) / 2.0

                val isPiked = avgHip in 70.0..120.0
                val pikeScore = if (isPiked) 1.0 else if (avgHip in 60.0..140.0) 0.6 else 0.2
                val depthScore = if (avgElbow < 115.0) 1.0 else 0.5
                overallScore = ((depthScore * 0.6 + pikeScore * 0.4) * 100).toInt()

                checkpoints["pikePosture"] = Checkpoint(pikeScore, "Pike hips angle", "${avgHip.toInt()}°")
                checkpoints["pushupDepth"] = Checkpoint(depthScore, "Elbow depth", "${avgElbow.toInt()}°")

                feedbackMessage = if (pikeScore < 0.6) {
                    "Push your hips higher and keep legs straighter to form an inverted V."
                } else if (depthScore < 0.6) {
                    "Lower your head towards the floor between your hands!"
                } else {
                    "Excellent pike alignment! Push through your shoulders."
                }

                jointColors["leftElbow"] = if (depthScore >= 0.8) "#5DB872" else "#D4A017"
                jointColors["rightElbow"] = if (depthScore >= 0.8) "#5DB872" else "#D4A017"
                jointColors["hip"] = if (pikeScore >= 0.8) "#5DB872" else "#D4A017"
            }

            "tricep_dips" -> {
                val leftElbow = AngleUtils.getAngle(landmarks[11], landmarks[13], landmarks[15])
                val rightElbow = AngleUtils.getAngle(landmarks[12], landmarks[14], landmarks[16])
                val avgElbow = (leftElbow + rightElbow) / 2.0
                angles["elbow"] = avgElbow

                val depthScore = if (avgElbow < 115.0) 1.0 else if (avgElbow < 135.0) 0.6 else 0.2
                overallScore = (depthScore * 100).toInt()

                checkpoints["elbowBend"] = Checkpoint(depthScore, "Dip depth", "${avgElbow.toInt()}°")
                feedbackMessage = if (depthScore < 0.6) {
                    "Bend your elbows more to lower your hips towards the floor."
                } else {
                    "Good range. Squeeze triceps at the top of the extension."
                }

                jointColors["leftElbow"] = if (depthScore >= 0.8) "#5DB872" else "#D4A017"
                jointColors["rightElbow"] = if (depthScore >= 0.8) "#5DB872" else "#D4A017"
            }

            "shoulder_taps" -> {
                val leftElbow = AngleUtils.getAngle(landmarks[11], landmarks[13], landmarks[15])
                val rightElbow = AngleUtils.getAngle(landmarks[12], landmarks[14], landmarks[16])
                val minElbow = minOf(leftElbow, rightElbow)
                angles["elbow"] = minElbow

                val tapDetected = minElbow < 90.0
                val tapScore = if (tapDetected) 1.0 else 0.5
                overallScore = (tapScore * 100).toInt()

                checkpoints["tapCheck"] = Checkpoint(tapScore, "Shoulder touch", if (tapDetected) "Tap detected" else "Tap opposite shoulder")
                feedbackMessage = if (!tapDetected) {
                    "Lift one hand and tap the opposite shoulder while holding plank."
                } else {
                    "Keep your hips square! Avoid swaying left or right."
                }

                val scoreColor = if (tapScore >= 0.8) "#5DB872" else "#D4A017"
                jointColors["leftElbow"] = scoreColor
                jointColors["rightElbow"] = scoreColor
            }

            "bicep_curl" -> {
                val leftElbow = AngleUtils.getAngle(landmarks[11], landmarks[13], landmarks[15])
                val rightElbow = AngleUtils.getAngle(landmarks[12], landmarks[14], landmarks[16])
                val avgElbow = (leftElbow + rightElbow) / 2.0
                angles["elbow"] = avgElbow

                val isFlexing = avgElbow < 100.0
                val contractionScore = if (avgElbow < 70.0) 1.0 else if (avgElbow < 100.0) 0.65 else 0.3
                overallScore = (contractionScore * 100).toInt()

                checkpoints["flexion"] = Checkpoint(contractionScore, "Elbow flexion", "${avgElbow.toInt()}°")
                feedbackMessage = if (isFlexing) {
                    if (contractionScore < 0.6) "Curl higher! Squeeze your biceps at the top." else "Good squeeze! Control the release."
                } else {
                    "Extend your arms fully at the bottom before curling again."
                }

                val scoreColor = if (contractionScore >= 0.8) "#5DB872" else "#D4A017"
                jointColors["leftElbow"] = scoreColor
                jointColors["rightElbow"] = scoreColor
            }

            "sumo_squat" -> {
                // Squat with feet wide
                val leftKneeAngle = AngleUtils.getAngle(landmarks[23], landmarks[25], landmarks[27])
                val rightKneeAngle = AngleUtils.getAngle(landmarks[24], landmarks[26], landmarks[28])
                val avgKneeAngle = (leftKneeAngle + rightKneeAngle) / 2.0
                angles["knee"] = avgKneeAngle

                val ankleDist = AngleUtils.getDistance(landmarks[27], landmarks[28])
                val shoulderDist = AngleUtils.getDistance(landmarks[11], landmarks[12])
                val spreadRatio = if (shoulderDist > 0) ankleDist / shoulderDist else 1.0

                val wideStance = spreadRatio > 1.5
                val wideScore = if (wideStance) 1.0 else 0.5
                val depthScore = if (avgKneeAngle < 110.0) 1.0 else if (avgKneeAngle < 135.0) 0.65 else 0.3

                overallScore = ((depthScore * 0.6 + wideScore * 0.4) * 100).toInt()

                checkpoints["stance"] = Checkpoint(wideScore, "Sumo Stance", String.format("%.1fx shoulder width", spreadRatio))
                checkpoints["squatDepth"] = Checkpoint(depthScore, "Squat Depth", "${avgKneeAngle.toInt()}°")

                feedbackMessage = if (wideScore < 0.6) {
                    "Step your feet wider than shoulder-width and point toes outward."
                } else if (depthScore < 0.6) {
                    "Lower your hips deeper until thighs are parallel to the floor."
                } else {
                    "Great wide-stance depth! Push through your heels."
                }

                val depthColor = if (depthScore >= 0.8) "#5DB872" else "#D4A017"
                jointColors["leftKnee"] = depthColor
                jointColors["rightKnee"] = depthColor
                jointColors["hip"] = if (wideScore >= 0.8) "#5DB872" else "#D4A017"
            }

            "glute_bridge" -> {
                // Lying down, hips lift. Let's measure hip angle (shoulder-hip-knee)
                val leftHip = AngleUtils.getAngle(landmarks[11], landmarks[23], landmarks[25])
                val rightHip = AngleUtils.getAngle(landmarks[12], landmarks[24], landmarks[26])
                val avgHip = (leftHip + rightHip) / 2.0
                angles["hip"] = 300.0 - avgHip

                val elevated = avgHip > 145.0
                val extensionScore = if (avgHip > 160.0) 1.0 else if (avgHip > 140.0) 0.65 else 0.25
                overallScore = (extensionScore * 100).toInt()

                checkpoints["bridgeExtension"] = Checkpoint(extensionScore, "Hip extension", "${avgHip.toInt()}°")

                feedbackMessage = if (extensionScore < 0.6) {
                    "Drive your hips up! Squeeze your glutes and create a flat line."
                } else {
                    "Perfect hip lockout! Pause briefly at the top."
                }

                jointColors["hip"] = if (extensionScore >= 0.8) "#5DB872" else "#D4A017"
            }

            "side_lunges" -> {
                // One knee straight, one knee bent
                val leftKnee = AngleUtils.getAngle(landmarks[23], landmarks[25], landmarks[27])
                val rightKnee = AngleUtils.getAngle(landmarks[24], landmarks[26], landmarks[28])
                angles["leftKnee"] = leftKnee
                angles["rightKnee"] = rightKnee

                val bentKnee = minOf(leftKnee, rightKnee)
                val straightKnee = maxOf(leftKnee, rightKnee)

                val depthScore = if (bentKnee < 120.0) 1.0 else if (bentKnee < 140.0) 0.6 else 0.3
                val straightScore = if (straightKnee > 155.0) 1.0 else 0.5
                overallScore = ((depthScore * 0.7 + straightScore * 0.3) * 100).toInt()

                checkpoints["lungeDepth"] = Checkpoint(depthScore, "Lunge depth", "${bentKnee.toInt()}°")
                checkpoints["straightLeg"] = Checkpoint(straightScore, "Straight leg stretch", "${straightKnee.toInt()}°")

                feedbackMessage = if (straightScore < 0.6) {
                    "Keep one leg completely straight as you sit back into the lunge."
                } else if (depthScore < 0.6) {
                    "Lower your hips deeper onto the bending side."
                } else {
                    "Great lateral stretch! Drive back up."
                }

                jointColors["leftKnee"] = if (leftKnee < rightKnee) (if (depthScore >= 0.8) "#5DB872" else "#D4A017") else "#5DB872"
                jointColors["rightKnee"] = if (rightKnee < leftKnee) (if (depthScore >= 0.8) "#5DB872" else "#D4A017") else "#5DB872"
            }

            "calf_raises" -> {
                // Track heel height relative to toe height
                // Foot landmarks: 27/28 (ankle), 31/32 (foot index/toe)
                // Let's use foot angle or knee-ankle-foot index angle
                val leftAnkleAngle = AngleUtils.getAngle(landmarks[25], landmarks[27], landmarks[31])
                val rightAnkleAngle = AngleUtils.getAngle(landmarks[26], landmarks[28], landmarks[32])
                val avgAnkle = (leftAnkleAngle + rightAnkleAngle) / 2.0
                angles["ankle"] = 220.0 - avgAnkle

                // Raising heels extends the ankle joint (increases angle)
                val extended = avgAnkle > 115.0
                val heightScore = if (avgAnkle > 125.0) 1.0 else if (avgAnkle > 110.0) 0.6 else 0.25
                overallScore = (heightScore * 100).toInt()

                checkpoints["heelRaise"] = Checkpoint(heightScore, "Calf extension", "${avgAnkle.toInt()}°")

                feedbackMessage = if (heightScore < 0.6) {
                    "Lift your heels higher! Push down through the balls of your feet."
                } else {
                    "Nice high calf contraction. Lower down slowly."
                }

                jointColors["leftKnee"] = if (heightScore >= 0.8) "#5DB872" else "#D4A017"
                jointColors["rightKnee"] = if (heightScore >= 0.8) "#5DB872" else "#D4A017"
            }

            "plank" -> {
                // Static hold. Check body alignment (shoulder-hip-ankle)
                val leftPlank = AngleUtils.getAngle(landmarks[11], landmarks[23], landmarks[27])
                val rightPlank = AngleUtils.getAngle(landmarks[12], landmarks[24], landmarks[28])
                val avgPlank = (leftPlank + rightPlank) / 2.0
                angles["plank"] = avgPlank

                val straightScore = if (avgPlank in 160.0..180.0) 1.0 else if (avgPlank in 145.0..180.0) 0.55 else 0.15
                overallScore = (straightScore * 100).toInt()

                checkpoints["plankPost"] = Checkpoint(straightScore, "Plank Alignment", "${avgPlank.toInt()}°")

                feedbackMessage = if (straightScore < 0.5) {
                    "Hips are sagging or elevated! Keep body in a straight line, core braced."
                } else {
                    "Excellent plank posture! Keep holding and breathing."
                }

                val col = if (straightScore >= 0.8) "#5DB872" else "#D4A017"
                jointColors["spine"] = col
                jointColors["hip"] = col
            }

            "side_plank" -> {
                // Similar to plank but laterally. Track lateral body angle.
                val leftPlank = AngleUtils.getAngle(landmarks[11], landmarks[23], landmarks[27])
                val rightPlank = AngleUtils.getAngle(landmarks[12], landmarks[24], landmarks[28])
                val avgPlank = (leftPlank + rightPlank) / 2.0
                angles["plank"] = avgPlank

                val straightScore = if (avgPlank in 158.0..180.0) 1.0 else if (avgPlank in 140.0..180.0) 0.55 else 0.15
                overallScore = (straightScore * 100).toInt()

                checkpoints["plankPost"] = Checkpoint(straightScore, "Side Alignment", "${avgPlank.toInt()}°")

                feedbackMessage = if (straightScore < 0.5) {
                    "Lift your hips higher off the floor! Keep side body straight."
                } else {
                    "Great hip elevation! Hold side plank position."
                }

                val col = if (straightScore >= 0.8) "#5DB872" else "#D4A017"
                jointColors["spine"] = col
                jointColors["hip"] = col
            }

            "bicycle_crunches" -> {
                // Alternating knee-elbow. Let's look at knee flexion and elbow rotation
                val leftKnee = AngleUtils.getAngle(landmarks[23], landmarks[25], landmarks[27])
                val rightKnee = AngleUtils.getAngle(landmarks[24], landmarks[26], landmarks[28])
                angles["leftKnee"] = leftKnee
                angles["rightKnee"] = rightKnee

                val minKnee = minOf(leftKnee, rightKnee)
                val flexScore = if (minKnee < 85.0) 1.0 else if (minKnee < 115.0) 0.6 else 0.25
                overallScore = (flexScore * 100).toInt()

                checkpoints["elbowToKnee"] = Checkpoint(flexScore, "Knee flexion", "${minKnee.toInt()}° tuck")

                feedbackMessage = if (flexScore < 0.6) {
                    "Drive your knee closer to your chest, rotating your shoulder."
                } else {
                    "Good rotation. alternate sides in a cycling flow."
                }

                val col = if (flexScore >= 0.8) "#5DB872" else "#D4A017"
                jointColors["leftKnee"] = col
                jointColors["rightKnee"] = col
            }

            "mountain_climbers" -> {
                // Alternating knee drives in plank.
                val leftHip = AngleUtils.getAngle(landmarks[11], landmarks[23], landmarks[25])
                val rightHip = AngleUtils.getAngle(landmarks[12], landmarks[24], landmarks[26])
                val minHip = minOf(leftHip, rightHip)
                angles["hip"] = minHip

                val tuckScore = if (minHip < 105.0) 1.0 else if (minHip < 135.0) 0.6 else 0.25
                overallScore = (tuckScore * 100).toInt()

                checkpoints["kneeTuck"] = Checkpoint(tuckScore, "Knee drive", "${(180 - minHip).toInt()}° drive")

                feedbackMessage = if (tuckScore < 0.6) {
                    "Tuck your knees deeper towards your chest, keeping hips level."
                } else {
                    "Good knee tuck! Maintain a steady climb."
                }

                jointColors["hip"] = if (tuckScore >= 0.8) "#5DB872" else "#D4A017"
            }

            "bird_dog" -> {
                // Opposite arm/leg straight extensions.
                // Track hip extension and shoulder extension.
                val leftArm = AngleUtils.getAngle(landmarks[23], landmarks[11], landmarks[15])
                val rightArm = AngleUtils.getAngle(landmarks[24], landmarks[12], landmarks[16])
                val maxArm = maxOf(leftArm, rightArm)
                angles["arm"] = 250.0 - maxArm

                val extensionScore = if (maxArm > 145.0) 1.0 else if (maxArm > 120.0) 0.6 else 0.3
                overallScore = (extensionScore * 100).toInt()

                checkpoints["birdDogExt"] = Checkpoint(extensionScore, "Limb extension", "${maxArm.toInt()}° lift")

                feedbackMessage = if (extensionScore < 0.6) {
                    "Extend your arm and opposite leg straight out, parallel to the floor."
                } else {
                    "Great horizontal balance! Keep holding and switch sides."
                }

                val col = if (extensionScore >= 0.8) "#5DB872" else "#D4A017"
                jointColors["leftElbow"] = col
                jointColors["rightElbow"] = col
            }
        }

        return FormState(
            isValid = true,
            phase = phase,
            angles = angles,
            checkpoints = checkpoints,
            overallScore = overallScore,
            jointColors = jointColors,
            feedbackMessage = feedbackMessage
        )
    }
}
