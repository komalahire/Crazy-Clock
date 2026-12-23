package com.skdevstudio.crazyclock.pose

import com.google.mlkit.vision.pose.PoseLandmark.LEFT_ANKLE
import com.google.mlkit.vision.pose.PoseLandmark.LEFT_ELBOW
import com.google.mlkit.vision.pose.PoseLandmark.LEFT_HIP
import com.google.mlkit.vision.pose.PoseLandmark.LEFT_KNEE
import com.google.mlkit.vision.pose.PoseLandmark.LEFT_SHOULDER
import com.google.mlkit.vision.pose.PoseLandmark.LEFT_WRIST
import com.google.mlkit.vision.pose.PoseLandmark.RIGHT_ANKLE
import com.google.mlkit.vision.pose.PoseLandmark.RIGHT_ELBOW
import com.google.mlkit.vision.pose.PoseLandmark.RIGHT_HIP
import com.google.mlkit.vision.pose.PoseLandmark.RIGHT_KNEE
import com.google.mlkit.vision.pose.PoseLandmark.RIGHT_SHOULDER
import com.google.mlkit.vision.pose.PoseLandmark.RIGHT_WRIST
import com.skdevstudio.crazyclock.data.Exercise
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class Tone { NEUTRAL, GOOD, WARN }

data class CounterState(
    val reps: Int = 0,
    /** 0 = resting position, 1 = full rep position (e.g. bottom of a squat). */
    val depth: Float = 0f,
    /** True only while a real, complete body has been confirmed in view. */
    val bodyVisible: Boolean = false,
    val inActivePhase: Boolean = false,
    val feedback: String = "Step into the frame",
    val tone: Tone = Tone.NEUTRAL,
)

/**
 * Turns a stream of poses into counted reps.
 *
 * Counting only happens while a real person is confirmed in view: every joint the exercise
 * needs must be clearly visible, the joints must form a believable human body (right order,
 * sensible proportions, big enough in the frame), and this must hold for several frames in a
 * row. ML Kit can invent a full skeleton from a hand or a blurry shape; those poses fail
 * these checks and never count.
 *
 * Once a body is locked on, a looser check ([keepBody]) keeps tracking it while it moves:
 * mid-squat the legs look very different from a standing body, and that must not count as
 * "body lost". Short dropouts (a blurry frame or two) are forgiven; losing the body for
 * longer than [GRACE_FRAMES] cancels the rep in progress.
 *
 * Each exercise reports a "depth" between 0 (rest) and 1 (full movement), built from two
 * different body movements that must both happen (see each counter). A rep is counted only
 * when the user goes all the way to [ACTIVE_AT] and then comes back below [REST_AT], and a
 * rep takes at least [MIN_REP_MS].
 */
abstract class RepCounter {

    /**
     * [formIssue] stops counting (wrong position). [tip] only explains what is still missing,
     * for example "Jump — feet wide too!" when just the arms move.
     */
    protected class Measurement(val depth: Float, val formIssue: String? = null, val tip: String? = null)

    protected abstract val notVisibleHint: String
    protected abstract val goDeeperHint: String
    protected abstract val comeBackHint: String

    /**
     * True when the pose is a believable, complete person for this exercise: every needed
     * joint clearly visible, sensible proportions, and big enough in the frame.
     */
    protected abstract fun confirmBody(pose: BodyPose): Boolean

    /** Looser check that keeps an already locked-on body tracked while it moves. */
    protected open fun keepBody(pose: BodyPose): Boolean = confirmBody(pose)

    /** Called on every frame while the body is still being confirmed (standing still). */
    protected open fun calibrate(pose: BodyPose) {}

    /** Called only for tracked bodies. */
    protected abstract fun measure(pose: BodyPose): Measurement

    private var reps = 0
    private var active = false
    private var smoothed = 0f
    private var lastRepAt = 0L
    private var steadyFrames = 0
    private var lostFrames = 0
    private var locked = false

    /** Whether [pose] currently passes this exercise's real-body checks (no counting). */
    fun isRealBody(pose: BodyPose?): Boolean = pose != null && confirmBody(pose)

    /** What the user should do to get their body properly in view, or null when it already is. */
    fun framingHint(pose: BodyPose?): String? = if (isRealBody(pose)) null else whyNotVisible(pose)

    /**
     * Body parts this exercise needs, top to bottom, each with what to say when it's missing.
     * Only what the exercise really uses: nobody has to step far back to show their feet.
     */
    protected abstract val requiredParts: List<Pair<IntArray, String>>

