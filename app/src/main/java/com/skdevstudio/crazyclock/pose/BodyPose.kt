package com.skdevstudio.crazyclock.pose

import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseLandmark
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.sqrt

data class Joint(val x: Float, val y: Float, val confidence: Float)

/**
 * A detected body in image coordinates (y grows downward).
 * [imageWidth]/[imageHeight] are already rotated to match what the user sees.
 */
class BodyPose(
    val joints: Map<Int, Joint>,
    val imageWidth: Int,
    val imageHeight: Int,
) {
    operator fun get(type: Int): Joint? = joints[type]?.takeIf { it.confidence >= MIN_CONFIDENCE }

    fun hasAll(vararg types: Int) = types.all { get(it) != null }

    companion object {
        const val MIN_CONFIDENCE = 0.5f

        fun from(pose: Pose, width: Int, height: Int): BodyPose? {
            val landmarks = pose.allPoseLandmarks
            if (landmarks.isEmpty()) return null
            return BodyPose(
                joints = landmarks.associate {
                    it.landmarkType to Joint(it.position.x, it.position.y, it.inFrameLikelihood)
                },
                imageWidth = width,
                imageHeight = height,
            )
        }

        /** Bone connections drawn as the skeleton overlay. */
        val BONES: List<Pair<Int, Int>> = listOf(
            PoseLandmark.LEFT_SHOULDER to PoseLandmark.RIGHT_SHOULDER,
            PoseLandmark.LEFT_HIP to PoseLandmark.RIGHT_HIP,
            PoseLandmark.LEFT_SHOULDER to PoseLandmark.LEFT_HIP,
            PoseLandmark.RIGHT_SHOULDER to PoseLandmark.RIGHT_HIP,
            PoseLandmark.LEFT_SHOULDER to PoseLandmark.LEFT_ELBOW,
            PoseLandmark.LEFT_ELBOW to PoseLandmark.LEFT_WRIST,
            PoseLandmark.RIGHT_SHOULDER to PoseLandmark.RIGHT_ELBOW,
            PoseLandmark.RIGHT_ELBOW to PoseLandmark.RIGHT_WRIST,
            PoseLandmark.LEFT_HIP to PoseLandmark.LEFT_KNEE,
            PoseLandmark.LEFT_KNEE to PoseLandmark.LEFT_ANKLE,
            PoseLandmark.RIGHT_HIP to PoseLandmark.RIGHT_KNEE,
            PoseLandmark.RIGHT_KNEE to PoseLandmark.RIGHT_ANKLE,
            // Hands and feet
            PoseLandmark.LEFT_WRIST to PoseLandmark.LEFT_INDEX,
            PoseLandmark.LEFT_WRIST to PoseLandmark.LEFT_PINKY,
            PoseLandmark.LEFT_WRIST to PoseLandmark.LEFT_THUMB,
            PoseLandmark.RIGHT_WRIST to PoseLandmark.RIGHT_INDEX,
            PoseLandmark.RIGHT_WRIST to PoseLandmark.RIGHT_PINKY,
            PoseLandmark.RIGHT_WRIST to PoseLandmark.RIGHT_THUMB,
            PoseLandmark.LEFT_ANKLE to PoseLandmark.LEFT_HEEL,
            PoseLandmark.LEFT_HEEL to PoseLandmark.LEFT_FOOT_INDEX,
            PoseLandmark.LEFT_ANKLE to PoseLandmark.LEFT_FOOT_INDEX,
            PoseLandmark.RIGHT_ANKLE to PoseLandmark.RIGHT_HEEL,
            PoseLandmark.RIGHT_HEEL to PoseLandmark.RIGHT_FOOT_INDEX,
            PoseLandmark.RIGHT_ANKLE to PoseLandmark.RIGHT_FOOT_INDEX,
        )

        /** Thin lines tracing the face: eyes to ears, and the mouth. */
        val FACE_BONES: List<Pair<Int, Int>> = listOf(
            PoseLandmark.LEFT_EAR to PoseLandmark.LEFT_EYE_OUTER,
            PoseLandmark.LEFT_EYE_OUTER to PoseLandmark.LEFT_EYE,
            PoseLandmark.LEFT_EYE to PoseLandmark.LEFT_EYE_INNER,
            PoseLandmark.LEFT_EYE_INNER to PoseLandmark.NOSE,
            PoseLandmark.NOSE to PoseLandmark.RIGHT_EYE_INNER,
            PoseLandmark.RIGHT_EYE_INNER to PoseLandmark.RIGHT_EYE,
            PoseLandmark.RIGHT_EYE to PoseLandmark.RIGHT_EYE_OUTER,
            PoseLandmark.RIGHT_EYE_OUTER to PoseLandmark.RIGHT_EAR,
            PoseLandmark.LEFT_MOUTH to PoseLandmark.RIGHT_MOUTH,
        )

        /** Big joints drawn as dots (the small hand, foot and face points are drawn smaller). */
        val BODY_JOINTS: Set<Int> = setOf(
            PoseLandmark.LEFT_SHOULDER, PoseLandmark.RIGHT_SHOULDER,
            PoseLandmark.LEFT_ELBOW, PoseLandmark.RIGHT_ELBOW,
            PoseLandmark.LEFT_WRIST, PoseLandmark.RIGHT_WRIST,
            PoseLandmark.LEFT_HIP, PoseLandmark.RIGHT_HIP,
            PoseLandmark.LEFT_KNEE, PoseLandmark.RIGHT_KNEE,
            PoseLandmark.LEFT_ANKLE, PoseLandmark.RIGHT_ANKLE,
            PoseLandmark.NOSE,
        )

        val SMALL_JOINTS: Set<Int> = (BONES + FACE_BONES).flatMap { listOf(it.first, it.second) }.toSet() - BODY_JOINTS
    }
}

/** Angle ABC in degrees, measured at the middle joint [b]. */
fun angle(a: Joint, b: Joint, c: Joint): Float {
    val abx = a.x - b.x
    val aby = a.y - b.y
    val cbx = c.x - b.x
    val cby = c.y - b.y
    val dot = abx * cbx + aby * cby
    val mag = sqrt(abx * abx + aby * aby) * sqrt(cbx * cbx + cby * cby)
    if (mag == 0f) return 180f
    return Math.toDegrees(acos((dot / mag).coerceIn(-1f, 1f)).toDouble()).toFloat()
}

fun distance(a: Joint, b: Joint): Float = hypot(a.x - b.x, a.y - b.y)

/** True when the segment a→b is closer to horizontal than vertical. */
fun isMostlyHorizontal(a: Joint, b: Joint): Boolean = abs(a.x - b.x) > abs(a.y - b.y)
