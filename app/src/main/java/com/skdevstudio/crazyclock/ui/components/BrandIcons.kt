package com.skdevstudio.crazyclock.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SportsGymnastics
import androidx.compose.ui.graphics.vector.ImageVector
import com.skdevstudio.crazyclock.data.Exercise
import com.skdevstudio.crazyclock.data.SoundCategory

val Exercise.icon: ImageVector
    get() = when (this) {
        Exercise.SQUATS -> Icons.Rounded.AccessibilityNew
        Exercise.PUSH_UPS -> Icons.Rounded.FitnessCenter
        Exercise.JUMPING_JACKS -> Icons.Rounded.SportsGymnastics
    }

val SoundCategory.icon: ImageVector
    get() = when (this) {
        SoundCategory.GENTLE -> Icons.Rounded.Spa
        SoundCategory.ENERGETIC -> Icons.Rounded.Bolt
        SoundCategory.NATURE -> Icons.Rounded.Forest
        SoundCategory.LOUD -> Icons.Rounded.Campaign
        SoundCategory.CRAZY -> Icons.Rounded.Celebration
    }
