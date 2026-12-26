package com.youtubly.app.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.youtubly.app.presentation.theme.pageBackground

/** The page of the active theme. (It used to be a moving colour glow; the themes have their own gradients and patterns now.) */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize().pageBackground(), content = content)
}
