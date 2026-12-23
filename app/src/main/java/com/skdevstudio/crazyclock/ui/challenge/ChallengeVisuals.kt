package com.skdevstudio.crazyclock.ui.challenge

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skdevstudio.crazyclock.pose.BodyPose
import com.skdevstudio.crazyclock.pose.RepCounter
import com.skdevstudio.crazyclock.pose.Tone
import com.skdevstudio.crazyclock.ui.theme.Brand
import kotlin.math.max
import kotlin.random.Random

/** Green for counted progress: the counting circle after the first rep, and the depth bar. */
val CountGreen = Color(0xFF16A34A)
private val CountGreenLight = Color(0xFF4ADE80)

fun Tone.color(): Color = when (this) {
    // Shown over the camera image, so these stay light.
    Tone.GOOD -> CountGreen
    Tone.WARN -> Color(0xFFFFB199)
    Tone.NEUTRAL -> Color.White
}

/** Draws the detected skeleton on top of the camera feed, matching PreviewView's FILL_CENTER crop. */
@Composable
fun SkeletonOverlay(
    pose: BodyPose?,
    mirror: Boolean,
    color: Color,
    tracked: Boolean,
    modifier: Modifier = Modifier,
) {
    // Whatever part of the body the camera sees is drawn straight away. It turns bright once
    // the counter has locked on; until then it stays a soft white outline.
    val line = if (tracked) color else Color.White.copy(alpha = 0.7f)
    val glow = if (tracked) color.copy(alpha = 0.25f) else Color.Transparent
    Canvas(modifier.fillMaxSize()) {
        if (pose == null) return@Canvas
        val scale = max(size.width / pose.imageWidth, size.height / pose.imageHeight)
        val dx = (size.width - pose.imageWidth * scale) / 2
        val dy = (size.height - pose.imageHeight * scale) / 2
        fun map(type: Int): Offset? = pose[type]?.let {
            val x = it.x * scale + dx
            Offset(if (mirror) size.width - x else x, it.y * scale + dy)
        }

        BodyPose.BONES.forEach { (a, b) ->
            val p1 = map(a) ?: return@forEach
            val p2 = map(b) ?: return@forEach
            drawLine(glow, p1, p2, strokeWidth = 22f, cap = StrokeCap.Round)
            drawLine(line, p1, p2, strokeWidth = 8f, cap = StrokeCap.Round)
        }
        BodyPose.FACE_BONES.forEach { (a, b) ->
            val p1 = map(a) ?: return@forEach
            val p2 = map(b) ?: return@forEach
            drawLine(line.copy(alpha = line.alpha * 0.8f), p1, p2, strokeWidth = 4f, cap = StrokeCap.Round)
        }
        BodyPose.SMALL_JOINTS.forEach { type ->
            val p = map(type) ?: return@forEach
            drawCircle(Color.White, radius = 5f, center = p)
        }
        BodyPose.BODY_JOINTS.forEach { type ->
            val p = map(type) ?: return@forEach
            drawCircle(glow.copy(alpha = if (tracked) 0.35f else 0f), radius = 18f, center = p)
            drawCircle(Color.White, radius = 10f, center = p)
            drawCircle(if (tracked) Brand.Primary else Color.White.copy(alpha = 0.6f), radius = 6f, center = p)
        }
    }
}

/** Big circular progress ring with the rep count bouncing in the middle. */
@Composable
fun RepRing(reps: Int, target: Int, modifier: Modifier = Modifier) {
    val progress by animateFloatAsState(reps / target.toFloat(), spring(dampingRatio = 0.6f), label = "ring")
    // Orange until the first rep is counted, then green until the end.
    val fill by animateColorAsState(if (reps > 0) CountGreen else Brand.Primary, label = "ringFill")
    Box(modifier.size(150.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 14.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawCircle(fill.copy(alpha = 0.92f), radius = size.minDimension / 2)
            drawArc(Color.White.copy(alpha = 0.12f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            rotate(-90f) {
                drawArc(
                    Color.White,
                    0f, 360f * progress, false, Offset(inset, inset), arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedContent(
                targetState = reps,
                transitionSpec = {
                    (slideInVertically { it } + scaleIn(initialScale = 1.6f) + fadeIn()) togetherWith
                        (slideOutVertically { -it } + fadeOut())
                },
                label = "count",
            ) { value ->
                Text("$value", fontSize = 54.sp, fontWeight = FontWeight.Light, color = Color.White)
            }
            Text("of $target", color = Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * Vertical meter showing how deep the current movement is — this is exactly what the app "judges".
 * The marker line shows the depth needed for a rep to count.
 */
@Composable
fun DepthMeter(depth: Float, modifier: Modifier = Modifier) {
    val color = CountGreenLight
    val animated by animateFloatAsState(depth, spring(stiffness = 400f), label = "depth")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .width(18.dp)
                .height(220.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(Color.Black.copy(alpha = 0.45f)),
        ) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(animated.coerceIn(0.02f, 1f))
                    .clip(RoundedCornerShape(9.dp))
                    .background(Brush.verticalGradient(listOf(color, color.copy(alpha = 0.5f)))),
            )
            // Threshold marker: the movement must pass this line to count.
            Canvas(Modifier.fillMaxSize()) {
                val y = size.height * (1 - RepCounter.ACTIVE_AT)
                drawLine(Color.White, Offset(0f, y), Offset(size.width, y), strokeWidth = 3.dp.toPx())
            }
        }
        Text("DEPTH", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
fun FeedbackPill(text: String, tone: Tone, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = text to tone,
        transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.9f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.9f)) },
        modifier = modifier,
        label = "feedback",
    ) { (msg, t) ->
        Text(
            msg,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.Black.copy(alpha = 0.62f))
                .padding(horizontal = 22.dp, vertical = 12.dp),
            color = t.color(),
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

private class Confetto(val x: Float, val speed: Float, val drift: Float, val size: Float, val spin: Float, val color: Color, val delay: Float)

/** Endless falling confetti for the success screen. */
@Composable
fun Confetti(modifier: Modifier = Modifier) {
    val palette = listOf(Color.White, Brand.PrimarySoft, Color(0xFFFFC08A), Color(0xFFFFE0B2), Color(0xFFFFD1BD))
    val pieces = remember {
        List(90) {
            Confetto(
                x = Random.nextFloat(),
                speed = 0.6f + Random.nextFloat() * 0.8f,
                drift = Random.nextFloat() * 2 - 1,
                size = 10f + Random.nextFloat() * 14f,
                spin = Random.nextFloat() * 720f,
                color = palette.random(),
                delay = Random.nextFloat(),
            )
        }
    }
    val t by rememberInfiniteTransition(label = "confetti").animateFloat(
        0f, 1f, infiniteRepeatable(tween(3_000, easing = LinearEasing)), label = "confetti-t",
    )
    Canvas(modifier.fillMaxSize()) {
        pieces.forEach { p ->
            val progress = (t * p.speed + p.delay) % 1f
            val x = p.x * size.width + p.drift * 60f * progress * 4
            val y = progress * (size.height + 60f) - 30f
            rotate(p.spin * progress, Offset(x, y)) {
                drawRect(p.color, Offset(x - p.size / 2, y - p.size / 4), Size(p.size, p.size / 2))
            }
        }
    }
}
