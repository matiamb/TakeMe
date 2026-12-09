package com.gfreeman.takeme.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally

const val SCREEN_TRANSITION_DURATION_MS = 300

fun horizontalSlideIn(forward: Boolean): EnterTransition =
    slideInHorizontally(animationSpec = tween(SCREEN_TRANSITION_DURATION_MS)) { width ->
        if (forward) width else -width
    }

fun horizontalSlideOut(forward: Boolean): ExitTransition =
    slideOutHorizontally(animationSpec = tween(SCREEN_TRANSITION_DURATION_MS)) { width ->
        if (forward) -width else width
    }
