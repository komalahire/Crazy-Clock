package com.skdevstudio.crazyclock.data

enum class Exercise(
    val title: String,
    val tagline: String,
    val setupHint: String,
) {
    SQUATS(
        title = "Squats",
        tagline = "Easiest to start",
        setupHint = "Stand the phone upright in front of you, about 1.5 m away, so you're visible from head to knees.",
    ),
    PUSH_UPS(
        title = "Push-ups",
        tagline = "Phone on the floor",
        setupHint = "Place the phone on the floor in front of your face, about 1 m from your hands, camera facing you.",
    ),
    JUMPING_JACKS(
        title = "Jumping jacks",
        tagline = "Full-body wake-up",
        setupHint = "Stand the phone upright in front of you, about 2 m away, so your raised hands and knees stay visible.",
    ),
}
