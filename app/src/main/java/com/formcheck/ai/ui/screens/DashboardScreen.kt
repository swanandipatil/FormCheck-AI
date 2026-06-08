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
import androidx.compose.foundation.shape.CircleShape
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
import com.formcheck.ai.ui.screens.components.FormCheckLogo
import com.formcheck.ai.domain.analyzers.ExerciseRulesRegistry
import com.formcheck.ai.Routine
import com.formcheck.ai.prePlannedRoutines
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextOverflow
import android.widget.Toast
import com.formcheck.ai.domain.gamification.GamificationRules
import androidx.compose.foundation.layout.fillMaxHeight
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun DashboardScreen(
    sessions: List<WorkoutSessionEntity>,
    onStartWorkout: (String, Int) -> Unit,
    onStartRoutine: (String) -> Unit,
    onStartCustomRoutine: (String, List<Pair<String, Int>>) -> Unit,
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

    var selectedDetailSession by remember { mutableStateOf<WorkoutSessionEntity?>(null) }
    var activeCategoryDetail by remember { mutableStateOf<String?>(null) }
    var customExerciseGoals by remember { mutableStateOf(mapOf<String, Int>()) }

    val gamificationStats = remember(sessions) {
        GamificationRules.calculateStats(sessions)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamCanvas)
    ) {
        // 1. Top Navigation Bar (FormCheck Style)
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .background(CreamCanvas)
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FormCheckLogo(modifier = Modifier.size(26.dp))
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
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Hairline)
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

            // Gamification Progress Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, Hairline, RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(
                        containerColor = SurfaceCard
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "LEVEL ${gamificationStats.currentLevel}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp
                                    ),
                                    color = InkText
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${gamificationStats.xpInCurrentLevel} / ${gamificationStats.xpForNextLevel} XP to Level Up",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedText
                                )
                            }
                            
                            val hasStreak = gamificationStats.currentStreak > 0
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (hasStreak) CoralPrimary.copy(alpha = 0.15f) else Hairline.copy(alpha = 0.3f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .border(1.dp, if (hasStreak) CoralPrimary.copy(alpha = 0.3f) else Hairline, RoundedCornerShape(20.dp))
                                    .alpha(if (hasStreak) 1f else 0.6f)
                            ) {
                                Text("🔥", fontSize = 14.sp)
                                Text(
                                    text = "${gamificationStats.currentStreak} Day Streak",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    ),
                                    color = if (hasStreak) CoralPrimary else MutedText
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        // Custom styled progress bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Hairline)
                        ) {
                            if (gamificationStats.levelProgress > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(gamificationStats.levelProgress)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(CoralPrimary)
                                )
                            }
                        }

                        // Premium Streak timeline tracker
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "WEEKLY STREAK",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MutedText,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        StreakTimeline(sessions = sessions)
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            if (activeCategoryDetail == null) {
                // 2. Pre-planned Recommended Routines Section
                item {
                    Text(
                        text = "RECOMMENDED ROUTINES",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        ),
                        color = MutedText
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                    ) {
                        items(prePlannedRoutines) { routine ->
                            Card(
                                modifier = Modifier
                                    .width(220.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onStartRoutine(routine.id) }
                                    .border(1.dp, Hairline, RoundedCornerShape(12.dp)),
                                colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(routine.icon, fontSize = 20.sp)
                                        Text(
                                            text = routine.name,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = InkText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = routine.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = BodyText,
                                        minLines = 2,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "${routine.exercises.size} Exercises",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CoralPrimary
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }

                // 3. Training Focus Areas Grid
                item {
                    Text(
                        text = "TRAINING FOCUS AREAS",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        ),
                        color = MutedText
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CategoryFocusCard(
                            title = "Upper Body",
                            description = "Chest, shoulders, arms & back strength",
                            icon = "💪",
                            categoryKey = "upper",
                            count = ExerciseRulesRegistry.exercises.count { it.category == "upper" },
                            onClick = { activeCategoryDetail = "upper" },
                            modifier = Modifier.weight(1f)
                        )
                        CategoryFocusCard(
                            title = "Lower Body",
                            description = "Glutes, quads, hamstrings & calves",
                            icon = "🦵",
                            categoryKey = "lower",
                            count = ExerciseRulesRegistry.exercises.count { it.category == "lower" },
                            onClick = { activeCategoryDetail = "lower" },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CategoryFocusCard(
                            title = "Core Strength",
                            description = "Abs, obliques, and stability posture",
                            icon = "🎯",
                            categoryKey = "core",
                            count = ExerciseRulesRegistry.exercises.count { it.category == "core" },
                            onClick = { activeCategoryDetail = "core" },
                            modifier = Modifier.weight(1f)
                        )
                        CategoryFocusCard(
                            title = "Warmups",
                            description = "Mobilize joints & prepare your body",
                            icon = "🔥",
                            categoryKey = "warmup",
                            count = ExerciseRulesRegistry.exercises.count { it.category == "warmup" },
                            onClick = { activeCategoryDetail = "warmup" },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(28.dp))
                }

                // 4. Analytics Insights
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

                // 5. Stats Dashboard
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

                // 6. Achievements Badges drawer
                item {
                    val context = LocalContext.current
                    Text(
                        text = "ACHIEVEMENTS",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        ),
                        color = MutedText
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Hairline, RoundedCornerShape(12.dp)),
                        colors = CardDefaults.cardColors(
                            containerColor = SurfaceCard
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(gamificationStats.badges) { badge ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(76.dp)
                                        .clickable {
                                            Toast.makeText(context, "${badge.title}: ${badge.description}", Toast.LENGTH_SHORT).show()
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(CircleShape)
                                            .background(if (badge.isUnlocked) CoralPrimary.copy(alpha = 0.15f) else Hairline.copy(alpha = 0.5f))
                                            .border(1.dp, if (badge.isUnlocked) CoralPrimary else Hairline, CircleShape)
                                            .alpha(if (badge.isUnlocked) 1f else 0.4f),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = badge.icon,
                                            fontSize = 24.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = badge.title,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (badge.isUnlocked) InkText else MutedText,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(32.dp))
                }

                // 7. History Log Header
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
            } else {
                // Category Detail Config view
                val currentCat = activeCategoryDetail!!
                val catExercises = ExerciseRulesRegistry.exercises.filter { it.category == currentCat }

                // Header and Configuration Card
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = "←",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoralPrimary,
                            modifier = Modifier
                                .clickable { activeCategoryDetail = null }
                                .padding(8.dp)
                        )
                        Text(
                            text = when(currentCat) {
                                "upper" -> "Upper Body Focus"
                                "lower" -> "Lower Body Focus"
                                "core" -> "Core Sculpt Focus"
                                "warmup" -> "Warmup & Prep"
                                else -> "Workout Config"
                            },
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = InkText
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Hairline, RoundedCornerShape(16.dp))
                            .padding(bottom = 24.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(
                                text = when(currentCat) {
                                    "upper" -> "Focuses on building upper body muscle, targeting chest (pushups), shoulders (pike pushups), triceps (dips), and arms (bicep curls)."
                                    "lower" -> "Develops comprehensive leg strength and flexibility with squats, lunges, side lunges, glute bridges, and calf raises."
                                    "core" -> "Targets deep core stabilizer muscles, bracing your stomach, obliques, and lower back with plank, side plank, bird dog, and mountain climbers."
                                    "warmup" -> "Prepares muscles, raises body temperature, and increases joint mobility with high knees, arm circles, jumping jacks, and twists."
                                    else -> ""
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = BodyText
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            
                            Button(
                                onClick = {
                                    val playlist = catExercises.map { ex ->
                                        val customGoal = customExerciseGoals[ex.key] ?: ex.defaultGoal
                                        ex.key to customGoal
                                    }
                                    onStartCustomRoutine(
                                        when(currentCat) {
                                            "upper" -> "Upper Body Workout"
                                            "lower" -> "Lower Body Workout"
                                            "core" -> "Core Sculpt Workout"
                                            "warmup" -> "Warmup Playlist"
                                            else -> "Workout Focus"
                                        },
                                        playlist
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text(
                                    text = "Start Dynamic Playlist (${catExercises.size} Exercises)",
                                    color = CreamCanvas,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }

                    Text(
                        text = "CUSTOMIZE EXERCISES & TARGETS",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        ),
                        color = MutedText
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Exercises list inside detail configuration view
                items(catExercises, key = { it.key }) { exercise ->
                    val currentGoal = customExerciseGoals[exercise.key] ?: exercise.defaultGoal
                    CategoryExerciseConfigCard(
                        title = exercise.name,
                        description = exercise.description,
                        isStaticHold = exercise.isStaticHold,
                        currentGoal = currentGoal,
                        onGoalChange = { newGoal ->
                            customExerciseGoals = customExerciseGoals + (exercise.key to newGoal)
                        },
                        onStart = {
                            onStartWorkout(exercise.key, currentGoal)
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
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
fun StreakTimeline(
    sessions: List<WorkoutSessionEntity>,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now(ZoneId.systemDefault()) }
    val last7Days = remember(sessions) {
        (0..6).map { daysAgo ->
            val date = today.minusDays(daysAgo.toLong())
            val label = date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault())
            val isCompleted = sessions.any { session ->
                Instant.ofEpochMilli(session.timestamp)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate() == date
            }
            date to (label to isCompleted)
        }.reversed()
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        last7Days.forEach { (date, pair) ->
            val (label, isCompleted) = pair
            val isToday = date == today

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 11.sp
                    ),
                    color = if (isToday) CoralPrimary else MutedText
                )

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (isCompleted) CoralPrimary 
                            else if (isToday) CoralPrimary.copy(alpha = 0.08f)
                            else Color.Transparent
                        )
                        .border(
                            width = 1.dp,
                            color = if (isCompleted) CoralPrimary 
                                    else if (isToday) CoralPrimary.copy(alpha = 0.5f) 
                                    else Hairline,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCompleted) {
                        Text(
                            text = "🔥",
                            fontSize = 14.sp
                        )
                    } else {
                        Text(
                            text = date.dayOfMonth.toString(),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 12.sp
                            ),
                            color = if (isToday) CoralPrimary else MutedText
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryFocusCard(
    title: String,
    description: String,
    icon: String,
    categoryKey: String,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .border(1.dp, Hairline, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(CoralPrimary.copy(alpha = 0.15f))
                    .border(1.dp, CoralPrimary.copy(alpha = 0.3f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(icon, fontSize = 20.sp)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = InkText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                color = BodyText,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "$count exercises",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = CoralPrimary
            )
        }
    }
}

@Composable
fun CategoryExerciseConfigCard(
    title: String,
    description: String,
    isStaticHold: Boolean,
    currentGoal: Int,
    onGoalChange: (Int) -> Unit,
    onStart: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceCard, shape = RoundedCornerShape(12.dp))
            .border(1.dp, Hairline, shape = RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = InkText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                color = BodyText
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Goal:",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MutedText
                )
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable {
                            val step = if (isStaticHold) 5 else 1
                            onGoalChange(maxOf(1, currentGoal - step))
                        }
                        .background(Hairline.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("−", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = InkText)
                }
                Text(
                    text = if (isStaticHold) "${currentGoal}s" else "$currentGoal reps",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkText
                )
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable {
                            val step = if (isStaticHold) 5 else 1
                            onGoalChange(currentGoal + step)
                        }
                        .background(Hairline.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("+", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = InkText)
                }
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable { onStart() }
                .background(CoralPrimary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Start Practice",
                tint = CreamCanvas,
                modifier = Modifier.size(24.dp)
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
            .clip(RoundedCornerShape(12.dp))
            .clickable { onStart(exerciseKey) }
            .background(SurfaceCard, shape = RoundedCornerShape(12.dp))
            .border(1.dp, Hairline, shape = RoundedCornerShape(12.dp))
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
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .background(CreamCanvas, shape = RoundedCornerShape(12.dp))
            .border(1.dp, Hairline, shape = RoundedCornerShape(12.dp))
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
