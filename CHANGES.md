## 2.1.1

- Smoother scrolling and less battery use. Every thumbnail kept a hidden loading animation running after its picture had loaded.
- App lock now also covers menus and dialogs that were open when the app locked.
- Tapping the Back arrow twice quickly no longer leaves an empty screen.
- Opening the queue of a long playlist is instant, and starts at the video that is playing.
- The Back button works again after the player was minimised while its touch lock was on.
- Downloads started from a video's menu now follow that channel's own rules.
- Installing an update no longer freezes the app while the file is handed to Android.
- An update download that Android interrupts no longer blocks later update checks.
- Downloads continue by themselves when YouTube is busy, instead of failing.
- New "Pause all" and "Continue all" buttons when several downloads are listed.
- Opening Youtubly from the recent apps list no longer restarts the last shared link.
- Search keeps loading more results after a refresh without connection.
- Settings backups no longer contain the GitHub token. Delete old backup files that were shared if a token was set.
- Your channels, Watch later and Liked stay on screen when a refresh fails.
- The widgets and the app icon change at Fajr more reliably.
- Failed downloads now show their reason in Settings > Diagnostics.

## 2.1.0
- **All 20 themes of Booky, with exactly the same colours, in light and dark.** Every screen, sheet, menu, widget and notification follows them. Settings > Look and feel > Appearance shows and changes them.
- **A new theme every day, the same one as Booky on the same day.** It changes at Fajr. Friday, Ramadan, the Eids and National Day have their own look, and a silent note at sunrise names the day's theme.
- **Ten accent colours, three corner styles, gradients and background patterns.** "Surprise me" picks another theme.
- **Saved looks.** Keep your favourite combinations and bring one back with a tap.
- **The app icon and the splash screen follow the theme.** The icon changes a moment after you leave the app, when nothing is playing.
- **The Appearance page, widgets and morning note also speak Arabic,** right to left.
- The font is Booky's. Choosing a time now uses a dialog in the theme's colours.
- The look is part of Backup and restore.
- Removed: wallpaper colours, tinted surfaces, the old accents and the Black mode (it became the Black theme in dark).
- Fixed: the "update available" card on Home sat under the clock.
- Also includes everything listed under 2.0.6.

## 2.0.6
- **A queued download no longer fails because its link expired.** Downloads that waited for Wi-Fi, night hours or the battery now fetch a new link and carry on.
- **Automatic channel downloads now serve every channel on each run.** Only the first one was handled before, and a video that could not be queued was never tried again.
- **Search loads more results as you scroll.** Back returns to your recent searches.
- **Deleting a download now asks first.** Removing one history entry can be undone.
- **Saved has a search box once it holds more than six items.** Tap a failed or paused download to start it again.
- Fixed: the "Continue" button on a channel page never appeared.
- Fixed: tapping Home again did not scroll to the top.
- Fixed: Back could close a search behind the open player instead of minimising the player.
- Fixed: the mini player covered the last item in Subscriptions and in channel groups.

## 2.0.5
- **Background playback now repairs itself, even after the app is swiped away.** The repair used to live in the player screen, so without it playback ended at the first expired link. It now belongs to the app and its playback service.
- **When a video stops, Youtubly gets new links, then tries other sources, then updates its engine.** It continues at the same second, keeps chapters and subtitles, and shows what it is doing over the video. A frozen connection is noticed after 25 seconds.
- **The playback engine updates itself every six hours, and at once when every source refuses a video.** Settings > App updates shows its state and has an "Update engine now" button.
- **Playlists no longer skip through every video when the connection drops.** They wait for the network, and the next video is prepared before the current one ends.
- **Next and Previous on the notification, watch and headset now move through the playlist.** They used to jump 10 seconds.
- **Clearer player: pause while loading, a LIVE badge, a bigger seek bar, and progress and Next on the mini bar.** Listen-only mode shows the artwork, and its bars rest while paused.
- Fixed: a paused video could start by itself when the connection came back or its links were replaced.
- Fixed: Play and Try again did nothing after a playback error.
- Fixed: "Video restored" could replace a video opened in the meantime.
- Fixed: live streams stopped for good after a long pause; they now rejoin at the live edge.
- Fixed: Home could stop loading more videos after a refresh, or look empty when the first page was already watched.
- Fixed: the offline banner did not appear when the app was opened in flight mode.
- Fixed: a download that loses its connection continues by itself (up to five times) instead of failing.
- Fixed: the SponsorBlock line said "auto-skipped" even with skipping switched off.

