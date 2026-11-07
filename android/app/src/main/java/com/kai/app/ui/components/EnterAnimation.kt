package com.kai.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/**
 * Lightweight replacement for framer-motion's staggered entrance used across
 * the web screens (fade + slide up after a delay).
 */
@Composable
fun EnterAnimation(
    delayMillis: Int = 0,
    durationMillis: Int = 500,
    content: @Composable () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(delayMillis.toLong())
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(durationMillis)) +
            slideInVertically(tween(durationMillis)) { fullHeight -> fullHeight / 5 },
    ) {
        content()
    }
}
