package com.formcheck.ai.domain.gamification

import com.formcheck.ai.data.RepLog
import com.formcheck.ai.data.WorkoutSessionEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class Badge(
    val id: String,
    val title: String,
    val description: String,
    val icon: String, // Emoji representation
    val isUnlocked: Boolean
)

data class GamificationStats(
    val totalXp: Int,
    val currentLevel: Int,
    val xpInCurrentLevel: Int,
    val xpForNextLevel: Int,
    val levelProgress: Float, // 0f to 1f
    val currentStreak: Int,
    val badges: List<Badge>
)

object GamificationRules {
    fun calculateStats(sessions: List<WorkoutSessionEntity>): GamificationStats {
        // 1. Calculate XP
        var totalXp = 0
        for (session in sessions) {
            val sessionXp = if (session.repHistory.isNotEmpty()) {
                session.repHistory.sumOf { it.score }
            } else {
                session.reps * session.avgScore
            }
            totalXp += sessionXp
        }

        // 2. Calculate Level (1000 XP per level)
        val currentLevel = (totalXp / 1000) + 1
        val xpInCurrentLevel = totalXp % 1000
        val xpForNextLevel = 1000
        val levelProgress = xpInCurrentLevel.toFloat() / xpForNextLevel.toFloat()

        // 3. Calculate Daily Streak
        val streak = calculateStreak(sessions)

        // 4. Calculate Badges
        val badges = calculateBadges(sessions, streak)

        return GamificationStats(
            totalXp = totalXp,
            currentLevel = currentLevel,
            xpInCurrentLevel = xpInCurrentLevel,
            xpForNextLevel = xpForNextLevel,
            levelProgress = levelProgress,
            currentStreak = streak,
            badges = badges
        )
    }

    private fun calculateStreak(sessions: List<WorkoutSessionEntity>): Int {
        if (sessions.isEmpty()) return 0
        
        val dates = sessions.map {
            Instant.ofEpochMilli(it.timestamp)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
        }.toSet()

        val today = LocalDate.now(ZoneId.systemDefault())
        val yesterday = today.minusDays(1)

        var currentStreak = 0
        var checkDate = when {
            dates.contains(today) -> today
            dates.contains(yesterday) -> yesterday
            else -> null
        }

        if (checkDate != null) {
            var dateToChecking: LocalDate = checkDate
            while (dates.contains(dateToChecking)) {
                currentStreak++
                dateToChecking = dateToChecking.minusDays(1)
            }
        }
        return currentStreak
    }

    private fun calculateBadges(sessions: List<WorkoutSessionEntity>, currentStreak: Int): List<Badge> {
        val totalSessions = sessions.size
        val totalSquats = sessions.filter { it.exercise == "squat" }.sumOf { it.reps }
        val totalPushups = sessions.filter { it.exercise == "pushup" }.sumOf { it.reps }
        val totalLunges = sessions.filter { it.exercise == "lunge" }.sumOf { it.reps }
        val maxRepsInSingleSession = sessions.maxOfOrNull { it.reps } ?: 0
        val hasPerfectRep = sessions.any { s -> s.repHistory.any { it.score == 100 } }

        return listOf(
            Badge(
                id = "first_steps",
                title = "First Steps",
                description = "Complete your first workout session.",
                icon = "👣",
                isUnlocked = totalSessions >= 1
            ),
            Badge(
                id = "form_master",
                title = "Form Master",
                description = "Complete a session with avg score >= 90% (min 5 reps).",
                icon = "🏆",
                isUnlocked = sessions.any { it.reps >= 5 && it.avgScore >= 90 }
            ),
            Badge(
                id = "perfect_rep",
                title = "Perfect Rep",
                description = "Achieve a single 100% score rep.",
                icon = "🎯",
                isUnlocked = hasPerfectRep
            ),
            Badge(
                id = "rep_machine",
                title = "Rep Machine",
                description = "Do 15 or more reps in a single session.",
                icon = "⚡",
                isUnlocked = maxRepsInSingleSession >= 15
            ),
            Badge(
                id = "squat_champ",
                title = "Squat Champ",
                description = "Do a total of 50 squats.",
                icon = "🦵",
                isUnlocked = totalSquats >= 50
            ),
            Badge(
                id = "pushup_champ",
                title = "Push-up Champ",
                description = "Do a total of 50 push-ups.",
                icon = "💪",
                isUnlocked = totalPushups >= 50
            ),
            Badge(
                id = "lunge_champ",
                title = "Lunge Champ",
                description = "Do a total of 50 lunges.",
                icon = "🏃",
                isUnlocked = totalLunges >= 50
            ),
            Badge(
                id = "streak_starter",
                title = "Streak Starter",
                description = "Achieve a 3-day workout streak.",
                icon = "🔥",
                isUnlocked = currentStreak >= 3
            )
        )
    }
}
