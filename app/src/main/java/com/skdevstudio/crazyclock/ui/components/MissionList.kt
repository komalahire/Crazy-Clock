package com.skdevstudio.crazyclock.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.skdevstudio.crazyclock.data.Exercise
import com.skdevstudio.crazyclock.ui.theme.Brand

/** The wake-up missions as selectable cards. */
@Composable
fun MissionList(
    selected: Exercise?,
    onSelect: (Exercise) -> Unit,
    modifier: Modifier = Modifier,
    reps: Int? = null,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Exercise.entries.forEach { exercise ->
            val isSelected = exercise == selected
            BrandCard(Modifier.fillMaxWidth(), selected = isSelected, onClick = { onSelect(exercise) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(exercise.icon, highlighted = isSelected, size = 52.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                        Text(
                            if (reps != null) "$reps ${exercise.title}" else exercise.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = Brand.Text,
                        )
                        Text(exercise.tagline, style = MaterialTheme.typography.bodyMedium, color = Brand.TextMuted)
                    }
                    if (selected != null) SelectDot(isSelected)
                }
            }
        }
    }
}
