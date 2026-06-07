package com.formcheck.ai

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.formcheck.ai.data.RepLog
import com.formcheck.ai.data.WorkoutSessionEntity
import com.formcheck.ai.domain.analyzers.ExerciseRulesRegistry
import com.formcheck.ai.ui.screens.DashboardScreen
import com.formcheck.ai.ui.screens.WorkoutScreen
import com.formcheck.ai.ui.screens.components.SummaryDialog
import com.formcheck.ai.ui.theme.FormCheckTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {

    private val viewModel: WorkoutViewModel by viewModels {
        WorkoutViewModelFactory((application as FormCheckApplication).repository)
    }

    private var tts: TextToSpeech? = null
    private var toneGenerator: ToneGenerator? = null

    // Permission request launcher
    private var isCameraPermissionGranted = mutableStateOf(false)
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        isCameraPermissionGranted.value = isGranted
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize Text-To-Speech
        tts = TextToSpeech(this, this)
        // Initialize ToneGenerator for rep sound beep
        try {
            toneGenerator = ToneGenerator(AudioManager.STREAM_MUSIC, 100)
        } catch (e: Exception) {
            Log.e("MainActivity", "Failed to initialize ToneGenerator", e)
        }

        // Check initial permission state
        isCameraPermissionGranted.value = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        setContent {
            FormCheckTheme {
                val sessions by viewModel.allSessions.collectAsState(initial = emptyList())
                var activeScreen by remember { mutableStateOf("dashboard") }
                var selectedExercise by remember { mutableStateOf("squat") }
                var targetGoal by remember { mutableStateOf(10) }

                // Routine playlist tracking states
                var activeRoutineId by remember { mutableStateOf<String?>(null) }
                var remainingExercises by remember { mutableStateOf<List<String>>(emptyList()) }

                // Custom dynamic routine playlist: List of Pair(exerciseKey, customGoal)
                var customRoutineList by remember { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }
                var customRoutineName by remember { mutableStateOf<String?>(null) }
                var customRoutineTotalSize by remember { mutableStateOf(0) }

                // Dialog states
                var showSummaryDialog by remember { mutableStateOf(false) }
                var summaryReps by remember { mutableStateOf(0) }
                var summaryAvgScore by remember { mutableStateOf(0) }
                var summaryDuration by remember { mutableStateOf(0) }
                var summaryRepHistory by remember { mutableStateOf<List<RepLog>>(emptyList()) }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (activeScreen) {
                        "dashboard" -> {
                            DashboardScreen(
                                sessions = sessions,
                                onStartWorkout = { exercise, goal ->
                                    selectedExercise = exercise
                                    targetGoal = goal
                                    activeRoutineId = null
                                    remainingExercises = emptyList()
                                    customRoutineList = emptyList()
                                    customRoutineName = null
                                    customRoutineTotalSize = 0
                                    if (isCameraPermissionGranted.value) {
                                        activeScreen = "workout"
                                    } else {
                                        requestPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                onStartRoutine = { routineId ->
                                    val routine = prePlannedRoutines.find { it.id == routineId }
                                    if (routine != null && routine.exercises.isNotEmpty()) {
                                        activeRoutineId = routine.id
                                        val firstEx = routine.exercises.first()
                                        selectedExercise = firstEx
                                        targetGoal = ExerciseRulesRegistry.getInfo(firstEx)?.defaultGoal ?: 10
                                        remainingExercises = routine.exercises.drop(1)
                                        customRoutineList = emptyList()
                                        customRoutineName = null
                                        customRoutineTotalSize = 0
                                        if (isCameraPermissionGranted.value) {
                                            activeScreen = "workout"
                                        } else {
                                            requestPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    }
                                },
                                onStartCustomRoutine = { categoryName, exercisesWithGoals ->
                                    if (exercisesWithGoals.isNotEmpty()) {
                                        customRoutineList = exercisesWithGoals
                                        customRoutineName = categoryName
                                        customRoutineTotalSize = exercisesWithGoals.size
                                        activeRoutineId = null
                                        remainingExercises = emptyList()
                                        
                                        val firstPair = exercisesWithGoals.first()
                                        selectedExercise = firstPair.first
                                        targetGoal = firstPair.second
                                        if (isCameraPermissionGranted.value) {
                                            activeScreen = "workout"
                                        } else {
                                            requestPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    }
                                },
                                onDeleteSession = { id ->
                                    viewModel.deleteSessionById(id)
                                },
                                onClearHistory = {
                                    viewModel.clearAllHistory()
                                }
                            )
                        }
                        "workout" -> {
                            val currentRoutine = prePlannedRoutines.find { it.id == activeRoutineId }
                            val isCustom = customRoutineList.isNotEmpty()
                            val totalEx = if (isCustom) customRoutineTotalSize else (currentRoutine?.exercises?.size ?: 0)
                            val currentIdx = if (isCustom) {
                                customRoutineTotalSize - customRoutineList.size + 1
                            } else {
                                if (totalEx > 0) totalEx - remainingExercises.size else 0
                            }
                            val routineProgress = if (isCustom || currentRoutine != null) {
                                "Exercise $currentIdx of $totalEx"
                            } else null
                            val nameOfRoutine = if (isCustom) customRoutineName else currentRoutine?.name

                            WorkoutScreen(
                                exerciseType = selectedExercise,
                                targetRepGoal = targetGoal,
                                routineName = nameOfRoutine,
                                routineProgress = routineProgress,
                                onEndSession = { reps, avgScore, duration, goal, repHistory ->
                                    summaryReps = reps
                                    summaryAvgScore = avgScore
                                    summaryDuration = duration
                                    targetGoal = goal
                                    summaryRepHistory = repHistory
                                    showSummaryDialog = true
                                },
                                onSpeakFeedback = { message ->
                                    speak(message)
                                },
                                onPlayRepBeep = {
                                    playBeep()
                                },
                                onPlayGoalReachedChime = {
                                    playGoalReachedChime()
                                }
                            )
                        }
                    }

                    if (showSummaryDialog) {
                        SummaryDialog(
                            reps = summaryReps,
                            avgScore = summaryAvgScore,
                            durationSeconds = summaryDuration,
                            onSave = {
                                val sdf = SimpleDateFormat("MMM d, yyyy, h:mm a", Locale.US)
                                val dateStr = sdf.format(Date())
                                
                                val newSession = WorkoutSessionEntity(
                                    id = UUID.randomUUID().toString(),
                                    exercise = selectedExercise,
                                    reps = summaryReps,
                                    avgScore = summaryAvgScore,
                                    durationSeconds = summaryDuration,
                                    dateString = dateStr,
                                    timestamp = System.currentTimeMillis(),
                                    targetGoal = targetGoal,
                                    repHistory = summaryRepHistory
                                )
                                viewModel.insertSession(newSession)
                                showSummaryDialog = false
                                
                                if (customRoutineList.isNotEmpty()) {
                                    val nextRemaining = customRoutineList.drop(1)
                                    customRoutineList = nextRemaining
                                    if (nextRemaining.isNotEmpty()) {
                                        val nextPair = nextRemaining.first()
                                        selectedExercise = nextPair.first
                                        targetGoal = nextPair.second
                                        activeScreen = "workout"
                                    } else {
                                        customRoutineName = null
                                        customRoutineTotalSize = 0
                                        activeScreen = "dashboard"
                                    }
                                } else if (remainingExercises.isNotEmpty()) {
                                    val nextEx = remainingExercises.first()
                                    selectedExercise = nextEx
                                    targetGoal = ExerciseRulesRegistry.getInfo(nextEx)?.defaultGoal ?: 10
                                    remainingExercises = remainingExercises.drop(1)
                                    activeScreen = "workout"
                                } else {
                                    activeRoutineId = null
                                    activeScreen = "dashboard"
                                }
                            },
                            onDiscard = {
                                activeRoutineId = null
                                remainingExercises = emptyList()
                                customRoutineList = emptyList()
                                customRoutineName = null
                                customRoutineTotalSize = 0
                                showSummaryDialog = false
                                activeScreen = "dashboard"
                            },
                            onDismiss = {
                                activeRoutineId = null
                                remainingExercises = emptyList()
                                customRoutineList = emptyList()
                                customRoutineName = null
                                customRoutineTotalSize = 0
                                showSummaryDialog = false
                                activeScreen = "dashboard"
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
        } else {
            Log.e("MainActivity", "TTS Initialization failed")
        }
    }

    private var lastSpokenTimeMs: Long = 0L

    private fun speak(text: String) {
        val now = System.currentTimeMillis()
        if (now - lastSpokenTimeMs >= 3000) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
            lastSpokenTimeMs = now
        }
    }

    private fun playBeep() {
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
        } catch (e: Exception) {
            Log.e("MainActivity", "Beep error", e)
        }
    }

    private fun playGoalReachedChime() {
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_CDMA_CONFIRM, 300)
        } catch (e: Exception) {
            Log.e("MainActivity", "Chime error", e)
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        toneGenerator?.release()
        super.onDestroy()
    }
}

data class Routine(
    val id: String,
    val name: String,
    val description: String,
    val icon: String,
    val exercises: List<String>
)

val prePlannedRoutines = listOf(
    Routine(
        id = "quick_warmup",
        name = "Quick Warm-up",
        description = "Get your heart rate up and joints active.",
        icon = "🔥",
        exercises = listOf("jumping_jacks", "arm_circles", "torso_twists", "hip_circles", "high_knees")
    ),
    Routine(
        id = "full_body",
        name = "Full Body Blast",
        description = "A complete upper, lower, and core mix.",
        icon = "⚡",
        exercises = listOf("jumping_jacks", "squat", "pushup", "lunge", "plank")
    ),
    Routine(
        id = "upper_body",
        name = "Upper Body Tone",
        description = "Target shoulders, chest, and arms.",
        icon = "💪",
        exercises = listOf("pushup", "pike_pushup", "tricep_dips", "shoulder_taps", "bicep_curl")
    ),
    Routine(
        id = "leg_day",
        name = "Leg Day Strength",
        description = "Build strong quads, glutes, and calves.",
        icon = "🦵",
        exercises = listOf("squat", "lunge", "sumo_squat", "glute_bridge", "side_lunges", "calf_raises")
    ),
    Routine(
        id = "core_sculpt",
        name = "Core Sculpt",
        description = "Strengthen your abs and obliques.",
        icon = "🎯",
        exercises = listOf("plank", "side_plank", "bicycle_crunches", "mountain_climbers", "bird_dog")
    )
)

