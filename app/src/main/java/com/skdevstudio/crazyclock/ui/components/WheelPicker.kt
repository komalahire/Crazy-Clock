package com.skdevstudio.crazyclock.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import com.skdevstudio.crazyclock.ui.theme.Brand
import kotlin.math.abs

private val ITEM_HEIGHT = 56.dp
private const val VISIBLE = 5
private const val LOOP_REPEAT = 1000

/**
 * A scroll wheel like Samsung Clock's: the centred value is large and dark, neighbours fade
 * and shrink. [loop] makes it wrap around (for hours and minutes).
 */
@Composable
fun WheelPicker(
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 80.dp,
    loop: Boolean = true,
    textStyle: TextStyle = MaterialTheme.typography.displayMedium,
) {
    val currentOnSelected by rememberUpdatedState(onSelected)
    val count = if (loop) items.size * LOOP_REPEAT else items.size
    val start = if (loop) items.size * (LOOP_REPEAT / 2) + selectedIndex else selectedIndex
    val state = rememberLazyListState(initialFirstVisibleItemIndex = start)
    val haptics = LocalHapticFeedback.current
    val itemPx = with(LocalDensity.current) { ITEM_HEIGHT.toPx() }

    // The item sitting in the centre slot right now.
    val centred by remember {
        derivedStateOf {
            state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > itemPx / 2) 1 else 0
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { centred }.distinctUntilChanged().collect {
            if (state.isScrollInProgress) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }.collect { scrolling ->
            if (!scrolling) currentOnSelected(centred % items.size)
        }
    }

    LazyColumn(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state),
        modifier = modifier.width(width).height(ITEM_HEIGHT * VISIBLE),
        contentPadding = PaddingValues(vertical = ITEM_HEIGHT * (VISIBLE / 2)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(count) { index ->
            Box(
                Modifier
                    .height(ITEM_HEIGHT)
                    .fillMaxWidth()
                    .graphicsLayer {
                        // Distance (in items) from the centre slot, including the partial scroll.
                        val offset = (index - state.firstVisibleItemIndex) - state.firstVisibleItemScrollOffset / itemPx
                        val d = abs(offset).coerceAtMost(2.5f)
                        alpha = 1f - d * 0.32f
                        scaleX = 1f - d * 0.12f
                        scaleY = scaleX
                    },
                contentAlignment = Alignment.Center,
            ) {
                val isCentre = index == centred
                Text(
                    items[index % items.size],
                    style = textStyle,
                    color = if (isCentre) Brand.Text else Brand.TextMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Hour : minute : AM/PM wheels, reporting the time in 24-hour format. */
@Composable
fun TimeWheel(hour: Int, minute: Int, onChange: (hour: Int, minute: Int) -> Unit, modifier: Modifier = Modifier) {
    val hours = remember { (1..12).map { it.toString() } }
    val minutes = remember { (0..59).map { "%02d".format(it) } }
    val periods = remember { listOf("AM", "PM") }
    val hour12 = if (hour % 12 == 0) 12 else hour % 12
    val pm = hour >= 12

    fun to24(h12: Int, isPm: Boolean) = (h12 % 12) + if (isPm) 12 else 0

    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        // Highlight band behind the selected row.
        Box(
            Modifier
                .fillMaxWidth()
                .height(ITEM_HEIGHT)
                .background(Brand.PrimarySoft, RoundedCornerShape(16.dp))
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            WheelPicker(hours, hour12 - 1, onSelected = { onChange(to24(it + 1, pm), minute) })
            Text(":", style = MaterialTheme.typography.displayMedium, color = Brand.Text)
            WheelPicker(minutes, minute, onSelected = { onChange(hour, it) })
            WheelPicker(
                periods,
                if (pm) 1 else 0,
                onSelected = { onChange(to24(hour12, it == 1), minute) },
                width = 72.dp,
                loop = false,
                textStyle = MaterialTheme.typography.headlineMedium,
            )
        }
    }
}
