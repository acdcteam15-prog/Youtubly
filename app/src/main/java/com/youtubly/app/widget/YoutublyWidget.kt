package com.youtubly.app.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.youtubly.app.AppActivity
import com.youtubly.app.R

class YoutublyWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = try { WidgetData.load(context) } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            com.youtubly.app.core.ErrorLog.record("Widget", e)
            WidgetState(null, null)
        }
        val look = WidgetLook.of(context)
        provideContent { WidgetContent(context, state, look) }
    }

    companion object {
        /** Re-render every placed instance (playback changed, etc.). */
        suspend fun refresh(context: Context) = runCatching { YoutublyWidget().updateAll(context) }
    }
}

class YoutublyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = YoutublyWidget()
}

/** Play/pause button → the app's player (same process), then redraw the widget. */
class PlayPauseAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        WidgetData.togglePlayPause(context)
        // The player's state flips a moment after the call; redraw now and once more shortly after.
        YoutublyWidget.refresh(context)
        kotlinx.coroutines.delay(700)
        YoutublyWidget.refresh(context)
    }
}

private val UrlKey = ActionParameters.Key<String>("url")
private val StartKey = ActionParameters.Key<Long>("startMs")

/** "Continue watching" ▶ → starts that video as background audio, from where it was left off. */
class PlayContinueAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val url = parameters[UrlKey] ?: return
        val ok = WidgetData.playContinue(context, url, parameters[StartKey] ?: 0L)
        if (!ok) {
            // Couldn't start it here (offline?): open the app on that video instead of doing nothing.
            context.startActivity(openVideoIntent(context, url))
        }
        YoutublyWidget.refresh(context)
    }
}

/** Opens a video through the same VIEW-link path as a browser tap (MainActivity.handleIntent). */
internal fun openVideoIntent(context: Context, url: String?): Intent =
    Intent(context, AppActivity::class.java).apply {
        if (url != null) { action = Intent.ACTION_VIEW; data = Uri.parse(url) }
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }

@Composable
private fun WidgetContent(context: Context, state: WidgetState, look: WidgetLook) {
    Box(
        GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(look.corner).background(look.card).padding(10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val np = state.nowPlaying
        val cont = state.continueItem
        when {
            np != null -> ItemRow(
                look = look,
                label = if (np.isPlaying) look.t("Now playing", "يعمل الآن") else look.t("Paused", "متوقف مؤقتًا"),
                title = np.title,
                subtitle = np.subtitle,
                thumb = np.thumb,
                progress = null,
                openIntent = openVideoIntent(context, np.videoUrl),
                playing = np.isPlaying,
                buttonAction = actionRunCallback<PlayPauseAction>()
            )
            cont != null -> ItemRow(
                look = look,
                label = look.t("Continue watching", "متابعة المشاهدة"),
                title = cont.title,
                subtitle = com.youtubly.app.core.metaLine(
                    cont.channel.ifBlank { null },
                    cont.remainingSec.takeIf { it > 0 }?.let { look.t("${formatLeft(it)} left", "المتبقي ${formatLeft(it)}") }, separator = " · "
                ),
                thumb = cont.thumb,
                progress = cont.progress,
                openIntent = openVideoIntent(context, cont.url),
                playing = false,
                buttonAction = actionRunCallback<PlayContinueAction>(
                    androidx.glance.action.actionParametersOf(UrlKey to cont.url, StartKey to cont.startMs)
                )
            )
            else -> Column(
                GlanceModifier.fillMaxWidth().clickable(actionStartActivity(openVideoIntent(context, null))),
                horizontalAlignment = if (look.arabic) Alignment.End else Alignment.Start
            ) {
                Text("Youtubly", style = TextStyle(color = look.text, fontSize = 15.sp, fontWeight = FontWeight.Bold))
                Text(look.t("Nothing to continue yet — tap to open", "لا شيء لمتابعته بعد، المس للفتح"), style = TextStyle(color = look.dim, fontSize = 12.sp))
            }
        }
    }
}

@Composable
private fun ItemRow(
    look: WidgetLook,
    label: String,
    title: String,
    subtitle: String?,
    thumb: android.graphics.Bitmap?,
    progress: Float?,
    openIntent: Intent,
    playing: Boolean,
    buttonAction: Action
) {
    val picture: @Composable () -> Unit = {
        Column {
            if (thumb != null) Image(
                provider = ImageProvider(thumb), contentDescription = null, contentScale = ContentScale.Crop,
                modifier = GlanceModifier.width(112.dp).height(63.dp).cornerRadius(10.dp).background(look.placeholder)
            ) else Image(
                provider = ImageProvider(R.drawable.ic_tile_play), contentDescription = null, colorFilter = ColorFilter.tint(look.accentText),
                modifier = GlanceModifier.width(112.dp).height(63.dp).cornerRadius(10.dp).background(look.placeholder).padding(16.dp)
            )
            if (progress != null && progress > 0f) {
                Spacer(GlanceModifier.height(3.dp))
                Row(GlanceModifier.width(112.dp).height(3.dp).background(look.track)) {
                    Box(GlanceModifier.width((112 * progress).dp).fillMaxHeight().background(look.accent)) {}
                }
            }
        }
    }
    val words: @Composable () -> Unit = {
        Column(horizontalAlignment = if (look.arabic) Alignment.End else Alignment.Start) {
            Text(label, style = TextStyle(color = look.accentText, fontSize = 11.sp, fontWeight = FontWeight.Medium))
            Text(title, maxLines = 2, style = TextStyle(color = look.text, fontSize = 14.sp, fontWeight = FontWeight.Medium))
            if (!subtitle.isNullOrBlank()) Text(subtitle, maxLines = 1, style = TextStyle(color = look.dim, fontSize = 12.sp))
        }
    }
    val button: @Composable () -> Unit = {
        Image(
            provider = ImageProvider(if (playing) R.drawable.ic_tile_pause else R.drawable.ic_tile_play),
            contentDescription = if (playing) look.t("Pause", "إيقاف مؤقت") else look.t("Play", "تشغيل"),
            colorFilter = ColorFilter.tint(look.onAccent),
            modifier = GlanceModifier.size(44.dp).cornerRadius(22.dp).background(look.accent).padding(10.dp).clickable(buttonAction)
        )
    }
    val open = actionStartActivity(openIntent)
    // Android lays widgets of this app out left to right, so in Arabic the order is turned around by hand.
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (look.arabic) {
            button()
            Spacer(GlanceModifier.width(6.dp))
            Box(GlanceModifier.defaultWeight().clickable(open), contentAlignment = Alignment.CenterEnd) { words() }
            Spacer(GlanceModifier.width(10.dp))
            Box(GlanceModifier.clickable(open)) { picture() }
        } else {
            Box(GlanceModifier.clickable(open)) { picture() }
            Spacer(GlanceModifier.width(10.dp))
            Box(GlanceModifier.defaultWeight().clickable(open), contentAlignment = Alignment.CenterStart) { words() }
            Spacer(GlanceModifier.width(6.dp))
            button()
        }
    }
}

private fun formatLeft(sec: Long): String =
    if (sec >= 3600) "%d:%02d:%02d".format(sec / 3600, sec % 3600 / 60, sec % 60) else "%d:%02d".format(sec / 60, sec % 60)
