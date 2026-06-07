package com.formcheck.ai.pose

import android.annotation.SuppressLint
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.formcheck.ai.domain.Point3D
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.accurate.AccuratePoseDetectorOptions

class PoseDetectorProcessor(
    private val onPoseDetected: (List<Point3D>, Int, Int) -> Unit,
    private val onError: (Exception) -> Unit
) : ImageAnalysis.Analyzer {

    private val options = AccuratePoseDetectorOptions.Builder()
        .setDetectorMode(AccuratePoseDetectorOptions.STREAM_MODE)
        .build()

    private val detector = PoseDetection.getClient(options)

    @SuppressLint("UnsafeOptInUsageError")
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage != null) {
            val rotationDegrees = imageProxy.imageInfo.rotationDegrees
            // Swap width/height if rotated 90 or 270 degrees
            val isSwapped = rotationDegrees == 90 || rotationDegrees == 270
            val srcWidth = if (isSwapped) imageProxy.height else imageProxy.width
            val srcHeight = if (isSwapped) imageProxy.width else imageProxy.height

            val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
            detector.process(image)
                .addOnSuccessListener { pose ->
                    val landmarks = pose.allPoseLandmarks.map { mlKitLandmark ->
                        Point3D(
                            x = mlKitLandmark.position3D.x,
                            y = mlKitLandmark.position3D.y,
                            z = mlKitLandmark.position3D.z,
                            visibility = mlKitLandmark.inFrameLikelihood
                        )
                    }
                    onPoseDetected(landmarks, srcWidth, srcHeight)
                    imageProxy.close()
                }
                .addOnFailureListener { e ->
                    onError(e)
                    imageProxy.close()
                }
        } else {
            imageProxy.close()
        }
    }

    fun close() {
        detector.close()
    }
}