    /** Explains the most likely reason a body isn't confirmed, in a few plain words. */
    protected open fun whyNotVisible(pose: BodyPose?): String {
        if (pose == null) return "Step into the frame"
        requiredParts.forEach { (joints, hint) -> if (!pose.hasAll(*joints)) return hint }
        return startProblem(pose) ?: notVisibleHint
    }

    /**
     * When every needed body part is in view but the start position isn't right yet, a short
     * instruction saying what to change ("Turn to face the phone", "Come a little closer").
     */
    protected open fun startProblem(pose: BodyPose): String? = null

    fun update(pose: BodyPose?, nowMs: Long): CounterState {
        val tracked = pose != null && if (locked) keepBody(pose) else confirmBody(pose)
        if (!tracked) {
            lostFrames++
            if (locked && lostFrames <= GRACE_FRAMES) {
                // A blurry frame or two: keep the rep in progress.
                return CounterState(reps, smoothed, bodyVisible = true, inActivePhase = active, comeBackOrGo(), Tone.NEUTRAL)
            }
            // No real body: stop and throw away any half-finished rep.
            locked = false
            steadyFrames = 0
            active = false
            smoothed = 0f
            return CounterState(reps = reps, feedback = whyNotVisible(pose), tone = Tone.WARN)
        }
        lostFrames = 0
        if (!locked) {
            calibrate(pose!!)
            if (++steadyFrames < STEADY_FRAMES_NEEDED) {
                return CounterState(reps = reps, bodyVisible = true, feedback = "Body found — hold still…", tone = Tone.NEUTRAL)
            }
            locked = true
        }

        val m = measure(pose!!)
        smoothed = smoothed * (1 - SMOOTHING) + m.depth.coerceIn(0f, 1f) * SMOOTHING
        var repJustCounted = false

        if (m.formIssue != null) {
            active = false
        } else if (!active && smoothed >= ACTIVE_AT) {
            active = true
        } else if (active && smoothed <= REST_AT) {
            active = false
            if (nowMs - lastRepAt >= MIN_REP_MS) {
                reps++
                lastRepAt = nowMs
                repJustCounted = true
            }
        }

        val (feedback, tone) = when {
            m.formIssue != null -> m.formIssue to Tone.WARN
            repJustCounted || nowMs - lastRepAt < 900 -> praise() to Tone.GOOD
            active -> comeBackHint to Tone.GOOD
            m.tip != null -> m.tip to Tone.WARN
            smoothed > 0.25f -> goDeeperHint to Tone.NEUTRAL
            reps == 0 -> "Ready — let's go!" to Tone.NEUTRAL
            else -> "Keep going!" to Tone.NEUTRAL
        }

        return CounterState(reps, smoothed, bodyVisible = true, inActivePhase = active, feedback, tone)
    }

    private fun praise() = PRAISE[reps % PRAISE.size]

    private fun comeBackOrGo() = if (active) comeBackHint else goDeeperHint

    companion object {
        const val ACTIVE_AT = 0.85f
        const val REST_AT = 0.2f
        private const val SMOOTHING = 0.5f
        private const val MIN_REP_MS = 600L

        /** About half a second of a steady, real body before counting starts. */
        private const val STEADY_FRAMES_NEEDED = 10

        /** Frames the body may drop out (blur, fast movement) before the rep is cancelled. */
        private const val GRACE_FRAMES = 6
        private val PRAISE = listOf("Nice one!", "Great rep!", "Strong!", "Perfect!", "Keep it up!")

        fun forExercise(exercise: Exercise): RepCounter = when (exercise) {
            Exercise.SQUATS -> SquatCounter()
            Exercise.PUSH_UPS -> PushUpCounter()
            Exercise.JUMPING_JACKS -> JumpingJackCounter()
        }
    }
}

/**
 * Joints used to lock on must be reasonably visible. 0.8 rejected real people in normal
 * rooms (wrists and ankles often score 0.5–0.8); the body-shape checks below are what stop
 * fake skeletons from a hand.
 */
private const val STRICT_CONFIDENCE = 0.6f

private fun BodyPose.clear(type: Int): Joint? = joints[type]?.takeIf { it.confidence >= STRICT_CONFIDENCE }

private fun BodyPose.allClear(vararg types: Int) = types.all { clear(it) != null }

