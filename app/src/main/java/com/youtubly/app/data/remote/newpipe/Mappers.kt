package com.youtubly.app.data.remote.newpipe

import com.youtubly.app.domain.model.Video
import org.schabi.newpipe.extractor.stream.StreamInfoItem

/** Shorts are filtered out everywhere in the app. */
fun StreamInfoItem.isShort(): Boolean = isShortFormContent || url.contains("/shorts/")

/** Without Shorts and without the words a channel has asked to hide (see ChannelRulesFilter). */
fun List<StreamInfoItem>.toVideosWithoutShorts(): List<Video> =
    filterNot { it.isShort() }.map { it.toVideo() }.filter(com.youtubly.app.domain.playback.ChannelRulesFilter::allows)

fun StreamInfoItem.toVideo(): Video = Video(
    id = extractVideoId(url),
    url = url,
    title = name,
    uploaderName = uploaderName ?: "",
    uploaderUrl = uploaderUrl,
    thumbnailUrl = cardThumbnail(thumbnails),
    duration = duration,
    viewCount = viewCount,
    uploadDate = textualUploadDate,
    isLive = streamType == org.schabi.newpipe.extractor.stream.StreamType.LIVE_STREAM,
    uploaderAvatarUrl = runCatching { uploaderAvatars.maxByOrNull { it.height }?.url }.getOrNull()
)

fun extractVideoId(url: String): String {
    val v = Regex("[?&]v=([A-Za-z0-9_-]{11})").find(url)?.groupValues?.get(1)
    if (v != null) return v
    val short = Regex("youtu\\.be/([A-Za-z0-9_-]{11})").find(url)?.groupValues?.get(1)
    if (short != null) return short
    val shorts = Regex("/shorts/([A-Za-z0-9_-]{11})").find(url)?.groupValues?.get(1)
    return shorts ?: url.substringAfterLast("/")
}


/**
 * Thumbnail for a list card: the smallest one that is still sharp on a phone-width card
 * (about 360–720 px tall) instead of the largest. Lists scroll faster and use far less data;
 * falls back to the largest when sizes are unknown.
 */
fun cardThumbnail(thumbnails: List<org.schabi.newpipe.extractor.Image>): String? =
    thumbnails.filter { it.height in 300..720 }.minByOrNull { it.height }?.url
        ?: thumbnails.maxByOrNull { it.height }?.url
