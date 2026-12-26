package com.youtubly.app.presentation.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import com.youtubly.app.presentation.theme.HeaderTitle

/** Kept for older callers; titles take the colour of the header band now. */
@Composable
fun GradientTitle(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.displaySmall) =
    HeaderTitle(text, modifier, style = style)