/** Picks whichever body side the camera sees clearly (and best). */
private fun BodyPose.bestSide(left: IntArray, right: IntArray, strict: Boolean = true): List<Joint>? {
    fun pick(type: Int) = if (strict) clear(type) else this[type]
    val l = left.map { pick(it) }
    val r = right.map { pick(it) }
    val lOk = l.all { it != null }
    val rOk = r.all { it != null }
    return when {
        lOk && rOk -> if (l.sumOf { it!!.confidence.toDouble() } >= r.sumOf { it!!.confidence.toDouble() }) l else r
        lOk -> l
        rOk -> r
        else -> null
    }?.map { it!! }
}

/** Middle point of a left/right pair, or the one that's visible. */
private fun BodyPose.mid(left: Int, right: Int): Joint? {
    val l = this[left]
    val r = this[right]
    return when {
        l != null && r != null -> Joint((l.x + r.x) / 2, (l.y + r.y) / 2, min(l.confidence, r.confidence))
        else -> l ?: r
    }
}

/** Horizontal distance between the shoulders: stays steady while facing the camera. */
private fun BodyPose.shoulderWidth(): Float? {
    val l = this[LEFT_SHOULDER] ?: return null
    val r = this[RIGHT_SHOULDER] ?: return null
    return abs(l.x - r.x)
}

private fun ratio(a: Float, b: Float) = if (b <= 0f) Float.MAX_VALUE else a / b

private fun progress(value: Float, restValue: Float, activeValue: Float) =
    ((value - restValue) / (activeValue - restValue)).coerceIn(0f, 1f)

/** Slowly follows [value] once set; the first value is taken as is. */
private fun blend(old: Float, value: Float) = if (old <= 0f) value else old * 0.7f + value * 0.3f

/**
 * A body measurement remembered from the start position (standing, or arms straight in plank).
 * It is set while the user holds still at the start, then follows slowly in both directions,
 * and only while the user is back at rest. It never moves more than 30% from where it was set,
 * so one bad camera frame can't push it so far that counting stops.
 */
private class StartReference {
    var value = 0f
        private set
    private var anchor = 0f

    val isSet get() = value > 0f

    /** Called on each frame while the user holds the start position. */
    fun calibrate(measured: Float) {
        value = blend(value, measured)
        anchor = value
    }

    /** Called only while the user is back at rest between reps. */
    fun follow(measured: Float) {
        if (!isSet) return
        value = (value * 0.95f + measured * 0.05f).coerceIn(anchor * 0.7f, anchor * 1.3f)
    }
}

/** Plain instructions for getting into a standing start position, checked in this order. */
private fun standingStartProblem(pose: BodyPose, minTorsoShare: Float): String? {
    val shoulder = pose.mid(LEFT_SHOULDER, RIGHT_SHOULDER) ?: return null
    val hip = pose.mid(LEFT_HIP, RIGHT_HIP) ?: return null
    val knee = pose.mid(LEFT_KNEE, RIGHT_KNEE) ?: return null
    val torso = hip.y - shoulder.y
    return when {
        !(shoulder.y < hip.y && hip.y < knee.y) -> "Stand up straight"
        torso < pose.imageHeight * minTorsoShare -> "Come a little closer to the phone"
        ratio(pose.shoulderWidth() ?: 0f, torso) < SIDEWAYS_SHOULDERS -> "Turn to face the phone"
        else -> "Hold still so the camera can see you clearly"
    }
}

/** Shoulders narrower than this share of the torso: the person is turned sideways. */
private const val SIDEWAYS_SHOULDERS = 0.15f

/**
 * Squats, with the phone in front of the user, head to knees in view.
 *
 * Two signs must both happen:
 *  1. The hips really go down in the picture, by 40% of the torso length or more.
 *  2. Both knees bend: each leg is checked on its own, and the less-bent leg must bend too.
 * Lifting or crossing one leg moves one knee but not the hips; bending only the back moves
 * the shoulders but not the hips or knees. Neither counts.
 */
class SquatCounter : RepCounter() {
    override val notVisibleHint = "Face the camera and stand up straight"
    override val goDeeperHint = "Lower… hips down"
    override val comeBackHint = "Good depth! Stand up"
    override val requiredParts = listOf(
        intArrayOf(LEFT_SHOULDER, RIGHT_SHOULDER) to "Step into the frame",
        intArrayOf(LEFT_HIP, RIGHT_HIP) to "Step back a little — show your hips",
        intArrayOf(LEFT_KNEE, RIGHT_KNEE) to "Step back a little — show your knees",
    )

