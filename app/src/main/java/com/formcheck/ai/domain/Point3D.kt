package com.formcheck.ai.domain

data class Point3D(
    val x: Float,
    val y: Float,
    val z: Float = 0f,
    val visibility: Float = 1f
)
