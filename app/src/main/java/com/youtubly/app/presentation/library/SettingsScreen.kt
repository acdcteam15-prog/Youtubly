package com.youtubly.app.presentation.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.PaddingValues
import com.youtubly.app.presentation.components.SimpleTopBar
import com.youtubly.app.presentation.components.PlainBackground
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.FaceRetouchingOff
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.youtubly.app.presentation.components.AuroraBackground
import com.youtubly.app.presentation.components.staggeredEntrance
import com.youtubly.app.presentation.navigation.Screen

/**
 * Settings: a short list of groups. Each group shows what it is set to now; tap it to open its
 * options in place (one group open at a time). Searching opens every group that matches.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenRoute: (String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
    musicVm: com.youtubly.app.presentation.music.MusicRemoverViewModel = hiltViewModel(),
) {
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
    val showShortsTab by viewModel.showShortsTab.collectAsStateWithLifecycle()
    val downloadRules by viewModel.downloadRules.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val accent by viewModel.accent.collectAsStateWithLifecycle()
    val dynamicColor by viewModel.dynamicColor.collectAsStateWithLifecycle()
    val tintedSurfaces by viewModel.tintedSurfaces.collectAsStateWithLifecycle()
    val seekStep by viewModel.seekStep.collectAsStateWithLifecycle()
    val swipe by viewModel.swipe.collectAsStateWithLifecycle()
    val rotateToFullscreen by viewModel.rotateToFullscreen.collectAsStateWithLifecycle()
    val wifiQuality by viewModel.wifiQuality.collectAsStateWithLifecycle()
    val mobileQuality by viewModel.mobileQuality.collectAsStateWithLifecycle()
    val dataSaver by viewModel.dataSaver.collectAsStateWithLifecycle()
    val dataSaverAudioOnly by viewModel.dataSaverAudioOnly.collectAsStateWithLifecycle()
    val music by musicVm.settings.collectAsStateWithLifecycle()
    val autoCleanWatchLater by viewModel.autoCleanWatchLater.collectAsStateWithLifecycle()
    val keepOnAudio by viewModel.keepScreenOnAudio.collectAsStateWithLifecycle()
    val keepOnVideo by viewModel.keepScreenOnVideo.collectAsStateWithLifecycle()
    val lowBatteryPct by viewModel.lowBatteryAudioPct.collectAsStateWithLifecycle()
    val appLockOn by com.youtubly.app.security.AppLockState.enabled.collectAsStateWithLifecycle()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var query by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    var open by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }

    fun q(v: Int) = if (v == 0) "Auto" else "${v}p"
    fun onOff(b: Boolean) = if (b) "On" else "Off"

    // Group id, icon, colour, title, live summary, search words.
    val groups = listOf(
        Group("play", Icons.Rounded.PlayCircle, 0xFFE53935, "Playback",
            "Autoplay ${onOff(autoplayNext).lowercase()} · ${seekStep}s skip",
            "playback seek step skip swipe gestures autoplay picture-in-picture pip audio screen off background rotate fullscreen"),
        Group("screen", Icons.Rounded.BatteryAlert, 0xFFFB8C00, "Screen and battery",
            "Awake while watching: ${onOff(keepOnVideo).lowercase()}" + if (bedtimeOn) " · Bedtime on" else "",
            "screen awake keep on audio mode battery low power bedtime night warm dim"),
        Group("data", Icons.Rounded.Wifi, 0xFF1E88E5, "Data and quality",
            "Wi-Fi ${q(wifiQuality)} · Mobile ${q(mobileQuality)}" + if (dataSaver) " · Saver on" else "",
            "data quality wifi wi-fi mobile saver audio-only 360p resolution"),
        Group("downloads", Icons.Rounded.Download, 0xFF43A047, "Downloads",
            listOfNotNull("Wi-Fi only".takeIf { downloadRules.wifiOnly }, "Overnight".takeIf { downloadRules.scheduleEnabled },
                "Battery ${downloadRules.minBatteryPercent}%+".takeIf { downloadRules.minBatteryPercent > 0 }).joinToString(" · ").ifEmpty { "Any time" },
            "downloads wifi battery overnight schedule rules pause"),
        Group("filters", Icons.Rounded.FaceRetouchingOff, 0xFF8E24AA, "Content filters",
            listOfNotNull("Music remover".takeIf { music.enabled }, "Sponsors skipped".takeIf { autoSkip }, "DeArrow".takeIf { deArrow })
                .joinToString(" · ").ifEmpty { "Blur, music remover, sponsors" },
            "content blur faces people music remover sponsorblock sponsors dearrow clickbait titles thumbnails"),
        Group("look", Icons.Rounded.Palette, 0xFF00897B, "Look and feel",
            (com.youtubly.app.presentation.theme.ThemeMode.entries.firstOrNull { it.name == themeMode }?.label ?: "Theme") + if (dynamicColor) " · Wallpaper colours" else "",
            "appearance theme dark light black accent colour color wallpaper material you tinted shorts tab"),
        Group("privacy", Icons.Rounded.Lock, 0xFF546E7A, "Privacy",
            listOfNotNull("App lock".takeIf { appLockOn }, "Incognito".takeIf { incognito }).joinToString(" · ").ifEmpty { "App lock, incognito, history" },
            "privacy app lock fingerprint incognito history hidden videos channels watch later clean"),
        Group("library", Icons.Rounded.Folder, 0xFF6D4C41, "Library",
            "Channel groups, YouTube links",
            "library channel groups lectures news open youtube links default"),
        Group("about", Icons.Rounded.Info, 0xFF757575, "About and backup",
            "Version ${com.youtubly.app.BuildConfig.VERSION_NAME}",
            "about updates version storage backup restore diagnostics errors"),
    )
    val searching = query.isNotBlank()
    val shown = groups.filter { !searching || com.youtubly.app.core.SearchText.matches(it.words + " " + it.title, query) }

    PlainBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            SimpleTopBar("Settings", onBack)
            androidx.compose.material3.OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text("Search settings") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear") } },
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            )
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp + com.youtubly.app.presentation.components.miniBarClearance()),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
            ) {
                if (shown.isEmpty()) item {
                    Text("No settings match \"$query\"", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
                }
                shown.forEachIndexed { index, g ->
                    item(key = g.id) {
                        GroupCard(
                            g, index, expanded = searching || open == g.id,
                            onToggle = { open = if (open == g.id) null else g.id },
                            modifier = Modifier.animateItem()
                        ) {
                            when (g.id) {
                                "play" -> {
                                    ToggleRow(Icons.Rounded.SkipNext, "Autoplay", "Play the next video when one ends", autoplayNext, viewModel::setAutoplayNext)
                                    SeekStepRow(seekStep, viewModel::setSeekStep)
                                    SwipeActionsSettings(swipe, viewModel::setSwipeRight, viewModel::setSwipeLeft, viewModel::setSwipeDistance)
                                    ToggleRow(Icons.Rounded.PictureInPictureAlt, "Picture-in-picture", "Small window when you leave the app", autoPip, viewModel::setAutoPip)
                                    ToggleRow(Icons.Rounded.Headphones, "Play with screen off", "Keeps the sound going when the screen turns off", backgroundAudio, viewModel::setBackgroundAudio)
                                    ToggleRow(Icons.Rounded.ScreenRotation, "Rotate to fullscreen", "Turn the phone sideways to go fullscreen", rotateToFullscreen, viewModel::setRotateToFullscreen)
                                }
                                "screen" -> {
                                    ToggleRow(Icons.Rounded.LightMode, "Keep screen on while watching", "", keepOnVideo, viewModel::setKeepScreenOnVideo)
                                    ToggleRow(Icons.Rounded.Headphones, "Keep screen on in audio mode", "Off: the screen sleeps while you listen", keepOnAudio, viewModel::setKeepScreenOnAudio)
                                    BatteryRuleRow(lowBatteryPct, viewModel::setLowBatteryAudioPct)
                                    ToggleRow(Icons.Rounded.Bedtime, "Bedtime mode", "Warm, dim and quieter ${hhmm(bedtimeStart)} to ${hhmm(bedtimeEnd)}", bedtimeOn, viewModel::setBedtimeOn)
                                    AnimatedVisibility(bedtimeOn) {
                                        BedtimeDetails(
                                            start = bedtimeStart, end = bedtimeEnd, volume = bedtimeVolume,
                                            onStart = viewModel::setBedtimeStart, onEnd = viewModel::setBedtimeEnd, onVolume = viewModel::setBedtimeVolume
                                        )
                                    }
                                }
                                "data" -> {
                                    QualityRow(Icons.Rounded.Wifi, "Wi-Fi quality", wifiQuality, viewModel::setWifiQuality)
                                    Spacer(Modifier.height(8.dp))
                                    QualityRow(Icons.Rounded.SignalCellularAlt, "Mobile data quality", mobileQuality, viewModel::setMobileQuality)
                                    ToggleRow(Icons.Rounded.DataSaverOn, "Data saver", "On mobile data: small thumbnails, 360p at most", dataSaver, viewModel::setDataSaver)
                                    AnimatedVisibility(dataSaver) {
                                        ToggleRow(Icons.Rounded.MusicNote, "Start in audio-only", "With data saver on, videos open as audio", dataSaverAudioOnly, viewModel::setDataSaverAudioOnly)
                                    }
                                }
                                "downloads" -> DownloadRulesSettings(downloadRules, viewModel::setDownloadRules)
                                "filters" -> {
                                    NavRow(Icons.Rounded.FaceRetouchingOff, "Content blur", "Hide faces and people in thumbnails and videos", { onOpenRoute(Screen.BlurSettings.route) })
                                    NavRow(if (music.enabled) Icons.Rounded.MusicOff else Icons.Rounded.MusicNote, "Music remover",
                                        if (music.enabled) "On: keeps voices, removes music" else "Off", { onOpenRoute(Screen.MusicRemover.route) })
                                    ToggleRow(Icons.Rounded.Shield, "Skip sponsors", "SponsorBlock skips sponsor parts by itself", autoSkip, viewModel::setAutoSkip)
                                    AnimatedVisibility(autoSkip) {
                                        NavRow(Icons.Rounded.Tune, "Choose what gets skipped", "Sponsors, intros, reminders...", { onOpenRoute(Screen.SponsorBlock.route) })
                                    }
                                    ToggleRow(Icons.Rounded.AutoAwesome, "DeArrow", "Replace clickbait titles and thumbnails", deArrow, viewModel::setDeArrow)
                                }
                                "look" -> {
                                    AppearanceSettings(themeMode, accent, dynamicColor, tintedSurfaces, viewModel::setThemeMode, viewModel::setAccent, viewModel::setDynamicColor, viewModel::setTintedSurfaces)
                                    ToggleRow(Icons.Rounded.Smartphone, "Shorts tab on channels", "A separate tab on channel pages", showShortsTab, viewModel::setShowShortsTab)
                                }
                                "privacy" -> {
                                    ToggleRow(Icons.Rounded.Lock, "App lock", "Fingerprint or screen lock to open the app; hidden in recent apps", appLockOn) { on ->
                                        if (on && !com.youtubly.app.security.AppLock.isAvailable(ctx)) {
                                            android.widget.Toast.makeText(ctx, "Set a screen lock or fingerprint on your phone first", android.widget.Toast.LENGTH_LONG).show()
                                        } else com.youtubly.app.security.AppLockState.setEnabled(ctx, on)
                                    }
                                    ToggleRow(Icons.Rounded.VisibilityOff, "Incognito", "Save no history or searches until the app restarts", incognito, com.youtubly.app.core.Incognito::set)
                                    NavRow(Icons.Rounded.History, "History", "Search or clear what you watched", { onOpenRoute(Screen.History.route) })
                                    NavRow(Icons.Rounded.VisibilityOff, "Hidden videos and channels", "Undo \"Not interested\"", { onOpenRoute(Screen.Hidden.route) })
                                    ToggleRow(Icons.Rounded.WatchLater, "Clean up Watch later", "Signed in: remove videos from Watch later once watched", autoCleanWatchLater, viewModel::setAutoCleanWatchLater)
                                }
                                "library" -> {
                                    NavRow(Icons.Rounded.Folder, "Channel groups", "Lectures, news... one feed per group", { onOpenRoute(Screen.ChannelGroups.route) })
                                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                                        NavRow(Icons.Rounded.Link, "Open YouTube links here", "Android asks once: Add link, tick youtube.com") {
                                            // Android 12+ only opens unverified web links in an app once the user allows them here.
                                            runCatching {
                                                ctx.startActivity(android.content.Intent(
                                                    android.provider.Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,
                                                    android.net.Uri.parse("package:${ctx.packageName}")
                                                ))
                                            }
                                        }
                                    }
                                }
                                "about" -> {
                                    NavRow(Icons.Rounded.SystemUpdate, "App updates", "Version ${com.youtubly.app.BuildConfig.VERSION_NAME}", { onOpenRoute(Screen.Updates.route) })
                                    NavRow(Icons.Rounded.Storage, "Storage", "See and clear what the app keeps", { onOpenRoute(Screen.Storage.route) })
                                    NavRow(Icons.Rounded.SettingsBackupRestore, "Backup and restore", "Save your settings to a file", { onOpenRoute(Screen.Backup.route) })
                                    NavRow(Icons.Rounded.BugReport, "Diagnostics", "Recent errors, to send when something breaks", { onOpenRoute(Screen.Diagnostics.route) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private class Group(val id: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val color: Long, val title: String, val summary: String, val words: String)

/** One settings group: coloured icon, title, what it is set to now, and its options sliding open below. */
@Composable
private fun GroupCard(
    g: Group, index: Int, expanded: Boolean, onToggle: () -> Unit,
    modifier: Modifier = Modifier, content: @Composable () -> Unit
) {
    val tint = androidx.compose.ui.graphics.Color(g.color)
    val rotation by androidx.compose.animation.core.animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")
    val elevation by androidx.compose.animation.core.animateDpAsState(if (expanded) 3.dp else 0.dp, label = "lift")
    androidx.compose.material3.Surface(
        modifier = modifier.fillMaxWidth().staggeredEntrance(index),
        shape = MaterialTheme.shapes.extraLarge,
        color = if (expanded) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = elevation
    ) {
        Column(Modifier.animateContentSize(androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 400f))) {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.foundation.layout.Box(
                    Modifier.size(42.dp).clip(androidx.compose.foundation.shape.CircleShape).background(tint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) { Icon(g.icon, null, tint = tint, modifier = Modifier.size(22.dp)) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(g.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    androidx.compose.animation.AnimatedContent(g.summary, label = "summary") { s ->
                        Text(s, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
                Icon(Icons.Rounded.ExpandMore, if (expanded) "Close" else "Open",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.graphicsLayer { rotationZ = rotation })
            }
            AnimatedVisibility(
                expanded,
                enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()
            ) {
                Column(Modifier.padding(start = 4.dp, end = 4.dp, bottom = 12.dp)) {
                    androidx.compose.material3.HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Card { content() }
                }
            }
        }
    }
}

/** "Low battery: listen only" - chips for the battery level at or below which new videos start as audio only. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun BatteryRuleRow(pct: Int, onChange: (Int) -> Unit) {
    Column(Modifier.padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.BatteryAlert, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.padding(start = 16.dp)) {
                Text("Low battery: audio only", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "New videos start without picture at or below this level (not while charging)",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        androidx.compose.foundation.layout.FlowRow(
            Modifier.padding(start = 40.dp, top = 8.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
        ) {
            listOf(0 to "Off", 10 to "10%", 15 to "15%", 20 to "20%", 30 to "30%").forEach { (value, label) ->
                androidx.compose.material3.FilterChip(selected = pct == value, onClick = { onChange(value) }, label = { Text(label) })
            }
        }
    }
}
