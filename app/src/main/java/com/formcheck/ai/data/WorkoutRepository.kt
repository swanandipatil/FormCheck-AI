package com.formcheck.ai.data

import kotlinx.coroutines.flow.Flow

class WorkoutRepository(private val dao: WorkoutSessionDao) {
    val allSessions: Flow<List<WorkoutSessionEntity>> = dao.getAllSessions()

    suspend fun insertSession(session: WorkoutSessionEntity) {
        dao.insertSession(session)
    }

    suspend fun deleteSessionById(id: String) {
        dao.deleteSessionById(id)
    }

    suspend fun clearAllHistory() {
        dao.clearAllHistory()
    }
}