    /** Standing torso length in pixels: the ruler for the hip drop, and a same-body check. */
    private val torsoPx = StartReference()

    /** Standing height of the hips in the picture. */
    private val hipY = StartReference()

    /** Standing hip-to-knee gap of each leg, in pixels. */
    private val leftThigh = StartReference()
    private val rightThigh = StartReference()

    override fun confirmBody(pose: BodyPose): Boolean {
        if (!pose.allClear(LEFT_SHOULDER, RIGHT_SHOULDER, LEFT_HIP, RIGHT_HIP, LEFT_KNEE, RIGHT_KNEE)) return false
        val shoulder = pose.mid(LEFT_SHOULDER, RIGHT_SHOULDER)!!
        val hip = pose.mid(LEFT_HIP, RIGHT_HIP)!!
        val knee = pose.mid(LEFT_KNEE, RIGHT_KNEE)!!

        // Standing upright: shoulders above hips above knees, on both legs.
        if (!(shoulder.y < hip.y && hip.y < knee.y)) return false
        if (pose[LEFT_KNEE]!!.y <= pose[LEFT_HIP]!!.y || pose[RIGHT_KNEE]!!.y <= pose[RIGHT_HIP]!!.y) return false
        val torso = hip.y - shoulder.y

        // Big enough: the torso alone spans at least 15% of the picture height.
        if (torso < pose.imageHeight * 0.15f) return false
        // Real proportions: thighs comparable to the torso, shoulders a believable width.
        if (ratio(knee.y - hip.y, torso) !in 0.4f..1.6f) return false
        if (ratio(pose.shoulderWidth()!!, torso) !in SIDEWAYS_SHOULDERS..1.5f) return false
        return true
    }

    override fun startProblem(pose: BodyPose) = standingStartProblem(pose, minTorsoShare = 0.15f)

    /** Mid-squat the thighs look tiny on camera; keep tracking while the same body stays in view. */
    override fun keepBody(pose: BodyPose): Boolean {
        val shoulder = pose.mid(LEFT_SHOULDER, RIGHT_SHOULDER) ?: return false
        val hip = pose.mid(LEFT_HIP, RIGHT_HIP) ?: return false
        val knee = pose.mid(LEFT_KNEE, RIGHT_KNEE) ?: return false
        if (!(shoulder.y < hip.y && shoulder.y < knee.y)) return false
        return !torsoPx.isSet || ratio(distance(shoulder, hip), torsoPx.value) in 0.45f..2.2f
    }

    override fun calibrate(pose: BodyPose) {
        val shoulder = pose.mid(LEFT_SHOULDER, RIGHT_SHOULDER) ?: return
        val hip = pose.mid(LEFT_HIP, RIGHT_HIP) ?: return
        torsoPx.calibrate(distance(shoulder, hip))
        hipY.calibrate(hip.y)
        thighGap(pose, LEFT_HIP, LEFT_KNEE)?.takeIf { it > 1f }?.let { leftThigh.calibrate(it) }
        thighGap(pose, RIGHT_HIP, RIGHT_KNEE)?.takeIf { it > 1f }?.let { rightThigh.calibrate(it) }
    }

    /** How far one knee is below its hip in the picture (negative when the knee is lifted higher). */
    private fun thighGap(pose: BodyPose, hipType: Int, kneeType: Int): Float? {
        val hip = pose[hipType] ?: return null
        val knee = pose[kneeType] ?: return null
        return knee.y - hip.y
    }

    override fun measure(pose: BodyPose): Measurement {
        val hip = pose.mid(LEFT_HIP, RIGHT_HIP) ?: return Measurement(0f)
        if (!torsoPx.isSet || !hipY.isSet || !leftThigh.isSet || !rightThigh.isSet) return Measurement(0f)

        // Sign 1: the hips go down in the picture, by 40% of the torso or more.
        val hipsDown = progress((hip.y - hipY.value) / torsoPx.value, restValue = 0.08f, activeValue = 0.40f)

        // Sign 2: both knees bend. Each leg's hip-to-knee gap shrinks to half its standing size;
        // the less-bent leg decides, so bending or lifting one leg alone never counts.
        val left = thighGap(pose, LEFT_HIP, LEFT_KNEE) ?: return Measurement(0f)
        val right = thighGap(pose, RIGHT_HIP, RIGHT_KNEE) ?: return Measurement(0f)
        val leftBend = progress(left / leftThigh.value, restValue = 0.85f, activeValue = 0.50f)
        val rightBend = progress(right / rightThigh.value, restValue = 0.85f, activeValue = 0.50f)
        val kneesBent = minOf(leftBend, rightBend)

        if (maxOf(hipsDown, leftBend, rightBend) < 0.1f) {
            // Standing at rest: let the start references follow slowly.
            hipY.follow(hip.y)
            leftThigh.follow(left)
            rightThigh.follow(right)
        }
        val tip = when {
            maxOf(leftBend, rightBend) > 0.6f && kneesBent < 0.3f -> "Use both legs — squat down"
            kneesBent > 0.6f && hipsDown < 0.3f -> "Hips down, like sitting on a chair"
            else -> null
        }
        return Measurement(minOf(hipsDown, kneesBent), tip = tip)
    }
}

