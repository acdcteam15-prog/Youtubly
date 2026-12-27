package com.youtubly.app.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import kotlinx.coroutines.delay
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.youtubly.app.presentation.theme.Tokens

/**
 * Diagonal sweeping shimmer for something that is still loading. Behind a picture it stops when [loading] turns false, and
 * after [maxMs] in any case: the picture covers it by then, and an animation nobody sees costs battery and smoothness.
 */
fun Modifier.shimmer(loading: Boolean = true, maxMs: Long = 6_000L): Modifier = composed {
    var timeUp by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (maxMs != Long.MAX_VALUE) { delay(maxMs); timeUp = true } }
    val base = Tokens.c.kSkeleton
    if (!loading || timeUp || rememberReduceMotion()) return@composed background(base)
    val highlight = Tokens.c.kCardBg
    val x = rememberInfiniteTransition(label = "shimmer").animateFloat(
        initialValue = -600f,
        targetValue = 1400f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerX"
    )
    // Read while drawing, so each step only repaints and does not compose the card again.
    drawBehind {
        drawRect(Brush.linearGradient(listOf(base, highlight, base), start = Offset(x.value, 0f), end = Offset(x.value + 500f, 300f)))
    }
}

@Composable
fun VideoCardSkeleton(modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(MaterialTheme.shapes.large)
                .shimmer(maxMs = Long.MAX_VALUE)
        )
        Spacer(Modifier.height(12.dp))
        Row {
            Box(Modifier.size(36.dp).clip(CircleShape).shimmer(maxMs = Long.MAX_VALUE))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Box(Modifier.fillMaxWidth(0.9f).height(14.dp).clip(RoundedCornerShape(7.dp)).shimmer(maxMs = Long.MAX_VALUE))
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth(0.55f).height(12.dp).clip(RoundedCornerShape(6.dp)).shimmer(maxMs = Long.MAX_VALUE))
            }
        }
    }
}

@Composable
fun SkeletonFeed(modifier: Modifier = Modifier, count: Int = 4) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp), userScrollEnabled = false) {
        items(count) { VideoCardSkeleton() }
    }
}
