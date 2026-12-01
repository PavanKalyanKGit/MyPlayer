package com.movora.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Rational
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object PipState {
    var active by mutableStateOf(false)
}

private data class Hud(val icon: ImageVector, val text: String, val progress: Float? = null)
private data class TrackOpt(val label: String, val group: Tracks.Group, val index: Int, val selected: Boolean)
private enum class PlayerDialog { Speed, Audio, Subs, Timer, Info }

private val SPEEDS = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f, 4f)
private val TIMER_MINUTES = listOf(0, 15, 30, 45, 60, 90)
private val RESIZE_MODES = listOf(0 to "Fit", 3 to "Stretch", 4 to "Crop")   // RESIZE_MODE_FIT / FILL / ZOOM

private fun trackOptions(tracks: Tracks, type: Int): List<TrackOpt> {
    val out = ArrayList<TrackOpt>()
    var n = 1
    tracks.groups.filter { it.type == type }.forEach { g ->
        for (i in 0 until g.length) {
            if (!g.isTrackSupported(i)) continue
            val f = g.getTrackFormat(i)
            val lang = f.language
            var label = f.label
                ?: if (lang != null && lang != "und") Locale.forLanguageTag(lang).displayLanguage else "Track $n"
            if (type == C.TRACK_TYPE_AUDIO && f.channelCount > 0) label += "  ·  ${f.channelCount}ch"
            out += TrackOpt(label, g, i, g.isTrackSelected(i))
            n++
        }
    }
    return out
}

private fun friendlyError(e: PlaybackException): String = when (e.errorCode) {
    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
        "This file is unavailable. It may have been moved, deleted, or the SD card was removed."
    PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
        "My Player doesn't have permission to open this file."
    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ->
        "This video format or codec isn't supported on your device."
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ->
        "This video file looks corrupted and can't be played."
    else -> "Playback error (${e.errorCodeName})."
}

private fun systemBrightness(ctx: Context): Float = try {
    Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
} catch (e: Exception) {
    0.5f
}

