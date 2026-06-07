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
                                    if (isCameraPermissionGranted.value) {
                                        activeScreen = "workout"
                                    } else {
                                        requestPermissionLauncher.launch(Manifest.permission.CAMERA)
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
                            WorkoutScreen(
                                exerciseType = selectedExercise,
                                targetRepGoal = targetGoal,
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
                                activeScreen = "dashboard"
                            },
                            onDiscard = {
                                showSummaryDialog = false
                                activeScreen = "dashboard"
                            },
                            onDismiss = {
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
