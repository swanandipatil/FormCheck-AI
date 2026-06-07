package com.formcheck.ai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcheck.ai.data.WorkoutSessionEntity
import com.formcheck.ai.ui.screens.components.WorkoutGoalDialog
import com.formcheck.ai.ui.screens.components.WorkoutTrendChart
import com.formcheck.ai.ui.screens.components.SessionDetailDialog
import com.formcheck.ai.ui.theme.BodyText
import com.formcheck.ai.ui.theme.CoralPrimary
import com.formcheck.ai.ui.theme.CreamCanvas
import com.formcheck.ai.ui.theme.Hairline
import com.formcheck.ai.ui.theme.InkText
import com.formcheck.ai.ui.theme.MutedText
import com.formcheck.ai.ui.theme.SurfaceCard
import com.formcheck.ai.ui.theme.SurfaceDark

@Composable
fun DashboardScreen(
    sessions: List<WorkoutSessionEntity>,
    onStartWorkout: (String, Int) -> Unit,
    onDeleteSession: (String) -> Unit,
    onClearHistory: () -> Unit
) {
    val totalReps = sessions.sumOf { it.reps }
    val totalWorkouts = sessions.size
    val averageScore = if (sessions.isNotEmpty()) {
        sessions.sumOf { it.avgScore } / sessions.size
    } else {
        0
    }

    var showGoalDialogForExercise by remember { mutableStateOf<String?>(null) }
    var selectedDetailSession by remember { mutableStateOf<WorkoutSessionEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamCanvas)
    ) {
        // 1. Top Navigation Bar (Claude Style)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .background(CreamCanvas)
                .border(width = 1.dp, color = Hairline, shape = RoundedCornerShape(bottomStart = 0.dp, bottomEnd = 0.dp))
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Spike mark representation
                Box(
                    modifier = Modifier.size(22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("*", fontSize = 28.sp, color = CoralPrimary, fontWeight = FontWeight.Light, modifier = Modifier.rotate(15f))
                }
                Text(
                    text = "FormCheck",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-0.5).sp
                    ),
                    color = InkText
                )
                Text(
                    text = "AI",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Normal
                    ),
                    color = CoralPrimary
                )
            }
            
            Text(
                text = "Privacy First",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontSize = 11.sp
                ),
                color = MutedText,
                modifier = Modifier
                    .border(1.dp, Hairline, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            contentPadding = PaddingValues(vertical = 24.dp)
        ) {
            // Hero Title
            item {
                Column(modifier = Modifier.padding(vertical = 12.dp)) {
                    Text(
                        text = "FormCheck AI",
                        style = MaterialTheme.typography.displayMedium,
                        color = InkText
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "A browser-proven personal exercise coach, now running entirely native on your Android device.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = BodyText
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Exercise Selection Cards
            item {
                Text(
                    text = "START A SESSION",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    ),
                    color = MutedText
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ExerciseStartCard("Squat", "Tracks knee alignment, back lean, forward knee travel, and squat depth.", "squat") { showGoalDialogForExercise = it }
                    ExerciseStartCard("Push-up", "Tracks elbow flexion, push-up depth, and body plank line posture.", "pushup") { showGoalDialogForExercise = it }
                    ExerciseStartCard("Lunge", "Tracks double knee bend angles and back posture verticality.", "lunge") { showGoalDialogForExercise = it }
                }
                Spacer(modifier = Modifier.height(32.dp))
            }

            // Analytics Insights
            item {
                var isExpanded by remember { mutableStateOf(true) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ANALYTICS INSIGHTS",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        ),
                        color = MutedText
                    )

                    Text(
                        text = if (isExpanded) "Hide" else "Show",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = CoralPrimary,
                        modifier = Modifier
                            .clickable { isExpanded = !isExpanded }
                            .padding(4.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                if (isExpanded) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Hairline, RoundedCornerShape(12.dp)),
                        colors = CardDefaults.cardColors(
                            containerColor = SurfaceCard
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "COMBINED FORM TREND",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MutedText,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            WorkoutTrendChart(
                                sessions = sessions,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(32.dp))
                } else {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // Stats Dashboard
            item {
                Text(
                    text = "WEEKLY METRICS",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    ),
                    color = MutedText
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard("Workouts", "$totalWorkouts", Modifier.weight(1f))
                    StatCard("Reps Done", "$totalReps", Modifier.weight(1f))
                    StatCard("Avg Score", if (totalWorkouts > 0) "$averageScore%" else "--", Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(32.dp))
            }

            // History Log Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "HISTORY LOG",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        ),
                        color = MutedText
                    )
                    if (sessions.isNotEmpty()) {
                        Text(
                            text = "Clear All",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = CoralPrimary,
                            modifier = Modifier
                                .clickable { onClearHistory() }
                                .padding(4.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (sessions.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceCard, shape = RoundedCornerShape(12.dp))
                            .border(1.dp, Hairline, shape = RoundedCornerShape(12.dp))
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No workout logs found. Start your first session above!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedText,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(sessions, key = { it.id }) { session ->
                    HistoryCard(
                        session = session,
                        onClick = { selectedDetailSession = session },
                        onDelete = onDeleteSession
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }

        showGoalDialogForExercise?.let { exerciseKey ->
            WorkoutGoalDialog(
                exerciseName = exerciseKey,
                onStartWorkout = { targetGoal ->
                    onStartWorkout(exerciseKey, targetGoal)
                    showGoalDialogForExercise = null
                },
                onDismiss = {
                    showGoalDialogForExercise = null
                }
            )
        }

        selectedDetailSession?.let { session ->
            SessionDetailDialog(
                session = session,
                onDismiss = { selectedDetailSession = null },
                onDelete = { id ->
                    onDeleteSession(id)
                    selectedDetailSession = null
                }
            )
        }
    }
}

@Composable
fun ExerciseStartCard(
    title: String,
    description: String,
    exerciseKey: String,
    onStart: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceCard, shape = RoundedCornerShape(12.dp))
            .border(1.dp, Hairline, shape = RoundedCornerShape(12.dp))
            .clickable { onStart(exerciseKey) }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = InkText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = BodyText
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(CoralPrimary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Start Workout",
                tint = CreamCanvas,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(SurfaceCard, shape = RoundedCornerShape(12.dp))
            .border(1.dp, Hairline, shape = RoundedCornerShape(12.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MutedText,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = InkText,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun HistoryCard(
    session: WorkoutSessionEntity,
    onClick: () -> Unit,
    onDelete: (String) -> Unit
) {
    val scoreColor = when {
        session.avgScore >= 80 -> Color(0xFF5DB872)
        session.avgScore >= 50 -> Color(0xFFD4A017)
        else -> Color(0xFFC64545)
    }

    val isGoalAchieved = session.reps >= session.targetGoal

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CreamCanvas, shape = RoundedCornerShape(12.dp))
            .border(1.dp, Hairline, shape = RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = session.exercise.replaceFirstChar { it.uppercaseChar() },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = InkText
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(scoreColor.copy(alpha = 0.15f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${session.avgScore}% Form",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = scoreColor
                    )
                }
                if (isGoalAchieved) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF5DB872).copy(alpha = 0.15f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Goal Achieved",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = Color(0xFF5DB872)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${session.reps} / ${session.targetGoal} reps  •  ${session.durationSeconds / 60}m ${session.durationSeconds % 60}s",
                style = MaterialTheme.typography.bodyMedium,
                color = BodyText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = session.dateString,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                color = MutedText
            )
        }

        IconButton(onClick = { onDelete(session.id) }) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = "Delete record",
                tint = MutedText.copy(alpha = 0.6f)
            )
        }
    }
}