## 2.0.4
- **Fixed "No playable stream found for this video".** YouTube now often hands out WebM (VP9/AV1) video links only. The player only accepted MP4 (H.264) video, so it found nothing to play even though the links worked. It now plays any format the phone can decode, with MP4 still first, and keeps a second format ready as a fallback.
- If a source's answer has nothing usable, Youtubly now treats that source as refused and asks the next one (the extractor library, then each client profile), instead of stopping with an error.
- Live streams: the first video segment is checked too, not only the manifest, so links YouTube refuses are skipped before playback.
- When playback still fails, Settings > Diagnostics and the error show what each source gave (for example "video WEBM/av01 x6; audio none"), so the cause is visible at once.
- New tests cover WebM-only answers, phone decoder limits, and answers without audio.

## 2.0.3
- **Fixed "This video isn't available" on children's videos.** YouTube does not give "made for kids" videos to the visionOS client that 2.0.2 used, so they failed while other videos played.
- Youtubly now also has the client that yt-dlp uses for exactly those videos (the iOS producer app profile). It is tried automatically when the first two are refused, and its links are checked before use like the others.
- Normal videos are unchanged and keep the visionOS client, because the new one only offers H.264/AAC.
- Playback and downloads send the same User-Agent that the links were checked with, for every client.
- The daily "Refresh YouTube clients" workflow now keeps this profile up to date as well.

## 2.0.2
- **Playback no longer depends on the browser.** The "Watch in YouTube's own player" page is gone. Videos always play in
  Youtubly's own player with all its features (SponsorBlock, blur, music remover, background audio, downloads...).
- Why videos failed: YouTube now refuses the Android VR and iOS clients that the backup used (they need a proof-of-origin
  token), and the extractor library's latest release (v0.27.1) is answered "This video is not available" for ordinary
  videos. Youtubly now has its own player client for the visionOS app profile, which needs neither a token nor
  JavaScript, and it **fetches the first bytes of the audio and video links before using them**, so a source whose links
  are refused is skipped instead of causing an endless "Reconnecting".
- Two independent sources (the extractor library and the app's own client). If one is refused for a video, the other is
  used automatically; the library is tried again every 20 minutes, so its next update is picked up on its own.
- The profile details live in `youtube-clients.json` in your repository, refreshed daily from yt-dlp and NewPipe by the new
  **Refresh YouTube clients** workflow and downloaded by the app in the background: when YouTube changes a version number,
  it is repaired without a new APK. A live check with a real video runs in that workflow and opens an issue if it fails.
- Fixed: the player forced one User-Agent on every video link, which overrode the per-client one YouTube expects. Downloads
  now send the same headers as the player.
- When the app's own client is used, related videos come from YouTube's watch page and captions from its answer (best effort). Chapters and seek-bar thumbnails need the extractor library and return when it works again.
- Settings > Diagnostics shows "Player source" lines: what each profile was answered, when none worked.

## 1.2.5
- Fixed the endless spinner with "Reconnected" popping up again and again: when YouTube refuses a video's streams from the start, the player used to fetch fresh links forever. It now tries once, then stops and says so.
- When that happens there is a new "Watch in YouTube's own player" button on the error screen. It opens YouTube's mobile page inside the app, which plays the video the way Chrome does (with its ads).

## 1.2.4
- Videos failed with "This video is not available" on every video: YouTube's answer to the newest extractor (NewPipe v0.27.1, still the latest release) changed again. Youtubly now has its own backup: when the extractor fails, it asks YouTube's player directly the way its Android VR and iOS apps do, then plays that. The extractor is still tried first.
- The "not available" message now says when it probably isn't the video's fault.

## 1.2.3
- Fixed "Playback source is outdated": updated the built-in YouTube extractor from NewPipe v0.26.5 to v0.27.1, which has YouTube's newer stream-link handling.
- The app no longer depends on extractor helper functions that newer versions removed, so a future extractor update can't break the build.

## 1.2.2
- Fixed the repeated background crash ("Youtubly is crashing frequently"): the home-screen widgets woke the app every 30 minutes and crashed it while starting. They no longer do; they redraw when playback changes and when you leave the app. Widget loading can no longer crash the app, and no longer builds the player when nothing is playing.
- Each release now also publishes its R8 mapping file, so future crash reports can be read exactly.

## 1.2.1
- New Settings page: 9 clear groups with coloured icons, each showing what it is set to now. Tap a group to slide its options open (one at a time); search opens every matching group.
- Tidied: SponsorBlock's "what gets skipped" only shows when skipping is on; screen, battery and bedtime options sit together; history and hidden videos moved under Privacy; shorter descriptions.

## 1.2.0
- Faster opening: Home shows your last feed instantly (and offline), startup work moved off the main thread, one settings read, bundled startup profiles.
- Smoother scrolling: list thumbnails use card-sized images instead of the largest ones; progress bars no longer redraw every 5 seconds while a video plays.
- Watch history is trimmed to the newest 5000 videos so it stays fast.
- Crash fixes: share sheet taps while loading, audio tracks with missing files, duplicate list entries (search, history, error log), clearer errors when a file can't be opened.

# Youtubly — Phase 11.1 (Convert to MP4)

- Editor shows "This file is WEBM · Convert to MP4" when the open file isn't already MP4 (audio: "Convert to M4A" when it isn't M4A). One tap queues a whole-file conversion (H.264/AAC MP4 or AAC M4A), ignoring any trim, cuts or size settings. The job list shows "Convert to MP4 · 3:20".
- The exporter only enables trim optimization for .mp4 input, so WebM/3GP go straight to a normal export instead of a failed MP4 probe first.
- New: `ConvertRules` and `ExportSpec.isWholeFileConversion` in domain/editor/ExportSpec.kt, plus ConvertRulesTest (40 editor tests pass).
- Acceptance test: download a WebM quality → Saved → long-press → Edit → Convert to MP4 → the MP4 in Download/Youtubly plays in the stock gallery/player.

