package com.formcheck.ai.domain

import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object AngleUtils {
    
    /**
     * Returns the angle at point B formed by the A-B-C vectors, in degrees.
     * Range: 0-180
     */
    fun getAngle(A: Point3D?, B: Point3D?, C: Point3D?): Double {
        if (A == null || B == null || C == null) return 0.0

        val ABx = A.x - B.x
        val ABy = A.y - B.y
        val CBx = C.x - B.x
        val CBy = C.y - B.y

        val dot = ABx * CBx + ABy * CBy
        val magAB = sqrt(ABx * ABx + ABy * ABy)
        val magCB = sqrt(CBx * CBx + CBy * CBy)

        if (magAB == 0.0f || magCB == 0.0f) return 0.0

        val cosTheta = max(-1.0, min(1.0, (dot / (magAB * magCB)).toDouble()))
        return acos(cosTheta) * (180.0 / Math.PI)
    }

    /**
     * Midpoint between two keypoints (used to get spine midline)
     */
    fun getMidpoint(A: Point3D?, B: Point3D?): Point3D {
        if (A == null || B == null) return Point3D(0f, 0f)
        return Point3D((A.x + B.x) / 2f, (A.y + B.y) / 2f, (A.z + B.z) / 2f, min(A.visibility, B.visibility))
    }

    /**
     * Euclidean distance in normalized space
     */
    fun getDistance(A: Point3D?, B: Point3D?): Double {
        if (A == null || B == null) return 0.0
        val dx = A.x - B.x
        val dy = A.y - B.y
        return sqrt((dx * dx + dy * dy).toDouble())
    }

    /**
     * Smooths current landmarks coordinates based on previous landmarks using Exponential Moving Average.
     */
    fun smoothLandmarks(
        current: List<Point3D>,
        previous: List<Point3D>?,
        alpha: Float = 0.55f
    ): List<Point3D> {
        if (previous == null || previous.size != current.size) return current
        return current.mapIndexed { idx, currPoint ->
            val prevPoint = previous[idx]
            Point3D(
                x = alpha * currPoint.x + (1f - alpha) * prevPoint.x,
                y = alpha * currPoint.y + (1f - alpha) * prevPoint.y,
                z = alpha * currPoint.z + (1f - alpha) * prevPoint.z,
                visibility = currPoint.visibility
            )
        }
    }
}
