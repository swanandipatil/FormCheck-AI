package com.formcheck.ai.domain.analyzers

data class Checkpoint(
    val score: Double,
    val label: String,
    val value: String
)

data class FormState(
    val isValid: Boolean,
    val phase: String = "standing",
    val angles: Map<String, Double> = emptyMap(),
    val checkpoints: Map<String, Checkpoint> = emptyMap(),
    val overallScore: Int = 0,
    val jointColors: Map<String, String> = emptyMap(), // Maps joint name/group to hex color e.g. "leftKnee" -> "#5db872"
    val feedbackMessage: String = ""
)