---

# Youtubly — Phase 11 change manifest (Video editor, part 3: Snapshot, Share-in, Audio)

Compared against Youtubely-phase10-editor-cut-merge-compress.zip. Earlier notes follow below.

## Snapshot
- Editor → "Save frame": saves the exact frame under the playhead (full resolution, MediaMetadataRetriever OPTION_CLOSEST, falling back to the nearest keyframe) as JPG (quality 95) or PNG to **Pictures/Youtubly** via MediaStore. It shows in the gallery; no permission needed.

## Share → Youtubly (videos)
- New intent filter: SEND with `video/*`. Sharing a video from Gallery, Files, WhatsApp… opens it in the Edit tab.
- The shared file is copied into app storage first, because the read grant from the other app ends with our activity, and exports may run later. There is a free-space check before copying, and only the 5 most recent imports are kept.
- Shared YouTube *links* (text) still open the player, as before.
- Routing: MainActivity → EditorInbox (`EditorRequest.ImportShared`) + `DeepLink.OpenEditor` → Edit tab.

## Audio-only downloads
- Saved → long-press → "Edit audio". Trim and "remove a part" work as for video. The player area shows the thumbnail with a headphones badge.
- Output is **.m4a** (AAC) in Download/Youtubly. Resolution, bitrate and snapshot are hidden for audio; merge lists only videos.
- Trim optimization is off for audio (it works from video keyframes, and audio re-encoding is cheap).

## Edge cases
- Specs store `audio=1`; older specs without that line decode as video.
- Output names use the right extension (.mp4 / .m4a) and MIME type.
- A queued export whose imported source was pruned (after 5+ newer shares) fails with "no longer exists" and doesn't crash.

## Files
- New: editor/FrameGrabber.kt, editor/SharedVideoImporter.kt
- Modified: domain/editor/EditorModels.kt (SnapshotFormat, EditorRequest, EditSource.audioOnly), ExportSpec.kt (audioOnly, extension/mime), EditorFormat.kt (snapshot/output names); editor/EditorInbox.kt (requests), MediaStoreSaver.kt (saveExport + saveImage), EditWorker.kt, VideoExporter.kt; presentation/editor/EditorViewModel.kt, EditorScreen.kt; presentation/downloads/DownloadsScreen.kt; presentation/navigation/YoutublyNavHost.kt; core/LinkParser.kt (DeepLink.OpenEditor); MainActivity.kt; AndroidManifest.xml
- Tests: ExportSpecTest.kt (+Phase3SpecTest)

