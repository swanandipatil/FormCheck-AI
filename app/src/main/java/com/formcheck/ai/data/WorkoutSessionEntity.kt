package com.formcheck.ai.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class RepLog(
    val timestamp: Long,
    val score: Int
)

@Entity(tableName = "workout_sessions")
data class WorkoutSessionEntity(
    @PrimaryKey val id: String,
    val exercise: String, // "squat" | "pushup" | "lunge"
    val reps: Int,
    val avgScore: Int,
    val durationSeconds: Int,
    val dateString: String, // e.g. "Jun 6, 2026, 12:45 PM"
    val timestamp: Long,
    val targetGoal: Int,
    val repHistory: List<RepLog>
)

class Converters {
    private val gson = Gson()

    @TypeConverter
    fun fromRepLogList(value: List<RepLog>?): String? {
        return gson.toJson(value)
    }

    @TypeConverter
    fun toRepLogList(value: String?): List<RepLog>? {
        if (value.isNullOrEmpty()) return emptyList()
        val type = object : TypeToken<List<RepLog>>() {}.type
        return gson.fromJson(value, type)
    }
}