/**
 * Push-ups. Best with the phone on the floor in front of the face: the camera sees the head,
 * shoulders and arms. Two signs must both happen: the shoulders drop towards the hands, and
 * the elbows bend. Sitting or standing never counts. Filmed from the side (whole body in view),
 * the elbow angle is used with a check that the body stays straight.
 */
class PushUpCounter : RepCounter() {
    override val notVisibleHint = "Get into plank, facing the camera"
    override val goDeeperHint = "Lower… chest to the floor"
    override val comeBackHint = "Good! Push up"
    override val requiredParts = listOf(
        intArrayOf(LEFT_SHOULDER, RIGHT_SHOULDER) to "Get your head and shoulders in view",
        intArrayOf(LEFT_ELBOW, RIGHT_ELBOW) to "Move back a little — show your arms",
        intArrayOf(LEFT_WRIST, RIGHT_WRIST) to "Move back a little — show both hands",
    )

    private val leftArm = intArrayOf(LEFT_SHOULDER, LEFT_ELBOW, LEFT_WRIST, LEFT_HIP, LEFT_KNEE, LEFT_ANKLE)
    private val rightArm = intArrayOf(RIGHT_SHOULDER, RIGHT_ELBOW, RIGHT_WRIST, RIGHT_HIP, RIGHT_KNEE, RIGHT_ANKLE)
    private val arms = listOf(
        Triple(LEFT_SHOULDER, LEFT_ELBOW, LEFT_WRIST),
        Triple(RIGHT_SHOULDER, RIGHT_ELBOW, RIGHT_WRIST),
    )

    /** Plank with straight arms: how high the shoulders are above the hands, in shoulder widths. */
    private val topGap = StartReference()

    /** Shoulder width in pixels at the start; a very different size means it's not the same body. */
    private val widthPx = StartReference()

    @Volatile private var frontView = true

    private fun isFront(pose: BodyPose): Boolean {
        if (!pose.allClear(LEFT_SHOULDER, RIGHT_SHOULDER, LEFT_ELBOW, RIGHT_ELBOW, LEFT_WRIST, RIGHT_WRIST)) return false
        val width = pose.shoulderWidth()!!
        // Big enough: shoulders span at least 12% of the picture width.
        if (width < pose.imageWidth * 0.12f) return false
        // Sitting or standing with the arms down looks a lot like a plank from the front.
        if (isUpright(pose)) return false
        val shoulderY = pose.mid(LEFT_SHOULDER, RIGHT_SHOULDER)!!.y
        // Hands on the floor below the shoulders.
        if (pose.mid(LEFT_WRIST, RIGHT_WRIST)!!.y <= shoulderY) return false
        val slack = width * 0.1f
        for ((s, e, w) in arms) {
            val shoulder = pose[s]!!
            val elbow = pose[e]!!
            val wrist = pose[w]!!
            // Arms straight down to the floor: shoulder, then elbow, then hand.
            if (!(shoulder.y - slack < elbow.y && elbow.y < wrist.y + slack)) return false
            // Each arm a believable length compared with the shoulders.
            val upper = distance(shoulder, elbow)
            val fore = distance(elbow, wrist)
            if (ratio(upper, fore) !in 0.35f..2.8f) return false
            if (ratio(upper + fore, width) !in 0.5f..3.5f) return false
        }
        // Start position: arms straight.
        return elbowBend(pose) < 0.3f
    }