## Checks
- 38 editor unit tests plus the existing 7 LinkParser tests pass. Non-Compose code type-checks against API stubs. Parser check is clean on all touched files, including MainActivity and navigation. The manifest is valid XML.
- Caught during review: the new link branch used `navigateTab` before its declaration (a compile error); fixed by navigating inline.
- No Gradle build in the sandbox.

## Acceptance tests
- Snapshot at 0:42.3 in JPG and in PNG: both appear in the gallery under Pictures/Youtubly and show that exact frame.
- From Google Photos / Files: Share a video → Youtubly → the Edit tab opens with it; trim and export.
- Share a YouTube link as text: still opens the player.
- Long-press an audio-only download → Edit audio → cut a part → a .m4a appears in Download/Youtubly and plays without the removed part.

---

# Youtubly — Phase 10 change manifest (Video editor, part 2: Delete parts, Merge, Compress)

Compared against Youtubely-phase9-editor-trim.zip. The Phase 9 notes follow below, unchanged.

## Delete a part
- In the editor: "Cut from here" marks the playhead, "…to here" marks the end; the part is removed. Several parts can be removed; overlapping ones merge. Each can be restored with ✕. Undo/Redo covers cuts too.
- Removed parts show in red on the timeline. The preview skips them, so it plays exactly what the export will contain.
- Moving a trim handle keeps the cuts, unless that would leave less than 0.5 s (then cuts are dropped).

## Merge
- Edit tab → "Merge" → tap videos in the order they should play (numbered; ↑/↓ reorder) → "Merge N videos".
- Clips of a different size are fitted into the first video's frame (letterboxed). A clip without audio gets silence instead of failing the merge.

## Compress (advanced controls)
- Output panel on single-video edits and merges: resolution (Original / 1080 / 720 / 480 / 360p, never upscales, even dimensions) and video bitrate (Auto, or custom 300 kbps–8 Mbps). Shows an estimated size.
- Compress-only exports are allowed (whole video, new size/bitrate).
- Audio stays AAC at the encoder default: Media3 1.4.0 has no audio bitrate setting (checked in the source).

## How exports run
- Every export is an `ExportSpec` (clips + kept ranges + output settings), stored in the new `edit_jobs.spec` column (DB v7 → v8, `MIGRATION_7_8`). v7 rows without a spec still run as plain trims.
- A plain trim still uses the fast path (mostly copied, no full re-encode). Cuts, merges and compression go through a Transformer Composition and are fully re-encoded, so every cut lands on the exact frame. They take longer.
- The job list shows a summary, e.g. "Merge 3 videos · 12:04 · 720p · 2 Mbps".

## Files
- New: domain/editor/Segments.kt (+ CutRules), domain/editor/ExportSpec.kt (ExportSpec, ClipSpec, OutputSettings, ExportSpecCodec, OutputMath); tests SegmentsTest.kt, ExportSpecTest.kt
- Renamed: editor/TrimExporter.kt → editor/VideoExporter.kt (now runs any ExportSpec)
- Modified: domain/editor/EditorModels.kt (EditState.cuts/keep, EditSource size, EditJob.summary), EditorFormat.kt (bitrate/size; digits and file names pinned to Locale.US so Arabic-locale phones get ASCII names), EditJobEntity.kt, YoutublyDatabase.kt, DatabaseModule.kt, EditRepository.kt (`enqueue(spec)`), EditWorker.kt, presentation/editor/EditorViewModel.kt, EditorScreen.kt, TrimTimeline.kt

## Checks
- 35 JVM unit tests pass (-Werror). The migration column set is checked against the entity (16/16).
- Non-Compose code type-checks against API stubs. Media3 signatures (Composition, EditedMediaItemSequence, Effects, Presentation, DefaultEncoderFactory, VideoEncoderSettings) are copied from the 1.4.0 source.
- Compose screens: parser-level check only. No Gradle build in the sandbox.

## Acceptance tests
- Cut 2 parts from a video: the preview skips them, and the export has exactly those parts missing (check timestamps on either side of each cut).
- Merge 3 videos of different resolutions: they play in the chosen order, all in the first video's frame.
- Compress a 720p video to 480p at 1 Mbps: the output is 480p and roughly the estimated size.
- Upgrade over Phase 9 with finished/failed jobs in the list: they're still there, and Retry on an old job works.

---

# Youtubly — Phase 9 change manifest (Video editor, part 1: Trim)

Compared against Youtubely-phase8.zip. build/.gradle excluded; CHANGES.md replaced.

