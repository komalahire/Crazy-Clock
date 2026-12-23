package com.skdevstudio.crazyclock.pose

import com.google.mlkit.vision.pose.PoseLandmark.LEFT_ANKLE
import com.google.mlkit.vision.pose.PoseLandmark.LEFT_ELBOW
import com.google.mlkit.vision.pose.PoseLandmark.LEFT_WRIST
import com.google.mlkit.vision.pose.PoseLandmark.RIGHT_ELBOW
import com.google.mlkit.vision.pose.PoseLandmark.RIGHT_WRIST
import com.google.mlkit.vision.pose.PoseLandmark.LEFT_HIP
import com.google.mlkit.vision.pose.PoseLandmark.LEFT_KNEE
import com.google.mlkit.vision.pose.PoseLandmark.LEFT_SHOULDER
import com.google.mlkit.vision.pose.PoseLandmark.RIGHT_ANKLE
import com.google.mlkit.vision.pose.PoseLandmark.RIGHT_HIP
import com.google.mlkit.vision.pose.PoseLandmark.RIGHT_KNEE
import com.google.mlkit.vision.pose.PoseLandmark.RIGHT_SHOULDER
import org.junit.Assert.assertEquals
import org.junit.Test

class RepCounterTest {

    private val w = 480
    private val h = 640

    /** A person standing (bend = 0) or squatting (bend = 1), filling most of the frame. */
    private fun person(bend: Float, confidence: Float = 0.99f): BodyPose {
        val shoulderY = 160f + 90f * bend
        val hipY = 330f + 90f * bend
        val kneeY = 450f + 10f * bend
        val kneeX = 200f + 70f * bend
        fun j(x: Float, y: Float) = Joint(x, y, confidence)
        return BodyPose(
            mapOf(
                LEFT_SHOULDER to j(200f, shoulderY), RIGHT_SHOULDER to j(280f, shoulderY),
                LEFT_HIP to j(205f, hipY), RIGHT_HIP to j(275f, hipY),
                LEFT_KNEE to j(kneeX, kneeY), RIGHT_KNEE to j(kneeX + 70f, kneeY),
                LEFT_ANKLE to j(200f, 580f), RIGHT_ANKLE to j(280f, 580f),
            ),
            w, h,
        )
    }

    /**
     * Facing the camera: the thighs point at the lens and look tiny, the knee angle on screen
     * barely changes, but the hips clearly drop to knee height.
     */
    private fun frontPerson(bend: Float): BodyPose {
        val hipY = 330f + 100f * bend
        val kneeY = 450f + 5f * bend
        fun j(x: Float, y: Float) = Joint(x, y, 0.95f)
        return BodyPose(
            mapOf(
                LEFT_SHOULDER to j(200f, 160f + 90f * bend), RIGHT_SHOULDER to j(280f, 160f + 90f * bend),
                LEFT_HIP to j(205f, hipY), RIGHT_HIP to j(275f, hipY),
                LEFT_KNEE to j(195f, kneeY), RIGHT_KNEE to j(285f, kneeY),
                LEFT_ANKLE to j(200f, 580f), RIGHT_ANKLE to j(280f, 580f),
            ),
            w, h,
        )
    }

    /** ML Kit's guess from a hand close to the camera: a squashed skeleton in a small area. */
    private fun fakeFromHand(bend: Float): BodyPose {
        fun j(x: Float, y: Float) = Joint(x, y, 0.9f)
        val k = 40f * bend
        return BodyPose(
            mapOf(
                LEFT_SHOULDER to j(220f, 300f), RIGHT_SHOULDER to j(260f, 300f),
                LEFT_HIP to j(222f, 330f), RIGHT_HIP to j(258f, 330f),
                LEFT_KNEE to j(222f + k, 360f), RIGHT_KNEE to j(258f + k, 360f),
                LEFT_ANKLE to j(220f, 390f), RIGHT_ANKLE to j(260f, 390f),
            ),
            w, h,
        )
    }

