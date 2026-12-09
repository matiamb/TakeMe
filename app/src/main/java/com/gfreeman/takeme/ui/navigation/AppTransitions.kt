package com.gfreeman.takeme.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally

const val SCREEN_TRANSITION_DURATION_MS = 300

fun horizontalSlideFadeIn(forward: Boolean): EnterTransition =
    slideInHorizontally(animationSpec = tween(SCREEN_TRANSITION_DURATION_MS)) { width ->
        if (forward) width else -width
    } + fadeIn(animationSpec = tween(SCREEN_TRANSITION_DURATION_MS))

fun horizontalSlideFadeOut(forward: Boolean): ExitTransition =
    slideOutHorizontally(animationSpec = tween(SCREEN_TRANSITION_DURATION_MS)) { width ->
        if (forward) -width else width
    } + fadeOut(animationSpec = tween(SCREEN_TRANSITION_DURATION_MS))