    /**
     * True when the person is sitting or standing. Facing the camera, an upright body shows its
     * hips well below the shoulders (more than a shoulder-width). In a plank the body points
     * away from the camera, so the hips appear close to shoulder height.
     */
    private fun isUpright(pose: BodyPose): Boolean {
        val width = pose.shoulderWidth()?.takeIf { it > 1f } ?: return false
        val shoulderY = pose.mid(LEFT_SHOULDER, RIGHT_SHOULDER)!!.y
        val hipY = pose.mid(LEFT_HIP, RIGHT_HIP)?.y ?: return false
        return (hipY - shoulderY) / width > UPRIGHT_HIP_DROP
    }

    /**
     * How bent the elbows are, 0 (straight) to 1 (fully bent), seen from any angle: a straight
     * arm runs in a line from shoulder to hand, a bent arm makes a detour through the elbow.
     */
    private fun elbowBend(pose: BodyPose): Float {
        val bends = arms.mapNotNull { (s, e, w) ->
            val shoulder = pose[s] ?: return@mapNotNull null
            val elbow = pose[e] ?: return@mapNotNull null
            val wrist = pose[w] ?: return@mapNotNull null
            val detour = (distance(shoulder, elbow) + distance(elbow, wrist)) / distance(shoulder, wrist).coerceAtLeast(1f)
            progress(detour, restValue = 1.08f, activeValue = 1.35f)
        }
        return if (bends.isEmpty()) 0f else bends.average().toFloat()
    }

    private fun isSide(pose: BodyPose): Boolean {
        val joints = pose.bestSide(leftArm, rightArm) ?: return false
        val shoulder = joints[0]
        val hip = joints[3]
        val knee = joints[4]
        val ankle = joints[5]
        val length = distance(shoulder, ankle)
        if (length < max(pose.imageWidth, pose.imageHeight) * 0.35f) return false
        val minX = minOf(shoulder.x, ankle.x)
        val maxX = maxOf(shoulder.x, ankle.x)
        val slack = length * 0.15f
        if (hip.x !in (minX - slack)..(maxX + slack) || knee.x !in (minX - slack)..(maxX + slack)) return false
        return ratio(distance(shoulder, hip), distance(hip, ankle)) in 0.3f..1.5f
    }

    override fun confirmBody(pose: BodyPose) = isFront(pose) || isSide(pose)

    override fun startProblem(pose: BodyPose): String? {
        val width = pose.shoulderWidth() ?: return null
        val shoulderY = pose.mid(LEFT_SHOULDER, RIGHT_SHOULDER)?.y ?: return null
        val handsY = pose.mid(LEFT_WRIST, RIGHT_WRIST)?.y ?: return null
        return when {
            isUpright(pose) -> "Get into plank position"
            handsY <= shoulderY -> "Hands on the floor, under your shoulders"
            width < pose.imageWidth * 0.12f -> "Move the phone closer to your face"
            elbowBend(pose) >= 0.3f -> "Straighten your arms to start"
            else -> "Hold still so the camera can see you clearly"
        }
    }

    override fun keepBody(pose: BodyPose): Boolean {
        if (!frontView) return pose.bestSide(leftArm, rightArm, strict = false) != null
        val width = pose.shoulderWidth() ?: return false
        if (pose.mid(LEFT_WRIST, RIGHT_WRIST) == null) return false
        return !widthPx.isSet || ratio(width, widthPx.value) in 0.6f..1.8f
    }

    override fun calibrate(pose: BodyPose) {
        frontView = isFront(pose)
        if (!frontView) return
        val width = pose.shoulderWidth()!!.coerceAtLeast(1f)
        topGap.calibrate(shoulderGap(pose)!!)
        widthPx.calibrate(width)
    }

    /** How high the shoulders are above the hands, in shoulder widths. */
    private fun shoulderGap(pose: BodyPose): Float? {
        val width = pose.shoulderWidth()?.takeIf { it > 1f } ?: return null
        val shoulder = pose.mid(LEFT_SHOULDER, RIGHT_SHOULDER) ?: return null
        val hands = pose.mid(LEFT_WRIST, RIGHT_WRIST) ?: return null
        return (hands.y - shoulder.y) / width
    }

    override fun measure(pose: BodyPose): Measurement {
        if (!frontView) return measureSide(pose)
        if (isUpright(pose)) return Measurement(0f, "Get into plank position")
        val gap = shoulderGap(pose) ?: return Measurement(0f)
        if (!topGap.isSet) return Measurement(0f)

        // Sign 1: shoulders drop towards the hands, to half their start height or lower.
        val shouldersDown = progress(gap / topGap.value, restValue = 0.85f, activeValue = 0.5f)
        // Sign 2: the elbows bend.
        val bend = elbowBend(pose)

        if (maxOf(shouldersDown, bend) < 0.1f) topGap.follow(gap) // arms straight at rest
        return Measurement(minOf(shouldersDown, bend))
    }

