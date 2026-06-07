package com.formcheck.ai

import android.app.Application
import com.formcheck.ai.data.WorkoutDatabase
import com.formcheck.ai.data.WorkoutRepository

class FormCheckApplication : Application() {
    val database by lazy { WorkoutDatabase.getDatabase(this) }
    val repository by lazy { WorkoutRepository(database.workoutSessionDao()) }
}
