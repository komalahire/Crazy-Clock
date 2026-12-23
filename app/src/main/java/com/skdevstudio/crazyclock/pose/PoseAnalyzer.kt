package com.skdevstudio.crazyclock.pose

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions

/**
 * CameraX analyzer that runs ML Kit pose detection on every frame, fully on-device.
 * [onPose] is called on the main thread with the detected body, or null when nobody is in view.
 */
class PoseAnalyzer(private val onPose: (BodyPose?) -> Unit) : ImageAnalysis.Analyzer {

    private val detector = PoseDetection.getClient(
        PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
            .build()
    )

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(image: ImageProxy) {
        val media = image.image ?: return image.close()
        val rotation = image.imageInfo.rotationDegrees
        val rotated = rotation == 90 || rotation == 270
        val width = if (rotated) image.height else image.width
        val height = if (rotated) image.width else image.height

        detector.process(InputImage.fromMediaImage(media, rotation))
            .addOnSuccessListener { pose ->
                onPose(BodyPose.from(pose, width, height))
            }
            .addOnFailureListener { onPose(null) }
            .addOnCompleteListener { image.close() }
    }

    fun close() = detector.close()
}
