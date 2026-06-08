package com.formcheck.ai.ui.screens

import android.util.Log
import android.util.Size
import androidx.annotation.OptIn
import java.util.concurrent.atomic.AtomicReference
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.formcheck.ai.data.RepLog
import com.formcheck.ai.domain.AngleUtils
import com.formcheck.ai.domain.Point3D
import com.formcheck.ai.domain.analyzers.FormState
import com.formcheck.ai.domain.analyzers.LungeAnalyzer
import com.formcheck.ai.domain.analyzers.PushupAnalyzer
import com.formcheck.ai.domain.analyzers.SquatAnalyzer
import com.formcheck.ai.domain.analyzers.ExerciseRulesRegistry
import com.formcheck.ai.domain.repcounter.RepCounter
import androidx.compose.foundation.clickable
import com.formcheck.ai.pose.PoseDetectorProcessor
import com.formcheck.ai.pose.PoseSkeletonCanvas
import com.formcheck.ai.ui.screens.components.CheckpointList
import com.formcheck.ai.ui.screens.components.FormGauge
import com.formcheck.ai.ui.screens.components.FeedbackCard
import com.formcheck.ai.ui.theme.CoralPrimary
import com.formcheck.ai.ui.theme.CreamCanvas
import com.formcheck.ai.ui.theme.Hairline
import com.formcheck.ai.ui.theme.InkText
import com.formcheck.ai.ui.theme.MutedText
import com.formcheck.ai.ui.theme.SurfaceDark
import kotlinx.coroutines.delay

enum class WorkoutState {
    POSITIONING,
    COUNTDOWN,
    ACTIVE
}

