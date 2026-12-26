package com.youtubly.app.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.youtubly.app.AppActivity
import com.youtubly.app.data.local.entity.PlaylistSummary
import com.youtubly.app.data.repository.PlaylistRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first

@EntryPoint
@InstallIn(SingletonComponent::class)
interface PlaylistsWidgetEntryPoint {
    fun playlistRepository(): PlaylistRepository
}

/** Home-screen widget: your playlists (not the finished ones); tap one to open it in the app. */
class PlaylistsWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val lists = try {
            val repo = EntryPointAccessors.fromApplication(context.applicationContext, PlaylistsWidgetEntryPoint::class.java).playlistRepository()
            repo.playlists.first().filter { !it.isFinished }.take(4)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            com.youtubly.app.core.ErrorLog.record("Widget", e)
            emptyList()
        }
        val look = WidgetLook.of(context)
        provideContent { PlaylistsContent(context, lists, look) }
    }

    companion object {
        suspend fun refresh(context: Context) = runCatching { PlaylistsWidget().updateAll(context) }
    }
}

class PlaylistsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PlaylistsWidget()
}

private fun openPlaylistIntent(context: Context, id: Long?): Intent =
    Intent(context, AppActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        data = Uri.parse(if (id != null) "youtubly://playlist/$id" else "youtubly://playlists")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }

@Composable
private fun PlaylistsContent(context: Context, lists: List<PlaylistSummary>, look: WidgetLook) {
    // Android lays widgets of this app out left to right, so Arabic is put on the right by hand.
    val side = if (look.arabic) Alignment.End else Alignment.Start
    Column(
        GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(look.corner).background(look.card).padding(12.dp),
        horizontalAlignment = side
    ) {
        Text(
            look.t("Playlists", "قوائم التشغيل"),
            modifier = GlanceModifier.clickable(actionStartActivity(openPlaylistIntent(context, null))),
            style = TextStyle(color = look.accentText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        )
        Spacer(GlanceModifier.height(6.dp))
        if (lists.isEmpty()) {
            Text(look.t("No playlists yet", "لا توجد قوائم بعد"), style = TextStyle(color = look.dim, fontSize = 13.sp))
        }
        lists.forEach { p ->
            Column(
                GlanceModifier.fillMaxWidth().padding(vertical = 5.dp).clickable(actionStartActivity(openPlaylistIntent(context, p.id))),
                horizontalAlignment = side
            ) {
                Text(p.name, maxLines = 1, style = TextStyle(color = look.text, fontSize = 14.sp, fontWeight = FontWeight.Medium))
                Text(
                    if (p.autoRemoveFinished && p.finishedCount > 0) look.t("${p.videoCount} left", "المتبقي: ${p.videoCount}")
                    else look.t("${p.videoCount} videos", "عدد الفيديوهات: ${p.videoCount}"),
                    maxLines = 1, style = TextStyle(color = look.dim, fontSize = 12.sp)
                )
            }
        }
    }
}
