package com.youtubly.app.presentation.library

import com.youtubly.app.presentation.blur.BlurredAsyncImage
import com.youtubly.app.presentation.navigation.Screen

import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.FaceRetouchingOff
import androidx.compose.material.icons.rounded.SwipeLeft
import androidx.compose.material.icons.rounded.SwipeRight
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.youtubly.app.domain.model.AuthState
import com.youtubly.app.domain.model.Video
import com.youtubly.app.presentation.components.PlainBackground
import com.youtubly.app.presentation.components.LocalWatchProgress
import com.youtubly.app.presentation.components.bounceClick
import com.youtubly.app.presentation.components.formatCount
import com.youtubly.app.presentation.components.rememberBranding
import com.youtubly.app.presentation.components.shimmer
import com.youtubly.app.presentation.components.staggeredEntrance
import com.youtubly.app.presentation.theme.Tokens
import com.youtubly.app.presentation.theme.PillShape
import com.youtubly.app.presentation.theme.HeaderRow
import com.youtubly.app.presentation.theme.HeaderTitle
import com.youtubly.app.presentation.theme.switchColors

@Composable
fun LibraryScreen(
    onVideoClick: (Video) -> Unit,
    onChannelClick: (String) -> Unit,
    onSignIn: () -> Unit,
    onOpenHistory: () -> Unit = {},
    onOpenHidden: () -> Unit = {},
    onOpenPlaylists: () -> Unit = {},
    onOpenSubscriptions: () -> Unit = {},
    onOpenBlur: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    /** Opens a settings sub-screen by route (Diagnostics, Storage, Backup, SponsorBlock). */
    onOpenRoute: (String) -> Unit = {},
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val auth by viewModel.authState.collectAsStateWithLifecycle()
    val autoSkip by viewModel.autoSkipSponsors.collectAsStateWithLifecycle()
    val deArrow by viewModel.deArrow.collectAsStateWithLifecycle()
    val autoPip by viewModel.autoPip.collectAsStateWithLifecycle()
    val autoplayNext by viewModel.autoplayNext.collectAsStateWithLifecycle()
    val incognito by com.youtubly.app.core.Incognito.on.collectAsStateWithLifecycle()
    val bedtimeOn by viewModel.bedtimeOn.collectAsStateWithLifecycle()
    val bedtimeStart by viewModel.bedtimeStart.collectAsStateWithLifecycle()
    val bedtimeEnd by viewModel.bedtimeEnd.collectAsStateWithLifecycle()
    val bedtimeVolume by viewModel.bedtimeVolume.collectAsStateWithLifecycle()
    val backgroundAudio by viewModel.backgroundAudio.collectAsStateWithLifecycle()
    val seekStep by viewModel.seekStep.collectAsStateWithLifecycle()
    val swipe by viewModel.swipe.collectAsStateWithLifecycle()
    val rotateToFullscreen by viewModel.rotateToFullscreen.collectAsStateWithLifecycle()
    val wifiQuality by viewModel.wifiQuality.collectAsStateWithLifecycle()
    val mobileQuality by viewModel.mobileQuality.collectAsStateWithLifecycle()
    val dataSaver by viewModel.dataSaver.collectAsStateWithLifecycle()
    val dataSaverAudioOnly by viewModel.dataSaverAudioOnly.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val account by viewModel.account.collectAsStateWithLifecycle()
    val signedIn = auth is AuthState.SignedIn

    PlainBackground {
        // Pull to refresh the account data (Watch later, playlists, profile). Only when signed
        // in — local history reads straight from Room and is already live.
        com.youtubly.app.presentation.components.Refreshable(
            refreshing = signedIn && account.loading,
            onRefresh = { if (signedIn) viewModel.loadAccount() },
            modifier = Modifier.fillMaxSize()
        ) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 120.dp + com.youtubly.app.presentation.components.miniBarClearance())
        ) {
            // ---- Title + settings gear ----
            item {
                HeaderRow(Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
                    HeaderTitle("You", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Rounded.Settings, "Settings") }
                }
            }

            // ---- Account: one plain row ----
            item {
                val profile = account.profile
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Tokens.c.kSurfaceVariant)
                            .then(if (account.loading) Modifier.shimmer() else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        if (profile?.avatarUrl != null) {
                            coil3.compose.AsyncImage(profile.avatarUrl, profile.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(Icons.Rounded.AccountCircle, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(30.dp))
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            when {
                                !signedIn -> "Not signed in"
                                profile != null -> profile.name
                                account.loading -> "Loading…"
                                else -> "Signed in"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            when {
                                !signedIn -> "Sign in for your own Home feed"
                                profile != null -> profile.handle ?: "YouTube account"
                                else -> ""
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (signedIn) {
                        androidx.compose.material3.TextButton(onClick = viewModel::signOut) { Text("Sign out") }
                    } else {
                        Button(onClick = onSignIn) { Text("Sign in") }
                    }
                }
                androidx.compose.animation.AnimatedVisibility(account.error != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Text(
                        account.error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }

            if (signedIn && account.watchLater.isNotEmpty()) {
                item { SectionTitle("Watch later · ${account.watchLater.size}") }
                item { VideoRow(account.watchLater, onVideoClick) }
            }
            if (signedIn && account.liked.isNotEmpty()) {
                item { SectionTitle("Liked videos") }
                item { VideoRow(account.liked, onVideoClick) }
            }
            if (history.isNotEmpty()) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { SectionTitle("Recently watched") }
                        androidx.compose.material3.TextButton(onClick = onOpenHistory, modifier = Modifier.padding(end = 8.dp, top = 8.dp)) { Text("See all") }
                    }
                }
                item { VideoRow(history, onVideoClick) }
            }

            // ---- Subscribed channels ----
            if (signedIn && account.channels.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { SectionTitle("Subscriptions · ${account.channels.size}") }
                        androidx.compose.material3.TextButton(onClick = onOpenSubscriptions, modifier = Modifier.padding(end = 8.dp, top = 8.dp)) { Text("Manage") }
                    }
                }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(account.channels, key = { _, c -> c.channelId }) { i, ch ->
                            Column(
                                Modifier.width(76.dp).staggeredEntrance(i).bounceClick { onChannelClick(ch.url) },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .border(2.dp, Tokens.c.kAccent, CircleShape)
                                        .padding(3.dp)
                                        .clip(CircleShape)
                                        .shimmer()
                                ) {
                                    BlurredAsyncImage(ch.avatarUrl, ch.name, channel = com.youtubly.app.blur.channelKeyOf(ch.channelId), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    ch.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    textAlign = TextAlign.Center,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun VideoRow(videos: List<Video>, onVideoClick: (Video) -> Unit) {
    val progressMap = LocalWatchProgress.current.value
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(videos, key = { i, v -> "${v.id}_$i" }) { i, v ->
            val branding = rememberBranding(v.id)
            val progress = progressMap[v.id] ?: 0f
            Column(Modifier.width(200.dp).staggeredEntrance(i).bounceClick { onVideoClick(v) }) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(MaterialTheme.shapes.medium).shimmer()) {
                    BlurredAsyncImage(branding?.thumbnailUrl ?: com.youtubly.app.presentation.components.thumbnailFor(v.thumbnailUrl), null, channel = com.youtubly.app.blur.channelKeyOf(v.uploaderUrl), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    if (progress > 0.01f) {
                        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Tokens.c.kTextOnDark.copy(alpha = 0.3f))) {
                            Box(Modifier.fillMaxWidth(progress).height(3.dp).background(Tokens.c.kAccent))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    branding?.title ?: v.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(v.uploaderName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun ToggleRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val change = { v: Boolean ->
        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)   // a light tick
        onChange(v)
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(MaterialTheme.shapes.medium).clickable { change(!checked) }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = change,
            colors = switchColors()
        )
    }
}

/** Choosing a time (minutes after midnight), in the colours of the theme. */
@kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val state = androidx.compose.material3.rememberTimePickerState(
        initial / 60, initial % 60, android.text.format.DateFormat.is24HourFormat(androidx.compose.ui.platform.LocalContext.current)
    )
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        text = {
            androidx.compose.material3.TimePicker(state, colors = androidx.compose.material3.TimePickerDefaults.colors(
                clockDialColor = Tokens.c.kSurfaceVariant, selectorColor = Tokens.c.kAccent, clockDialSelectedContentColor = Tokens.c.kTextOnAccent,
                timeSelectorSelectedContainerColor = Tokens.c.kAccent, timeSelectorSelectedContentColor = Tokens.c.kTextOnAccent,
                timeSelectorUnselectedContainerColor = Tokens.c.kSurfaceVariant
            ))
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { onPick(state.hour * 60 + state.minute) }) { Text("OK") } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

internal fun hhmm(min: Int): String = "%02d:%02d".format(min / 60, min % 60)

/** Start / end times (system time picker) and the volume cap, under the Bedtime toggle. */
@Composable
internal fun BedtimeDetails(start: Int, end: Int, volume: Int, onStart: (Int) -> Unit, onEnd: (Int) -> Unit, onVolume: (Int) -> Unit) {
    var picking by remember { mutableStateOf<Pair<Int, (Int) -> Unit>?>(null) }
    fun pick(initial: Int, onPick: (Int) -> Unit) { picking = initial to onPick }
    picking?.let { (initial, onPick) -> TimeDialog(initial, onDismiss = { picking = null }) { picking = null; onPick(it) } }
    Column(Modifier.padding(start = 38.dp, top = 4.dp, bottom = 8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.material3.AssistChip(onClick = { pick(start, onStart) }, label = { Text("From ${hhmm(start)}") })
            androidx.compose.material3.AssistChip(onClick = { pick(end, onEnd) }, label = { Text("Until ${hhmm(end)}") })
        }
        Spacer(Modifier.height(6.dp))
        Text("Video volume during bedtime", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(40, 60, 80, 100).forEach { pct ->
                androidx.compose.material3.FilterChip(
                    selected = volume == pct, onClick = { onVolume(pct) },
                    label = { Text(if (pct == 100) "No cap" else "$pct%") }
                )
            }
        }
    }
}

/** Download rules: Wi-Fi only, minimum battery, and an overnight window for new downloads. */
@kotlin.OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun DownloadRulesSettings(rules: com.youtubly.app.domain.download.DownloadRules, onChange: (com.youtubly.app.domain.download.DownloadRules) -> Unit) {
    var picking by remember { mutableStateOf<Pair<Int, (Int) -> Unit>?>(null) }
    fun pickHour(initial: Int, onPick: (Int) -> Unit) { picking = initial to onPick }
    picking?.let { (initial, onPick) -> TimeDialog(initial * 60, onDismiss = { picking = null }) { picking = null; onPick(it / 60) } }
    Column {
        ToggleRow(Icons.Rounded.Wifi, "Wi-Fi only", "Downloads wait until you're on Wi-Fi (not mobile data)", rules.wifiOnly) { onChange(rules.copy(wifiOnly = it)) }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.BatteryAlert, null, tint = Tokens.c.kAccentDark)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Pause on low battery", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text("Downloads wait below this level unless charging", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(8.dp))
        androidx.compose.foundation.layout.FlowRow(Modifier.padding(start = 38.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.youtubly.app.domain.download.DownloadRules.BATTERY_STEPS.forEach { pct ->
                androidx.compose.material3.FilterChip(
                    selected = rules.minBatteryPercent == pct, onClick = { onChange(rules.copy(minBatteryPercent = pct)) },
                    label = { Text(if (pct == 0) "Off" else "$pct%") }, shape = PillShape
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        ToggleRow(Icons.Rounded.Bedtime, "Overnight downloads", "New downloads start only inside the time window below", rules.scheduleEnabled) { onChange(rules.copy(scheduleEnabled = it)) }
        androidx.compose.animation.AnimatedVisibility(rules.scheduleEnabled) {
            Column(Modifier.padding(start = 38.dp, top = 4.dp, bottom = 4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.AssistChip(onClick = { pickHour(rules.startHour) { onChange(rules.copy(startHour = it)) } }, label = { Text("From %02d:00".format(rules.startHour)) })
                    androidx.compose.material3.AssistChip(onClick = { pickHour(rules.endHour) { onChange(rules.copy(endHour = it)) } }, label = { Text("Until %02d:00".format(rules.endHour)) })
                }
                Text(
                    "Pressing resume on a download always starts it right away.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

private val SEEK_STEPS = listOf(5, 10, 15, 30)

/** Swipe distance presets: how far a card must be dragged before the action fires. */
private val SWIPE_DISTANCES = listOf(40 to "Light", 55 to "Normal", 70 to "Deliberate", 85 to "Very firm")

@kotlin.OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeActionsSettings(
    s: com.youtubly.app.presentation.components.SwipeSettings,
    onRight: (Boolean) -> Unit,
    onLeft: (Boolean) -> Unit,
    onDistance: (Int) -> Unit,
) {
    Column {
        ToggleRow(Icons.Rounded.SwipeRight, "Swipe right: Not interested", "Hides that video", s.right, onRight)
        Spacer(Modifier.height(14.dp))
        ToggleRow(Icons.Rounded.SwipeLeft, "Swipe left: Don't recommend channel", "Hides every video from that channel", s.left, onLeft)
        androidx.compose.animation.AnimatedVisibility(s.right || s.left) {
            Column(Modifier.padding(top = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Straighten, null, tint = Tokens.c.kAccentDark)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Swipe distance", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text("How far to drag a card (${s.distancePct}% of its width). Quick flicks never count",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(8.dp))
                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier.padding(start = 38.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SWIPE_DISTANCES.forEach { (pct, label) ->
                        androidx.compose.material3.FilterChip(
                            selected = s.distancePct == pct,
                            onClick = { onDistance(pct) },
                            label = { Text(label) },
                            shape = PillShape
                        )
                    }
                }
            }
        }
    }
}

@kotlin.OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun SeekStepRow(selected: Int, onSelect: (Int) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.FastForward, null, tint = Tokens.c.kAccentDark)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Seek step", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text("Double-tap the sides of the video; each extra tap adds a step", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(8.dp))
        androidx.compose.foundation.layout.FlowRow(
            modifier = Modifier.padding(start = 38.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SEEK_STEPS.forEach { sec ->
                androidx.compose.material3.FilterChip(
                    selected = selected == sec,
                    onClick = { onSelect(sec) },
                    label = { Text("$sec s") },
                    shape = PillShape
                )
            }
        }
    }
}

private val QUALITY_OPTIONS = listOf(0, 1080, 720, 480, 360)

@kotlin.OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun QualityRow(icon: ImageVector, title: String, selected: Int, onSelect: (Int) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Tokens.c.kAccentDark)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text("Applies to the next video you open", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(8.dp))
        androidx.compose.foundation.layout.FlowRow(
            modifier = Modifier.padding(start = 38.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QUALITY_OPTIONS.forEach { q ->
                androidx.compose.material3.FilterChip(
                    selected = selected == q,
                    onClick = { onSelect(q) },
                    label = { Text(if (q == 0) "Auto" else "${q}p") },
                    shape = PillShape
                )
            }
        }
    }
}

@Composable
internal fun NavRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
    }
}

/** A small coloured label above a group of rows. */
@Composable
internal fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = Tokens.c.kAccentDark,
        modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 4.dp)
    )
}

/** A group of rows: no box, no fill - just the page's own side margins. */
@Composable
internal fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.padding(horizontal = 20.dp).fillMaxWidth()) { content() }
}
