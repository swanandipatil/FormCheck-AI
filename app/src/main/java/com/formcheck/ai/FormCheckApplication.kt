package com.formcheck.ai

import android.app.Application
import com.formcheck.ai.data.WorkoutDatabase
import com.formcheck.ai.data.WorkoutRepository
import com.formcheck.ai.data.WorkoutSessionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class FormCheckApplication : Application() {
    val database by lazy { WorkoutDatabase.getDatabase(this) }
    val repository by lazy { WorkoutRepository(database.workoutSessionDao()) }

    private val applicationScope = CoroutineScope(SupervisorJob())

    override fun onCreate() {
        super.onCreate()
        seedDatabaseIfEmpty()
    }

    private fun seedDatabaseIfEmpty() {
        applicationScope.launch {
            val dao = database.workoutSessionDao()
            val existing = dao.getAllSessions().first()
            if (existing.isEmpty()) {
                val todayMs = System.currentTimeMillis()
                val oneDayMs = 24 * 60 * 60 * 1000L

                val seedData = listOf(
                    // 4 days ago - warmup & squats (25 reps)
                    createSession("jumping_jacks", 15, 82, 45, todayMs - 4 * oneDayMs, 15, listOf(80, 85, 80, 85, 80, 85, 80, 85, 80, 85, 80, 85, 80, 85, 80)),
                    createSession("squat", 25, 85, 120, todayMs - 4 * oneDayMs + 1000, 10, (1..25).map { 80 + (it % 15) }),
                    
                    // 3 days ago - pushups (25 reps) & plank
                    createSession("pushup", 25, 84, 90, todayMs - 3 * oneDayMs, 10, (1..25).map { 82 + (it % 10) }),
                    createSession("plank", 30, 95, 30, todayMs - 3 * oneDayMs + 1000, 30, (1..30).map { 95 }),

                    // 2 days ago - lunges (50 reps to unlock lunge champ) & high knees
                    createSession("high_knees", 20, 75, 45, todayMs - 2 * oneDayMs, 20, (1..20).map { 75 }),
                    createSession("lunge", 50, 91, 180, todayMs - 2 * oneDayMs + 1000, 10, (1..50).map { if (it == 25) 100 else 88 + (it % 8) }), // contains a 100% rep!

                    // Yesterday - squats (25 reps -> 50 total squat) & tricep dips
                    createSession("squat", 25, 93, 110, todayMs - oneDayMs, 10, (1..25).map { 90 + (it % 8) }), // form master session (>=90% score & >=5 reps)
                    createSession("tricep_dips", 15, 85, 50, todayMs - oneDayMs + 1000, 15, (1..15).map { 85 }), // rep machine (>=15 reps)

                    // Today - pushups (25 reps -> 50 total pushups) & core
                    createSession("pushup", 25, 90, 100, todayMs, 10, (1..25).map { 86 + (it % 10) }),
                    createSession("bicycle_crunches", 20, 80, 40, todayMs + 1000, 20, (1..20).map { 80 })
                )

                for (session in seedData) {
                    dao.insertSession(session)
                }
            }
        }
    }

    private fun createSession(
        exercise: String,
        reps: Int,
        avgScore: Int,
        durationSeconds: Int,
        timestamp: Long,
        targetGoal: Int,
        repScores: List<Int>
    ): WorkoutSessionEntity {
        val sdf = SimpleDateFormat("MMM d, yyyy, h:mm a", Locale.US)
        val dateStr = sdf.format(Date(timestamp))
        val repLogs = repScores.mapIndexed { idx, score ->
            com.formcheck.ai.data.RepLog(timestamp + idx, score)
        }
        return WorkoutSessionEntity(
            id = UUID.randomUUID().toString(),
            exercise = exercise,
            reps = reps,
            avgScore = avgScore,
            durationSeconds = durationSeconds,
            dateString = dateStr,
            timestamp = timestamp,
            targetGoal = targetGoal,
            repHistory = repLogs
        )
    }
}