    private fun measureSide(pose: BodyPose): Measurement {
        val j = pose.bestSide(leftArm, rightArm, strict = false) ?: return Measurement(0f)
        val (shoulder, elbow, wrist) = j
        val hip = j[3]
        val ankle = j[5]
        if (!isMostlyHorizontal(shoulder, ankle)) return Measurement(0f, "Get into plank position")
        if (angle(shoulder, hip, ankle) < 145f) return Measurement(0f, "Keep your body straight")
        // Arms straight ≈ 165°, chest down ≈ 90°.
        return Measurement(progress(angle(shoulder, elbow, wrist), restValue = 155f, activeValue = 95f))
    }

    private companion object {
        /** Hips more than this many shoulder-widths below the shoulders = sitting or standing. */
        const val UPRIGHT_HIP_DROP = 0.9f
    }
}

/**
 * Jumping jacks, with the phone in front of the user, head to feet in view.
 *
 * Three things must happen in the same rep: both hands go above the head, the feet land wide
 * (at least 1.5 shoulder widths apart), and there is a jump (the hips or both feet lift for a
 * moment). Moving only the arms, or stepping out without jumping, never counts.
 */
class JumpingJackCounter : RepCounter() {
    override val notVisibleHint = "Face the camera and stand up straight"
    override val goDeeperHint = "Jump! Hands up, feet wide"
    override val comeBackHint = "Now back together"
    override val requiredParts = listOf(
        intArrayOf(LEFT_SHOULDER, RIGHT_SHOULDER) to "Step into the frame",
        intArrayOf(LEFT_WRIST, RIGHT_WRIST) to "Show both hands",
        intArrayOf(LEFT_HIP, RIGHT_HIP) to "Step back — show your hips",
        intArrayOf(LEFT_KNEE, RIGHT_KNEE) to "Step back — show your knees",
        intArrayOf(LEFT_ANKLE, RIGHT_ANKLE) to "Step back — show your feet",
    )

    /** Standing torso length in pixels: the ruler for everything else. */
    private val torsoPx = StartReference()

    /** Standing height of the hips and the feet in the picture, to see a jump. */
    private val hipY = StartReference()
    private val feetY = StartReference()

    /** Frames left in which a recent jump still counts for this rep. */
    @Volatile private var jumpFrames = 0
    @Volatile private var repHasJump = false
    @Volatile private var wasOpen = false

    override fun confirmBody(pose: BodyPose): Boolean {
        if (!pose.allClear(
                LEFT_SHOULDER, RIGHT_SHOULDER, LEFT_HIP, RIGHT_HIP, LEFT_KNEE, RIGHT_KNEE,
                LEFT_ANKLE, RIGHT_ANKLE, LEFT_WRIST, RIGHT_WRIST,
            )
        ) return false
        val shoulderY = pose.mid(LEFT_SHOULDER, RIGHT_SHOULDER)!!.y
        val hip = pose.mid(LEFT_HIP, RIGHT_HIP)!!.y
        val knee = pose.mid(LEFT_KNEE, RIGHT_KNEE)!!.y
        val feet = pose.mid(LEFT_ANKLE, RIGHT_ANKLE)!!.y
        // Standing upright, top to bottom.
        if (!(shoulderY < hip && hip < knee && knee < feet)) return false
        val torso = hip - shoulderY
        // Big enough in frame, with believable proportions.
        if (torso < pose.imageHeight * 0.10f) return false
        if (ratio(knee - hip, torso) !in 0.4f..1.6f) return false
        if (ratio(pose.shoulderWidth()!!, torso) !in 0.3f..2f) return false
        return true
    }

    override fun startProblem(pose: BodyPose): String? {
        standingStartProblem(pose, minTorsoShare = 0.10f)
            ?.takeIf { it != "Hold still so the camera can see you clearly" }
            ?.let { return it }
        val shoulderWidth = pose.shoulderWidth() ?: return null
        val torso = (pose.mid(LEFT_HIP, RIGHT_HIP)?.y ?: return null) - (pose.mid(LEFT_SHOULDER, RIGHT_SHOULDER)?.y ?: return null)
        return if (ratio(shoulderWidth, torso) < 0.3f) "Turn to face the phone" else "Hold still so the camera can see you clearly"
    }

