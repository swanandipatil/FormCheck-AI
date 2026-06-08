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
     * Smooths landmark coordinates using a velocity-adaptive Exponential Moving Average.
     *
     * When a landmark moves a large distance between frames (fast motion), the alpha
     * is raised toward [maxAlpha] so tracking stays responsive. When movement is small
     * (jitter / noise), the alpha stays near [baseAlpha] to aggressively damp noise.
     *
     * @param baseAlpha  Minimum smoothing factor (applied when the joint is nearly still).
     *                   Lower = smoother / more lag at rest.
     * @param velocityScale  How much each unit of normalised-space delta increases alpha.
     * @param maxAlpha   Upper bound on adaptive alpha (prevents over-following).
     */
    fun smoothLandmarks(
        current: List<Point3D>,
        previous: List<Point3D>?,
        baseAlpha: Float = 0.40f,
        velocityScale: Float = 4.0f,
        maxAlpha: Float = 0.85f
    ): List<Point3D> {
        if (previous == null || previous.size != current.size) return current
        return current.mapIndexed { idx, currPoint ->
            val prevPoint = previous[idx]
            val dx = currPoint.x - prevPoint.x
            val dy = currPoint.y - prevPoint.y
            val delta = sqrt((dx * dx + dy * dy).toDouble()).toFloat()
            // Scale alpha with velocity, clamped to [baseAlpha, maxAlpha]
            val adaptiveAlpha = (baseAlpha + velocityScale * delta).coerceIn(baseAlpha, maxAlpha)
            Point3D(
                x = adaptiveAlpha * currPoint.x + (1f - adaptiveAlpha) * prevPoint.x,
                y = adaptiveAlpha * currPoint.y + (1f - adaptiveAlpha) * prevPoint.y,
                z = adaptiveAlpha * currPoint.z + (1f - adaptiveAlpha) * prevPoint.z,
                visibility = currPoint.visibility
            )
        }
    }
}
