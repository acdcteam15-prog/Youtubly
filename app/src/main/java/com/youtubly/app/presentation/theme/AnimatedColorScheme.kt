package com.youtubly.app.presentation.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Cross-fades all theme colours when the look changes. On first composition there is nothing to fade from, so launch is
 * instant - no flash of the wrong theme.
 */
@Composable
internal fun fadingColors(shown: ShownLook, durationMs: Int = 350): KColors {
    val target = remember(shown) { shown.colors.toCompose(shown.night) }
    var from by remember { mutableStateOf(target) }
    var to by remember { mutableStateOf(target) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(target) {
        if (target === to) return@LaunchedEffect
        from = blend(from, to, progress.value)
        to = target
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing))
        from = target
    }
    val t = progress.value
    return if (t >= 1f) to else remember(from, to, t) { blend(from, to, t) }
}
