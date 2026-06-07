package com.formcheck.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.formcheck.ai.data.WorkoutRepository
import com.formcheck.ai.data.WorkoutSessionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class WorkoutViewModel(private val repository: WorkoutRepository) : ViewModel() {
    val allSessions: Flow<List<WorkoutSessionEntity>> = repository.allSessions

    fun insertSession(session: WorkoutSessionEntity) {
        viewModelScope.launch {
            repository.insertSession(session)
        }
    }

    fun deleteSessionById(id: String) {
        viewModelScope.launch {
            repository.deleteSessionById(id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllHistory()
        }
    }
}

class WorkoutViewModelFactory(private val repository: WorkoutRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(WorkoutViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return WorkoutViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