    /** Mid-jump, arms and legs blur; keep tracking while the same body stays upright. */
    override fun keepBody(pose: BodyPose): Boolean {
        val shoulder = pose.mid(LEFT_SHOULDER, RIGHT_SHOULDER) ?: return false
        val hip = pose.mid(LEFT_HIP, RIGHT_HIP) ?: return false
        if (pose.shoulderWidth() == null || shoulder.y >= hip.y) return false
        return !torsoPx.isSet || ratio(hip.y - shoulder.y, torsoPx.value) in 0.6f..1.7f
    }

    override fun calibrate(pose: BodyPose) {
        val shoulder = pose.mid(LEFT_SHOULDER, RIGHT_SHOULDER) ?: return
        val hip = pose.mid(LEFT_HIP, RIGHT_HIP) ?: return
        torsoPx.calibrate(hip.y - shoulder.y)
        hipY.calibrate(hip.y)
        pose.mid(LEFT_ANKLE, RIGHT_ANKLE)?.let { feetY.calibrate(it.y) }
        jumpFrames = 0
        repHasJump = false
        wasOpen = false
    }

    override fun measure(pose: BodyPose): Measurement {
        val shoulderY = pose.mid(LEFT_SHOULDER, RIGHT_SHOULDER)!!.y
        val hip = pose.mid(LEFT_HIP, RIGHT_HIP)!!.y
        val torso = torsoPx.value.coerceAtLeast(1f)
        val shoulderWidth = pose.shoulderWidth()!!.coerceAtLeast(1f)

        // Hands above the head: both of them (an elbow above the shoulder if a hand leaves the picture).
        val hands = minOf(armUp(pose, LEFT_WRIST, LEFT_ELBOW, shoulderY, torso), armUp(pose, RIGHT_WRIST, RIGHT_ELBOW, shoulderY, torso))

        // Feet wide: at least 1.5 shoulder widths apart.
        val la = pose[LEFT_ANKLE]
        val ra = pose[RIGHT_ANKLE]
        val feet = if (la != null && ra != null) progress(abs(la.x - ra.x) / shoulderWidth, 1.0f, 1.5f) else 0f

        // A jump: the hips (or both feet) lift above where they are when standing.
        val feetNow = if (la != null && ra != null) maxOf(la.y, ra.y) else null
        val hipsLift = (hipY.value - hip) / torso
        val feetLift = if (feetNow != null && feetY.isSet) (feetY.value - feetNow) / torso else 0f
        if (hipsLift >= JUMP_LIFT || feetLift >= JUMP_LIFT) jumpFrames = JUMP_MEMORY_FRAMES
        else if (jumpFrames > 0) jumpFrames--

        val open = minOf(hands, feet)
        if (open >= 0.5f) {
            wasOpen = true
            if (jumpFrames > 0) repHasJump = true
        }
        if (open < 0.15f && maxOf(hands, feet) < 0.15f) {
            // Back together at rest: the next rep needs its own jump.
            if (wasOpen) {
                wasOpen = false
                repHasJump = false
            }
            if (jumpFrames == 0) {
                hipY.follow(hip)
                feetNow?.let { feetY.follow(it) }
            }
        }

        val tip = when {
            hands > 0.7f && feet < 0.5f -> "Jump — feet wide too!"
            feet > 0.7f && hands < 0.5f -> "Hands above your head!"
            open > 0.7f && !repHasJump -> "Jump, don't step!"
            else -> null
        }
        // Without a jump the rep can't reach the counting point.
        val depth = if (repHasJump) open else minOf(open, NO_JUMP_LIMIT)
        return Measurement(depth, tip = tip)
    }

    private fun armUp(pose: BodyPose, wristType: Int, elbowType: Int, shoulderY: Float, torso: Float): Float {
        pose[wristType]?.let { return progress((shoulderY - it.y) / torso, restValue = -0.6f, activeValue = 0.4f) }
        pose[elbowType]?.let { return progress((shoulderY - it.y) / torso, restValue = -0.3f, activeValue = 0.15f) }
        return 0f
    }

    private companion object {
        /** A lift of 8% of the torso: clearly more than camera jitter, less than any real jump. */
        const val JUMP_LIFT = 0.08f

        /** A jump stays valid for about a second, enough to open arms and feet after take-off. */
        const val JUMP_MEMORY_FRAMES = 20

        /** Highest depth a rep can reach without a jump: below the counting point. */
        const val NO_JUMP_LIMIT = 0.7f
    }
}