    private fun run(counter: RepCounter, poses: List<BodyPose?>): Int {
        var t = 0L
        var reps = 0
        poses.forEach { reps = counter.update(it, t).reps; t += 50 }
        return reps
    }

    private fun squats(n: Int, make: (Float) -> BodyPose?) = buildList {
        repeat(15) { add(make(0f)) } // stand still first
        repeat(n) {
            repeat(12) { add(make(1f)) }
            repeat(12) { add(make(0f)) }
        }
    }

    @Test fun realSquatsAreCounted() = assertEquals(3, run(SquatCounter(), squats(3, ::person)))

    @Test fun frontFacingSquatsAreCounted() = assertEquals(3, run(SquatCounter(), squats(3, ::frontPerson)))

    @Test fun aBlurryFrameMidRepIsForgiven() {
        val poses = buildList {
            repeat(15) { add(person(0f)) }
            repeat(6) { add(person(1f)) }
            repeat(2) { add(null) }         // two blurry frames at the bottom
            repeat(6) { add(person(1f)) }
            repeat(12) { add(person(0f)) }
        }
        assertEquals(1, run(SquatCounter(), poses))
    }

    private fun withoutFeet(pose: BodyPose) =
        BodyPose(pose.joints.filterKeys { it != LEFT_ANKLE && it != RIGHT_ANKLE }, w, h)

    @Test fun squatsCountWithoutFeetInView() =
        assertEquals(3, run(SquatCounter(), squats(3) { withoutFeet(frontPerson(it)) }))

    @Test fun missingKneesAsksToStepBackALittle() {
        val upperBody = BodyPose(
            person(0f).joints.filterKeys { it != LEFT_ANKLE && it != RIGHT_ANKLE && it != LEFT_KNEE && it != RIGHT_KNEE },
            w, h,
        )
        assertEquals("Step back a little — show your knees", SquatCounter().framingHint(upperBody))
        assertEquals("Step into the frame", SquatCounter().framingHint(null))
        assertEquals(null, SquatCounter().framingHint(withoutFeet(person(0f))))
    }

    /** Plank facing the phone on the floor: shoulders drop towards the hands as the arms bend. */
    private fun frontPushUp(bend: Float): BodyPose {
        fun j(x: Float, y: Float) = Joint(x, y, 0.95f)
        val shoulderY = 250f + 150f * bend
        return BodyPose(
            mapOf(
                LEFT_SHOULDER to j(170f, shoulderY), RIGHT_SHOULDER to j(310f, shoulderY),
                LEFT_ELBOW to j(150f - 50f * bend, 360f + 40f * bend), RIGHT_ELBOW to j(330f + 50f * bend, 360f + 40f * bend),
                LEFT_WRIST to j(150f, 470f), RIGHT_WRIST to j(330f, 470f),
            ),
            w, h,
        )
    }

    @Test fun frontFacingPushUpsAreCounted() = assertEquals(3, run(PushUpCounter(), squats(3, ::frontPushUp)))

    /** Same plank, with the hips visible just behind the shoulders (as a floor camera sees them). */
    private fun frontPushUpWithHips(bend: Float): BodyPose {
        val plank = frontPushUp(bend)
        fun j(x: Float, y: Float) = Joint(x, y, 0.9f)
        return BodyPose(plank.joints + mapOf(LEFT_HIP to j(195f, 300f), RIGHT_HIP to j(285f, 300f)), w, h)
    }

    @Test fun pushUpsWithHipsInViewAreCounted() =
        assertEquals(3, run(PushUpCounter(), squats(3, ::frontPushUpWithHips)))