## Engine
- **Media3 Transformer 1.4.0** (+ media3-effect), same version as the player. FFmpeg-kit was retired in 2025 and its artifacts pulled, so it is not used.
- Output is always MP4 (H.264 + AAC). H.264/AAC MP4 sources use Transformer's trim optimization: only the frames before the first keyframe after the cut are re-encoded, the rest is copied (frame-accurate and fast). Verified in the 1.4.0 source that forcing H.264 output does not disable this when the input is already H.264. WebM sources are transcoded.

## Edit tab
- New 5th tab "Edit" (route `edit`). Floating bar pills are slimmer when there are more than 4 tabs, so it fits 360 dp phones.
- Saved → long-press a video → Edit / Delete menu. Edit is disabled for audio-only and unfinished downloads.
- Videos reach the tab through `EditorInbox` (a hand-off object, not a route argument), so the tab keeps normal tab save/restore.
- Editor: preview player (separate ExoPlayer; takes audio focus, so the main player pauses when a preview plays), which only plays the selection. Thumbnail strip with drag handles (horizontal drags only, so the page still scrolls), tap to seek, ±0.1 s nudges, "Set here" (handle to playhead), Undo/Redo/Reset. Minimum clip 0.5 s; videos under 1 s can't be edited.
- Timeline frames: memory LRU + JPEG disk cache keyed by path/size/mtime (last 20 videos).

## Export queue
- `edit_jobs` table (DB v6 → v7, `MIGRATION_6_7`, SQL checked column-by-column against the entity).
- `EditWorker` (Hilt CoroutineWorker) drains the queue oldest-first, one export at a time. Each enqueue appends one drain to a unique chain (`APPEND_OR_REPLACE`); workers always return success, so one failed export never cancels the rest.
- Keeps running after the app is closed. A job interrupted by a process kill is re-queued on the next run; queued work is also re-kicked on app start.
- Cancel works for queued and running jobs (a running export stops within ~0.5 s). Retry for failed/cancelled. Free-space check before starting.
- Saved via MediaStore to **Download/Youtubly** (no storage permission; IS_PENDING until fully written). Completion notification if notifications are allowed. Open / Share from the job list. Removing a job from the list does not delete the file.

## Files
- New:
  - domain/editor/EditorModels.kt, TrimRules.kt, EditHistory.kt, EditorFormat.kt (plain Kotlin)
  - data/local/entity/EditJobEntity.kt, data/local/dao/EditJobDao.kt
  - data/repository/EditRepository.kt
  - editor/EditWorker.kt, TrimExporter.kt, MediaStoreSaver.kt, FrameStripCache.kt, EditorInbox.kt
  - presentation/editor/EditorViewModel.kt, EditorScreen.kt, TrimTimeline.kt
  - test: domain/editor/TrimRulesTest.kt, EditHistoryTest.kt, EditorFormatTest.kt
- Modified:
  - app/build.gradle.kts — media3-transformer, media3-effect
  - core/Constants.kt — editor channel + output folder
  - data/local/YoutublyDatabase.kt, di/DatabaseModule.kt — v7 + migration + DAO
  - YoutublyApplication.kt — "Video editor" notification channel, resume queued exports
  - presentation/navigation/Screen.kt, YoutublyNavHost.kt, FloatingNavBar.kt — Edit tab
  - presentation/downloads/DownloadsScreen.kt, DownloadsViewModel.kt — long-press menu

## Checks
- 22 JVM unit tests for the editor logic pass (Kotlin 1.9.24, -Werror).
- Worker, exporter, repository, DAO, saver, frame cache and ViewModel type-check against API stubs. Media3 signatures were taken from the 1.4.0 source.
- Compose screens: parser-level check only. No Gradle build in the sandbox (Google Maven unreachable) — build and test on a device.

## Acceptance tests
- Saved → long-press a finished video → Edit → the Edit tab opens with the video and a thumbnail strip.
- Drag both handles, nudge, Set here, Undo/Redo. Play: the preview stops at the end handle.
- Export a 20 s clip from an MP4 download: it finishes in seconds and appears in Files → Download/Youtubly; Open and Share work.
- Queue 3 exports, swipe the app away: all 3 finish. Force-stop mid-export, reopen: the job restarts.
- Cancel a running export: it stops and no file is left in Download/Youtubly.
- Upgrade over Phase 8 with existing downloads/history/playlists: everything is kept.