@OptIn(ExperimentalGetImage::class)
@Composable
fun WorkoutScreen(
    exerciseType: String,
    targetRepGoal: Int,
    routineName: String? = null,
    routineProgress: String? = null,
    onEndSession: (Int, Int, Int, Int, List<RepLog>) -> Unit, // reps, avgScore, durationSeconds, targetGoal, repHistory
    onSpeakFeedback: (String) -> Unit,
    onPlayRepBeep: () -> Unit,
    onPlayGoalReachedChime: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Workout state
    var workoutState by remember { mutableStateOf(WorkoutState.POSITIONING) }
    var countdownSeconds by remember { mutableIntStateOf(3) }

    // Session states
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var repsCount by remember { mutableIntStateOf(0) }
    val repScores = remember { mutableListOf<Int>() }
    val frameScores = remember { mutableListOf<Int>() }
    var hasGoalBeenReached by remember { mutableStateOf(false) }
    var activeCombo by remember { mutableIntStateOf(0) }
    var currentTargetGoal by remember { mutableStateOf(targetRepGoal) }

    // Real-time Pose States
    var currentLandmarks by remember { mutableStateOf<List<Point3D>>(emptyList()) }
    var srcWidth by remember { mutableIntStateOf(0) }
    var srcHeight by remember { mutableIntStateOf(0) }
    var formState by remember { mutableStateOf<FormState?>(null) }

    // Thread-safe reference to the previous frame's (smoothed) landmarks for EMA
    val previousLandmarksRef = remember { AtomicReference<List<Point3D>?>(null) }

    val isStaticHold = remember(exerciseType) {
        ExerciseRulesRegistry.getInfo(exerciseType)?.isStaticHold == true
    }

    // State machine instances
    val repCounter = remember { RepCounter(exerciseType) }
    var currentPhaseString by remember { mutableStateOf("standing") }

    // Timer effect
    LaunchedEffect(workoutState, currentTargetGoal) {
        if (workoutState == WorkoutState.ACTIVE) {
            while (true) {
                delay(1000)
                elapsedSeconds++
                if (isStaticHold && elapsedSeconds >= currentTargetGoal && !hasGoalBeenReached) {
                    hasGoalBeenReached = true
                    onPlayGoalReachedChime()
                }
            }
        }
    }

    // Countdown effect
    LaunchedEffect(workoutState) {
        if (workoutState == WorkoutState.COUNTDOWN) {
            onSpeakFeedback("Get ready!")
            delay(1000)
            while (countdownSeconds > 0) {
                onSpeakFeedback("$countdownSeconds")
                delay(1000)
                countdownSeconds--
            }
            onSpeakFeedback("Start!")
            workoutState = WorkoutState.ACTIVE
        }
    }

    // Debounce speak tracker
    var lastFeedbackMessage by remember { mutableStateOf("") }
    LaunchedEffect(formState?.feedbackMessage) {
        val msg = formState?.feedbackMessage
        if (workoutState == WorkoutState.ACTIVE && !msg.isNullOrEmpty() && msg != lastFeedbackMessage) {
            onSpeakFeedback(msg)
            lastFeedbackMessage = msg
        }
    }

    // Pose analysis callback
    val poseProcessor = remember {
        PoseDetectorProcessor(
            onPoseDetected = { landmarks, width, height ->
                srcWidth = width
                srcHeight = height

                // Apply velocity-adaptive EMA smoothing on the camera thread
                val smoothed = AngleUtils.smoothLandmarks(
                    current  = landmarks,
                    previous = previousLandmarksRef.get()
                )
                previousLandmarksRef.set(smoothed)
                currentLandmarks = smoothed

                val isBodyVisible = landmarks.isNotEmpty() &&
                        listOf(11, 12, 23, 24, 25, 26, 27, 28).all {
                            it < landmarks.size && landmarks[it].visibility > 0.5f
                        }

                if (workoutState == WorkoutState.POSITIONING && isBodyVisible) {
                    workoutState = WorkoutState.COUNTDOWN
                }

                if (workoutState == WorkoutState.ACTIVE) {
                    // Analyze current frame posture
                    val frameState = ExerciseRulesRegistry.analyze(exerciseType, smoothed, currentPhaseString)

                    if (frameState.isValid) {
                        formState = frameState
                        frameScores.add(frameState.overallScore)

                        if (!isStaticHold) {
                            // Pass angle to rep state machine tick
                            val angle = when (exerciseType) {
                                "jumping_jacks" -> frameState.angles["arms"] ?: 180.0
                                "arm_circles" -> frameState.angles["elbows"] ?: 180.0
                                "torso_twists" -> frameState.angles["twist"] ?: 180.0
                                "hip_circles" -> frameState.angles["hip"] ?: 180.0
                                "high_knees" -> frameState.angles["knee_lift"] ?: 180.0
                                "butt_kicks" -> frameState.angles["knee_flex"] ?: 180.0
                                "pushup" -> frameState.angles["elbow"] ?: 180.0
                                "pike_pushup" -> frameState.angles["elbow"] ?: 180.0
                                "tricep_dips" -> frameState.angles["elbow"] ?: 180.0
                                "shoulder_taps" -> frameState.angles["elbow"] ?: 180.0
                                "bicep_curl" -> frameState.angles["elbow"] ?: 180.0
                                "lunge" -> minOf(frameState.angles["leftKnee"] ?: 180.0, frameState.angles["rightKnee"] ?: 180.0)
                                "sumo_squat" -> frameState.angles["knee"] ?: 180.0
                                "glute_bridge" -> frameState.angles["hip"] ?: 180.0
                                "side_lunges" -> minOf(frameState.angles["leftKnee"] ?: 180.0, frameState.angles["rightKnee"] ?: 180.0)
                                "calf_raises" -> frameState.angles["ankle"] ?: 180.0
                                "bicycle_crunches" -> minOf(frameState.angles["leftKnee"] ?: 180.0, frameState.angles["rightKnee"] ?: 180.0)
                                "mountain_climbers" -> frameState.angles["hip"] ?: 180.0
                                "bird_dog" -> frameState.angles["arm"] ?: 180.0
                                else -> frameState.angles["knee"] ?: 180.0
                            }

                            val repResult = repCounter.tick(angle, frameState.overallScore.toDouble())
                            currentPhaseString = repResult.phase.toString()

                            if (repResult.justCompleted) {
                                repsCount = repResult.repCount
                                repScores.add(repResult.lastRepScore)
                                onPlayRepBeep()

                                if (repResult.lastRepScore >= 85) {
                                    activeCombo++
                                } else {
                                    activeCombo = 0
                                }

                                if (repResult.repCount >= currentTargetGoal && !hasGoalBeenReached) {
                                    hasGoalBeenReached = true
                                    onPlayGoalReachedChime()
                                }
                            }
                        }
                    } else {
                        formState = null
                    }
                }
            },
            onError = { e ->
                Log.e("WorkoutScreen", "ML Kit inference error", e)
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            poseProcessor.close()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceDark)
    ) {
        // 1. Session Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = exerciseType.split("_").joinToString(" ") { it.replaceFirstChar { c -> c.uppercaseChar() } },
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    if (routineProgress != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "($routineProgress)",
                            color = CoralPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
                if (routineName != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = routineName,
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 12.sp
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                val min = elapsedSeconds / 60
                val sec = elapsedSeconds % 60
                Text(
                    text = String.format("%02d:%02d", min, sec),
                    color = Color.White.copy(alpha = 0.6f),
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontSize = 14.sp
                )
            }

            Button(
                onClick = {
                    val avg = if (isStaticHold) {
                        if (frameScores.isNotEmpty()) frameScores.average().toInt() else 100
                    } else {
                        if (repScores.isNotEmpty()) repScores.average().toInt() else 0
                    }
                    val history = if (isStaticHold) {
                        frameScores.mapIndexed { idx, score ->
                            RepLog(timestamp = System.currentTimeMillis() + idx, score = score)
                        }
                    } else {
                        repScores.mapIndexed { idx, score ->
                            RepLog(timestamp = System.currentTimeMillis() + idx, score = score)
                        }
                    }
                    val finalReps = if (isStaticHold) elapsedSeconds else repsCount
                    onEndSession(finalReps, avg, elapsedSeconds, currentTargetGoal, history)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = CoralPrimary,
                    contentColor = CreamCanvas
                ),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                modifier = Modifier.height(36.dp)
            ) {
                Text("End Session", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
        
        Spacer(modifier = Modifier.height(4.dp))

        // 2. Camera View & Overlay (Aspect Ratio locked to 4:3 or full weight fill)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black)
        ) {
            // Camera Preview View
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    val executor = ContextCompat.getMainExecutor(ctx)
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

                    cameraProviderFuture.addListener({
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }

                        val imageAnalysis = ImageAnalysis.Builder()
                            .setTargetResolution(Size(640, 480))
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()

                        imageAnalysis.setAnalyzer(executor, poseProcessor)

                        try {
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_FRONT_CAMERA,
                                preview,
                                imageAnalysis
                            )
                        } catch (e: Exception) {
                            Log.e("CameraX", "Binding camera failed", e)
                        }
                    }, executor)
                    previewView
                },
                modifier = Modifier.fillMaxSize()
            )

            // Drawing Pose Overlay
            PoseSkeletonCanvas(
                landmarks = currentLandmarks,
                formState = formState,
                srcWidth = srcWidth,
                srcHeight = srcHeight,
                isFrontCamera = true,
                modifier = Modifier.fillMaxSize()
            )

            // Celebratory visual overlay
            if (hasGoalBeenReached) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 16.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CoralPrimary.copy(alpha = 0.9f))
                        .border(2.dp, Color.White, RoundedCornerShape(8.dp))
                        .padding(horizontal = 24.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "🎉 Target Goal Reached! 🎉",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }

            // Large Countdown Number Overlay
            if (workoutState == WorkoutState.COUNTDOWN) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$countdownSeconds",
                        color = Color.White,
                        fontSize = 120.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black.copy(alpha = 0.5f))
                            .padding(horizontal = 48.dp, vertical = 12.dp)
                    )
                }
            }

            // Dynamic Silhouette Guide (when no body is tracked)
            val isBodyVisible = currentLandmarks.isNotEmpty() &&
                    listOf(11, 12, 23, 24, 25, 26, 27, 28).all {
                        it < currentLandmarks.size && currentLandmarks[it].visibility > 0.5f
                    }

            if (!isBodyVisible) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    // Silhouette Guide Overlay
                    Canvas(modifier = Modifier.size(160.dp, 320.dp)) {
                        drawOval(
                            color = Color.Green.copy(alpha = 0.4f),
                            style = Stroke(
                                width = 4f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 15f), 0f)
                            )
                        )
                    }

                    Text(
                        text = "Step back until your full body is visible",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 24.dp)
                            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // 3. Bottom HUD Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Form Score Circular Gauge
                Box(
                    modifier = Modifier
                        .background(SurfaceDark.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                        .padding(16.dp)
                        .weight(1.2f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "FORM SCORE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.5f),
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        FormGauge(score = formState?.overallScore ?: 0, size = 80.dp, textColor = Color.White)
                    }
                }

                // Rep/Hold Panel
                Box(
                    modifier = Modifier
                        .background(SurfaceDark.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                        .padding(16.dp)
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 116.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (isStaticHold) "HOLD TIME" else "REPETITIONS",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.5f),
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isStaticHold) "$elapsedSeconds / ${currentTargetGoal}s" else "$repsCount / $currentTargetGoal",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoralPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // Goal Adjuster
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.1f))
                                    .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                                    .clickable {
                                        if (currentTargetGoal > 5) {
                                            currentTargetGoal -= 5
                                        } else if (currentTargetGoal > 1) {
                                            currentTargetGoal -= 1
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "−",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            
                            Text(
                                text = "GOAL",
                                fontSize = 10.sp,
                                color = Color.White.copy(alpha = 0.5f),
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                            
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.1f))
                                    .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                                    .clickable {
                                        if (currentTargetGoal >= 5) {
                                            currentTargetGoal += 5
                                        } else {
                                            currentTargetGoal += 1
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        if (!isStaticHold) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = currentPhaseString.uppercase(),
                                fontSize = 10.sp,
                                color = Color.White.copy(alpha = 0.6f),
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                        }

                        if (activeCombo >= 2) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CoralPrimary.copy(alpha = 0.2f))
                                    .border(1.dp, CoralPrimary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("🔥", fontSize = 10.sp)
                                Text(
                                    text = "$activeCombo COMBO",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CoralPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Checkpoints checklist
            formState?.let { fs ->
                CheckpointList(
                    checkpoints = fs.checkpoints,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Coaching Cue feedback text card
            FeedbackCard(
                message = when (workoutState) {
                    WorkoutState.POSITIONING -> "Position yourself in the camera frame to begin tracking."
                    WorkoutState.COUNTDOWN -> "Get ready! Starting in $countdownSeconds..."
                    WorkoutState.ACTIVE -> formState?.feedbackMessage ?: "Great form! Keep going."
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