    /** Sitting down (move = 1) and standing up (move = 0) in front of the camera, arms by the sides. */
    private fun sitStand(move: Float): BodyPose {
        fun j(x: Float, y: Float) = Joint(x, y, 0.95f)
        val shoulderY = 200f + 120f * move
        val hipY = shoulderY + 170f
        val wristY = shoulderY + 160f - 100f * move // hands come up onto the lap
        return BodyPose(
            mapOf(
                LEFT_SHOULDER to j(170f, shoulderY), RIGHT_SHOULDER to j(310f, shoulderY),
                LEFT_ELBOW to j(160f, shoulderY + 85f), RIGHT_ELBOW to j(320f, shoulderY + 85f),
                LEFT_WRIST to j(165f, wristY), RIGHT_WRIST to j(315f, wristY),
                LEFT_HIP to j(190f, hipY), RIGHT_HIP to j(290f, hipY),
            ),
            w, h,
        )
    }

    @Test fun sittingAndStandingAreNotPushUps() = assertEquals(0, run(PushUpCounter(), squats(5, ::sitStand)))

    @Test fun pushUpsAreNotCountedFromAHand() = assertEquals(0, run(PushUpCounter(), squats(5, ::fakeFromHand)))

    /**
     * Jumping jack, facing the camera with the feet in view. [open] 0 = feet together, arms down;
     * 1 = hands above the head; [feetWide] spreads the feet; [lift] raises the whole body (a jump).
     */
    private fun jackPose(open: Float, feetWide: Float = open, lift: Float = 0f): BodyPose {
        fun j(x: Float, y: Float) = Joint(x, y - lift, 0.95f)
        val handY = 330f - 300f * open
        return BodyPose(
            mapOf(
                LEFT_SHOULDER to j(200f, 160f), RIGHT_SHOULDER to j(280f, 160f),
                LEFT_WRIST to j(190f - 30f * open, handY), RIGHT_WRIST to j(290f + 30f * open, handY),
                LEFT_HIP to j(210f, 330f), RIGHT_HIP to j(270f, 330f),
                LEFT_KNEE to j(212f - 30f * feetWide, 450f), RIGHT_KNEE to j(268f + 30f * feetWide, 450f),
                LEFT_ANKLE to j(212f - 60f * feetWide, 580f), RIGHT_ANKLE to j(268f + 60f * feetWide, 580f),
            ),
            w, h,
        )
    }

    /** Stand still, then [n] reps; each rep optionally starts with a short jump off the ground. */
    private fun jacks(n: Int, jump: Boolean, feetWide: Float = 1f) = buildList {
        repeat(15) { add(jackPose(0f)) }
        repeat(n) {
            if (jump) repeat(2) { add(jackPose(0.2f, feetWide = 0.2f * feetWide, lift = 25f)) } // take off
            repeat(12) { add(jackPose(1f, feetWide = feetWide)) }                                // land open
            repeat(12) { add(jackPose(0f)) }                                                    // back together
        }
    }

    @Test fun realJumpingJacksAreCounted() = assertEquals(3, run(JumpingJackCounter(), jacks(3, jump = true)))

    @Test fun movingOnlyTheArmsIsNotAJumpingJack() =
        assertEquals(0, run(JumpingJackCounter(), jacks(5, jump = false, feetWide = 0f)))

    @Test fun steppingOutWithoutJumpingIsNotAJumpingJack() =
        assertEquals(0, run(JumpingJackCounter(), jacks(5, jump = false)))

    @Test fun armsOnlyWithAJumpIsNotAJumpingJack() =
        assertEquals(0, run(JumpingJackCounter(), jacks(5, jump = true, feetWide = 0f)))

    @Test fun oneBadFrameDoesNotStopSquatCounting() {
        val poses = buildList {
            repeat(15) { add(frontPerson(0f)) }
            // One glitchy frame: the knees jump far down the picture.
            val glitch = frontPerson(0f)
            add(BodyPose(glitch.joints.mapValues { (type, joint) ->
                if (type == LEFT_KNEE || type == RIGHT_KNEE) joint.copy(y = joint.y + 120f) else joint
            }, w, h))
            addAll(squats(5, ::frontPerson).drop(15))
        }
        assertEquals(5, run(SquatCounter(), poses))
    }