@Composable
fun PlayerScreen(
    video: VideoItem, vm: AppViewModel,
    hasPrev: Boolean, hasNext: Boolean,
    onPrev: () -> Unit, onNext: () -> Unit, onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember { context.findActivity() }
    val settings = vm.settings
    val accent = MaterialTheme.colorScheme.primary
    val pip = PipState.active

    val exo = remember {
        val factory = DefaultRenderersFactory(context).setEnableDecoderFallback(true)
        ExoPlayer.Builder(context, factory)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build().apply {
                setMediaItem(MediaItem.fromUri(video.uri))
                playbackParameters = PlaybackParameters(settings.defaultSpeed)
                val resumeAt = vm.resumePosition(video)
                if (resumeAt > 0) seekTo(resumeAt)
                prepare()
                playWhenReady = true
            }
    }

    var isPlaying by remember { mutableStateOf(true) }
    var buffering by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var error by remember { mutableStateOf<String?>(null) }
    var tracks by remember { mutableStateOf(Tracks.EMPTY) }
    var speed by remember { mutableFloatStateOf(settings.defaultSpeed) }
    var controls by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    var locked by remember { mutableStateOf(false) }
    var resizeIdx by remember { mutableIntStateOf(0) }
    var scale by remember { mutableFloatStateOf(1f) }
    var orient by remember { mutableIntStateOf(0) }
    var subsOff by remember { mutableStateOf(false) }
    var sleepEnd by remember { mutableLongStateOf(0L) }
    var boosting by remember { mutableStateOf(false) }
    var prevSpeed by remember { mutableFloatStateOf(1f) }
    var pinching by remember { mutableStateOf(false) }
    var seekPreview by remember { mutableStateOf<Long?>(null) }
    var hud by remember { mutableStateOf<Hud?>(null) }
    var hudStamp by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableIntStateOf(0) }
    var feedbackStamp by remember { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf<PlayerDialog?>(null) }
    var sizeApplied by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }

    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volF by remember { mutableFloatStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()) }
    var brightness by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: systemBrightness(context)
        )
    }

    fun showHud(icon: ImageVector, text: String, progress: Float? = null) {
        hud = Hud(icon, text, progress); hudStamp++
    }

    fun seekBy(delta: Long) {
        val max = if (duration > 0) duration else Long.MAX_VALUE
        exo.seekTo((exo.currentPosition + delta).coerceIn(0L, max))
    }

    fun togglePlay() {
        if (exo.isPlaying) exo.pause() else exo.play()
    }

    fun applyBrightness(v: Float) {
        activity?.window?.let { w ->
            val lp = w.attributes
            lp.screenBrightness = v
            w.attributes = lp
        }
    }

    fun enterPip() {
        val a = activity ?: return
        if (Build.VERSION.SDK_INT >= 26 && a.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            val vs = exo.videoSize
            val r = if (vs.width > 0 && vs.height > 0) vs.width.toFloat() / vs.height else 16f / 9f
            val clamped = r.coerceIn(0.42f, 2.39f)
            try {
                a.enterPictureInPictureMode(
                    PictureInPictureParams.Builder().setAspectRatio(Rational((clamped * 1000).toInt(), 1000)).build()
                )
            } catch (e: Exception) {
                showHud(Icons.Default.PictureInPictureAlt, "PiP unavailable")
            }
        }
    }

    fun cycleOrientation() {
        val a = activity ?: return
        orient = (orient + 1) % 3
        a.requestedOrientation = when (orient) {
            1 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            2 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        showHud(Icons.Default.ScreenRotation, listOf("Auto rotate", "Landscape", "Portrait")[orient])
    }

    fun selectTrack(opt: TrackOpt, type: Int) {
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(type, false)
            .setOverrideForType(TrackSelectionOverride(opt.group.mediaTrackGroup, opt.index))
            .build()
    }

    fun loadSubtitle(uri: Uri) {
        val name = queryDisplayName(context, uri) ?: uri.lastPathSegment ?: ""
        val mime = when (name.substringAfterLast('.', "").lowercase()) {
            "vtt" -> MimeTypes.TEXT_VTT
            "ass", "ssa" -> MimeTypes.TEXT_SSA
            "ttml", "xml", "dfxp" -> MimeTypes.APPLICATION_TTML
            else -> MimeTypes.APPLICATION_SUBRIP
        }
        val cfg = MediaItem.SubtitleConfiguration.Builder(uri)
            .setMimeType(mime).setLanguage("und").setLabel(name.ifEmpty { "External" })
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()
        val pos = exo.currentPosition
        val play = exo.playWhenReady
        exo.setMediaItem(MediaItem.Builder().setUri(video.uri).setSubtitleConfigurations(listOf(cfg)).build(), pos)
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).build()
        subsOff = false
        exo.prepare()
        exo.playWhenReady = play
        showHud(Icons.Default.Subtitles, "Subtitle loaded")
    }

    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) loadSubtitle(uri)
    }

    // ---- player listener + cleanup ----
    DisposableEffect(exo) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlayingNow: Boolean) { isPlaying = isPlayingNow }
            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY && exo.duration != C.TIME_UNSET) duration = exo.duration
                if (state == Player.STATE_ENDED) {
                    vm.saveProgress(video, duration, duration)
                    if (hasNext) onNext() else controls = true
                }
            }
            override fun onPlayerError(e: PlaybackException) { error = friendlyError(e) }
            override fun onTracksChanged(t: Tracks) { tracks = t }
            override fun onPlaybackParametersChanged(p: PlaybackParameters) { speed = p.speed }
            override fun onVideoSizeChanged(vs: VideoSize) {
                if (!sizeApplied && vs.width > 0) {
                    sizeApplied = true
                    if (vs.width > vs.height) {
                        orient = 1
                        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    }
                }
            }
        }
        exo.addListener(listener)
        onDispose {
            exo.removeListener(listener)
            val dur = if (exo.duration != C.TIME_UNSET) exo.duration else duration
            vm.saveProgress(video, exo.currentPosition, dur)
            exo.release()
        }
    }

    // ---- immersive window ----
    DisposableEffect(Unit) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (window != null && controller != null) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (Build.VERSION.SDK_INT >= 28) {
                val lp = window.attributes
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                window.attributes = lp
            }
        }
        onDispose {
            if (window != null) {
                controller?.show(WindowInsetsCompat.Type.systemBars())
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val lp = window.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                if (Build.VERSION.SDK_INT >= 28) {
                    lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
                }
                window.attributes = lp
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // pause when leaving the app (but not for Picture-in-Picture)
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (!PipState.active) exo.pause()
        val dur = if (exo.duration != C.TIME_UNSET) exo.duration else duration
        vm.saveProgress(video, exo.currentPosition, dur)
    }

    // position polling + periodic progress save
    LaunchedEffect(exo) {
        var tick = 0
        while (true) {
            position = exo.currentPosition
            if (exo.duration != C.TIME_UNSET) duration = exo.duration
            tick++
            if (tick % 10 == 0 && duration > 0) vm.saveProgress(video, position, duration)
            delay(500)
        }
    }

    // auto-hide controls
    LaunchedEffect(controls, isPlaying, interaction, dialog) {
        if (controls && isPlaying && dialog == null) {
            delay(settings.autoHideSec * 1000L)
            controls = false
        }
    }
    LaunchedEffect(hudStamp) { delay(800); hud = null }
    LaunchedEffect(feedbackStamp) { delay(550); feedback = 0 }

    // sleep timer
    LaunchedEffect(sleepEnd) {
        if (sleepEnd > 0L) {
            delay((sleepEnd - System.currentTimeMillis()).coerceAtLeast(0L))
            exo.pause()
            sleepEnd = 0L
            showHud(Icons.Default.Timer, "Sleep timer: paused")
        }
    }

    // ================================================================== UI
    Box(Modifier.fillMaxSize().background(Color.Black)) {

        // video surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    keepScreenOn = true
                    this.player = exo
                }
            },
            update = { pv ->
                pv.resizeMode = RESIZE_MODES[resizeIdx].first
                pv.subtitleView?.apply {
                    setFractionalTextSize(0.0533f * settings.subtitleScale)
                    setBottomPaddingFraction(settings.subtitleBottom)
                    setStyle(
                        CaptionStyleCompat(
                            SUBTITLE_COLORS[settings.subtitleColor.coerceIn(0, SUBTITLE_COLORS.size - 1)].second,
                            android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT,
                            CaptionStyleCompat.EDGE_TYPE_OUTLINE, android.graphics.Color.BLACK, null
                        )
                    )
                }
            },
            modifier = Modifier.fillMaxSize().graphicsLayer(scaleX = scale, scaleY = scale)
        )

        // gesture layer (sits under the control overlays)
        Box(
            Modifier.fillMaxSize()
                // pinch to zoom (observes, never consumes)
                .pointerInput(settings.gPinch, locked) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.size >= 2) {
                                pinching = true
                                if (settings.gPinch && !locked) {
                                    val z = event.calculateZoom()
                                    if (z != 1f) {
                                        scale = (scale * z).coerceIn(1f, 5f)
                                        showHud(Icons.Default.AspectRatio, "${(scale * 100).roundToInt()}%")
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                        pinching = false
                    }
                }
                // taps, double taps, long press
                .pointerInput(locked, settings.gDoubleTap, settings.gLongPress) {
                    detectTapGestures(
                        onTap = { controls = !controls; interaction++ },
                        onDoubleTap = { o ->
                            if (!locked) {
                                if (settings.gDoubleTap) {
                                    if (o.x < size.width / 2f) { seekBy(-10_000); feedback = -1 }
                                    else { seekBy(10_000); feedback = 1 }
                                    feedbackStamp++
                                } else togglePlay()
                            }
                        },
                        onLongPress = {
                            if (!locked && settings.gLongPress) {
                                boosting = true
                                prevSpeed = exo.playbackParameters.speed
                                exo.setPlaybackSpeed(2f)
                            }
                        },
                        onPress = {
                            tryAwaitRelease()
                            if (boosting) {
                                boosting = false
                                exo.setPlaybackSpeed(prevSpeed)
                            }
                        }
                    )
                }
                // swipe: seek / brightness / volume
                .pointerInput(locked, settings.gSeek, settings.gBrightness, settings.gVolume) {
                    if (locked) return@pointerInput
                    var axis = 0
                    var startX = 0f
                    var accX = 0f
                    var accY = 0f
                    var startPos = 0L
                    var target = 0L
                    detectDragGestures(
                        onDragStart = { o ->
                            axis = 0; startX = o.x; accX = 0f; accY = 0f
                            startPos = exo.currentPosition; target = startPos
                        },
                        onDragEnd = {
                            if (axis == 1 && seekPreview != null) exo.seekTo(target)
                            seekPreview = null; axis = 0
                        },
                        onDragCancel = { seekPreview = null; axis = 0 },
                        onDrag = { _, d ->
                            if (!pinching) {
                                accX += d.x; accY += d.y
                                if (axis == 0 && (abs(accX) > 30f || abs(accY) > 30f)) {
                                    axis = if (abs(accX) > abs(accY)) 1 else 2
                                }
                                if (axis == 1 && settings.gSeek && duration > 0) {
                                    target = (startPos + accX / size.width * 120_000f).toLong().coerceIn(0L, duration)
                                    seekPreview = target
                                    val delta = target - startPos
                                    val sign = if (delta >= 0) "+" else "-"
                                    showHud(
                                        if (delta >= 0) Icons.Default.FastForward else Icons.Default.FastRewind,
                                        "${formatDuration(target)}  ($sign${formatDuration(abs(delta))})"
                                    )
                                } else if (axis == 2) {
                                    val frac = -d.y / size.height
                                    if (startX < size.width / 2f) {
                                        if (settings.gBrightness) {
                                            brightness = (brightness + frac * 1.4f).coerceIn(0.02f, 1f)
                                            applyBrightness(brightness)
                                            showHud(Icons.Default.BrightnessMedium, "${(brightness * 100).roundToInt()}%", brightness)
                                        }
                                    } else if (settings.gVolume) {
                                        volF = (volF + frac * maxVol * 1.4f).coerceIn(0f, maxVol.toFloat())
                                        try {
                                            audio.setStreamVolume(AudioManager.STREAM_MUSIC, volF.roundToInt(), 0)
                                        } catch (e: SecurityException) { /* ignore */ }
                                        showHud(Icons.Default.VolumeUp, "${(volF / maxVol * 100).roundToInt()}%", volF / maxVol)
                                    }
                                }
                            }
                        }
                    )
                }
        )

        if (!pip) {
            // double-tap feedback
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    if (feedback == -1) FeedbackPill(Icons.Default.FastRewind, "10 s")
                }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    if (feedback == 1) FeedbackPill(Icons.Default.FastForward, "10 s")
                }
            }

            // HUD (brightness / volume / seek / zoom)
            hud?.let { h ->
                Column(
                    Modifier.align(Alignment.TopCenter).padding(top = 72.dp)
                        .clip(RoundedCornerShape(16.dp)).background(Color(0xCC1B1D21))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(h.icon, null, tint = accent)
                        Spacer(Modifier.width(10.dp))
                        Text(h.text, color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                    if (h.progress != null) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { h.progress }, color = accent, trackColor = Color(0x44FFFFFF),
                            modifier = Modifier.width(140.dp).height(4.dp)
                        )
                    }
                }
            }

            if (boosting) {
                Text(
                    "2× speed", color = Color.White, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 24.dp)
                        .clip(RoundedCornerShape(50)).background(Color(0xCC1B1D21))
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            if (buffering && error == null) {
                CircularProgressIndicator(color = accent, modifier = Modifier.align(Alignment.Center))
            }

            // error state
            error?.let { msg ->
                Column(
                    Modifier.align(Alignment.Center).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(msg, color = Color.White, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onClose) { Text("Go back") }
                }
            }

            // locked: only an unlock button
            if (locked && controls) {
                IconButton(
                    onClick = { locked = false; controls = true; interaction++ },
                    modifier = Modifier.align(Alignment.CenterStart).padding(24.dp)
                        .clip(CircleShape).background(Color(0xCC1B1D21))
                ) { Icon(Icons.Default.Lock, "Unlock controls", tint = accent) }
            }

            // main controls
            AnimatedVisibility(
                visible = controls && !locked && error == null,
                enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()
            ) {
                Box(Modifier.fillMaxSize()) {
                    Box(
                        Modifier.align(Alignment.TopCenter).fillMaxWidth().height(110.dp)
                            .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
                    )
                    Box(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(190.dp)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD000000))))
                    )

                    // top bar
                    Row(
                        Modifier.align(Alignment.TopCenter).fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White) }
                        Text(
                            video.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { dialog = PlayerDialog.Info }) { Icon(Icons.Default.Info, "Video info", tint = Color.White) }
                        IconButton(onClick = { enterPip() }) { Icon(Icons.Default.PictureInPictureAlt, "Picture in picture", tint = Color.White) }
                    }

                    // centre transport
                    Row(
                        Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        IconButton(onClick = onPrev, enabled = hasPrev) {
                            Icon(Icons.Default.SkipPrevious, "Previous video", tint = if (hasPrev) Color.White else Color(0x55FFFFFF), modifier = Modifier.size(32.dp))
                        }
                        IconButton(onClick = { seekBy(-10_000); interaction++ }) {
                            Icon(Icons.Default.Replay10, "Rewind 10 seconds", tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                        IconButton(
                            onClick = { togglePlay(); interaction++ },
                            modifier = Modifier.size(68.dp).clip(CircleShape).background(accent)
                        ) {
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                if (isPlaying) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(38.dp)
                            )
                        }
                        IconButton(onClick = { seekBy(10_000); interaction++ }) {
                            Icon(Icons.Default.Forward10, "Forward 10 seconds", tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                        IconButton(onClick = onNext, enabled = hasNext) {
                            Icon(Icons.Default.SkipNext, "Next video", tint = if (hasNext) Color.White else Color(0x55FFFFFF), modifier = Modifier.size(32.dp))
                        }
                    }

                    // bottom: seek bar + tool row
                    Column(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val shownPos = if (dragging) (dragValue * duration).toLong() else position
                            Text(formatDuration(shownPos), color = Color.White, fontSize = 12.sp)
                            Slider(
                                value = if (dragging) dragValue else if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
                                onValueChange = { dragging = true; dragValue = it; interaction++ },
                                onValueChangeFinished = {
                                    if (duration > 0) exo.seekTo((dragValue * duration).toLong())
                                    dragging = false
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = Color(0x55FFFFFF)
                                ),
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                            )
                            Text(formatDuration(duration), color = Color.White, fontSize = 12.sp)
                        }
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                        ) {
                            ToolButton(Icons.Default.LockOpen, "Lock controls") { locked = true; controls = false }
                            ToolButton(Icons.Default.AspectRatio, "Aspect ratio: ${RESIZE_MODES[resizeIdx].second}") {
                                resizeIdx = (resizeIdx + 1) % RESIZE_MODES.size
                                if (resizeIdx == 0) scale = 1f
                                showHud(Icons.Default.AspectRatio, RESIZE_MODES[resizeIdx].second)
                            }
                            TextButton(onClick = { dialog = PlayerDialog.Speed; interaction++ }) {
                                Text(formatSpeed(speed), color = if (speed != 1f) accent else Color.White, fontWeight = FontWeight.Bold)
                            }
                            ToolButton(Icons.Default.Subtitles, "Subtitles", if (!subsOff && trackOptions(tracks, C.TRACK_TYPE_TEXT).any { it.selected }) accent else Color.White) { dialog = PlayerDialog.Subs }
                            ToolButton(Icons.Default.Audiotrack, "Audio track") {
                                if (trackOptions(tracks, C.TRACK_TYPE_AUDIO).isEmpty()) showHud(Icons.Default.Audiotrack, "No audio tracks")
                                else dialog = PlayerDialog.Audio
                            }
                            ToolButton(Icons.Default.Timer, "Sleep timer", if (sleepEnd > 0) accent else Color.White) { dialog = PlayerDialog.Timer }
                            ToolButton(Icons.Default.ScreenRotation, "Screen rotation") { cycleOrientation() }
                        }
                    }
                }
            }
        }
    }

    // ---- dialogs ----
    when (dialog) {
        PlayerDialog.Speed -> {
            val sel = SPEEDS.indexOfFirst { abs(it - speed) < 0.01f }
            ChoiceDialog("Playback speed", SPEEDS.map { formatSpeed(it) }, sel,
                onSelect = { exo.setPlaybackSpeed(SPEEDS[it]); dialog = null }, onDismiss = { dialog = null })
        }
        PlayerDialog.Audio -> {
            val opts = trackOptions(tracks, C.TRACK_TYPE_AUDIO)
            ChoiceDialog("Audio track", opts.map { it.label }, opts.indexOfFirst { it.selected },
                onSelect = { selectTrack(opts[it], C.TRACK_TYPE_AUDIO); dialog = null }, onDismiss = { dialog = null })
        }
        PlayerDialog.Subs -> {
            val opts = trackOptions(tracks, C.TRACK_TYPE_TEXT)
            val labels = listOf("Off") + opts.map { it.label } + listOf("Load subtitle file…")
            val sel = if (subsOff) 0 else opts.indexOfFirst { it.selected }.let { if (it >= 0) it + 1 else 0 }
            ChoiceDialog("Subtitles", labels, sel, onSelect = { i ->
                when {
                    i == 0 -> {
                        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
                        subsOff = true
                    }
                    i == labels.size - 1 -> subtitlePicker.launch(arrayOf("*/*"))
                    else -> { selectTrack(opts[i - 1], C.TRACK_TYPE_TEXT); subsOff = false }
                }
                dialog = null
            }, onDismiss = { dialog = null })
        }
        PlayerDialog.Timer -> {
            val labels = TIMER_MINUTES.map { if (it == 0) "Off" else "$it minutes" }
            ChoiceDialog("Sleep timer", labels, if (sleepEnd > 0) -1 else 0, onSelect = { i ->
                val m = TIMER_MINUTES[i]
                sleepEnd = if (m == 0) 0L else System.currentTimeMillis() + m * 60_000L
                if (m > 0) showHud(Icons.Default.Timer, "Pausing in $m min")
                dialog = null
            }, onDismiss = { dialog = null })
        }
        PlayerDialog.Info -> VideoInfoDialog(video) { dialog = null }
        null -> {}
    }
}

@Composable
private fun ToolButton(icon: ImageVector, description: String, tint: Color = Color.White, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, description, tint = tint) }
}

@Composable
private fun FeedbackPill(icon: ImageVector, text: String) {
    Column(
        Modifier.clip(CircleShape).background(Color(0x66000000)).padding(horizontal = 22.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(30.dp))
        Text(text, color = Color.White, fontSize = 12.sp)
    }
}