    /** Bending only the back: shoulders go down, hips and knees stay where they are. */
    private fun backBend(bend: Float): BodyPose {
        val standing = frontPerson(0f)
        return BodyPose(standing.joints.mapValues { (type, joint) ->
            if (type == LEFT_SHOULDER || type == RIGHT_SHOULDER) joint.copy(y = joint.y + 100f * bend) else joint
        }, w, h)
    }

    @Test fun bendingOnlyTheBackIsNotASquat() = assertEquals(0, run(SquatCounter(), squats(5, ::backBend)))

    /** Standing on one leg: the left knee comes up to hip height (lift = 1), hips stay put. */
    private fun liftOneLeg(lift: Float): BodyPose {
        val standing = frontPerson(0f)
        return BodyPose(standing.joints.mapValues { (type, joint) ->
            when (type) {
                LEFT_KNEE -> joint.copy(y = joint.y - 110f * lift)
                LEFT_ANKLE -> joint.copy(y = joint.y - 90f * lift)
                else -> joint
            }
        }, w, h)
    }

    @Test fun liftingOneLegIsNotASquat() = assertEquals(0, run(SquatCounter(), squats(5, ::liftOneLeg)))

    /** Crossing the left leg over the right: the knee moves across and a little up, hips stay. */
    private fun crossOneLeg(cross: Float): BodyPose {
        val standing = frontPerson(0f)
        return BodyPose(standing.joints.mapValues { (type, joint) ->
            when (type) {
                LEFT_KNEE -> joint.copy(x = joint.x + 90f * cross, y = joint.y - 50f * cross)
                LEFT_ANKLE -> joint.copy(x = joint.x + 120f * cross, y = joint.y - 30f * cross)
                else -> joint
            }
        }, w, h)
    }

    @Test fun crossingOneLegIsNotASquat() = assertEquals(0, run(SquatCounter(), squats(5, ::crossOneLeg)))

    /** Small knee dips: hips go down a little, knees bend a little. */
    @Test fun sidewaysPersonIsAskedToTurn() {
        val standing = frontPerson(0f)
        val sideways = BodyPose(standing.joints.mapValues { (type, joint) ->
            if (type == RIGHT_SHOULDER) joint.copy(x = 210f) else joint // shoulders overlap
        }, w, h)
        assertEquals("Turn to face the phone", SquatCounter().framingHint(sideways))
    }

    @Test fun farAwayPersonIsAskedToComeCloser() {
        val standing = frontPerson(0f)
        val far = BodyPose(standing.joints.mapValues { (_, joint) ->
            joint.copy(x = 240f + (joint.x - 240f) * 0.4f, y = 320f + (joint.y - 320f) * 0.4f)
        }, w, h)
        assertEquals("Come a little closer to the phone", SquatCounter().framingHint(far))
    }

    @Test fun personSittingInFrontOfThePushUpCameraIsAskedToPlank() =
        assertEquals("Get into plank position", PushUpCounter().framingHint(sitStand(0f)))

    @Test fun smallKneeDipsAreNotSquats() = assertEquals(0, run(SquatCounter(), squats(5) { frontPerson(it * 0.3f) }))

    @Test fun handWavingIsNotCounted() = assertEquals(0, run(SquatCounter(), squats(5, ::fakeFromHand)))

    @Test fun nothingInViewIsNotCounted() = assertEquals(0, run(SquatCounter(), squats(5) { null }))

    @Test fun blurryGuessedJointsAreNotCounted() =
        assertEquals(0, run(SquatCounter(), squats(5) { person(it, confidence = 0.4f) }))

    @Test fun losingTheBodyMidRepCancelsIt() {
        val poses = buildList {
            repeat(15) { add(person(0f)) }
            repeat(12) { add(person(1f)) } // down
            repeat(3) { add(null) }         // body lost at the bottom
            repeat(12) { add(fakeFromHand(0f)) } // a hand "stands up"
        }
        assertEquals(0, run(SquatCounter(), poses))
    }
}
