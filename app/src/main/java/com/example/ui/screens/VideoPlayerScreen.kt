package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.findActivity
import com.example.data.resolveDownloadOptions
import com.example.data.resolvePlaybackSource
import com.example.ui.components.BunnyStreamController
import com.example.ui.components.BunnyStreamWebPlayer
import com.example.ui.components.FlixoraFullscreenControlsOverlay
import com.example.ui.components.FlixoraGradientButton
import com.example.ui.components.FlixoraPlayerControlDeck
import com.example.ui.components.FlixoraPlayerOptionsSheet
import com.example.ui.components.PlayerControlState
import com.example.ui.theme.FlixoraBg
import com.example.ui.theme.FlixoraBorder
import com.example.ui.theme.FlixoraCyan
import com.example.ui.theme.FlixoraCyanLight
import com.example.ui.theme.FlixoraError
import com.example.ui.theme.FlixoraPurple
import com.example.ui.theme.FlixoraSurface
import com.example.ui.theme.FlixoraTextPrimary
import com.example.ui.theme.FlixoraTextSecondary
import com.example.viewmodel.ActivePlayback
import com.example.viewmodel.FlixoraViewModel
import kotlinx.coroutines.delay

private enum class PlayerMode {
    NATIVE_EXO,
    WEB_PLAYER
}

private enum class GestureFeedback {
    PLAY,
    PAUSE,
    REWIND_10,
    FORWARD_10
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    playback: ActivePlayback,
    viewModel: FlixoraViewModel,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val resolved = remember(playback.streamUrl) { resolvePlaybackSource(playback.streamUrl) }
    val isValidHttp = remember(playback.streamUrl) {
        val u = playback.streamUrl.trim()
        u.startsWith("https://", true) || u.startsWith("http://", true)
    }

    var playerMode by remember(playback.streamUrl) {
        mutableStateOf(if (resolved.preferWebPlayer) PlayerMode.WEB_PLAYER else PlayerMode.NATIVE_EXO)
    }
    var statusNote by remember(playback.streamUrl) { mutableStateOf<String?>(null) }
    var isBuffering by remember { mutableStateOf(true) }
    var fatalError by remember(playback.streamUrl) { mutableStateOf<String?>(null) }
    var isFullscreen by remember { mutableStateOf(false) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showVolumeSlider by remember { mutableStateOf(false) }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var showFullscreenControls by remember { mutableStateOf(false) }
    var fullscreenInteractionTick by remember { mutableIntStateOf(0) }
    var gestureFeedback by remember { mutableStateOf<GestureFeedback?>(null) }
    var gestureTick by remember { mutableIntStateOf(0) }
    var videoWidthPx by remember { mutableIntStateOf(1) }
    var bunnyReloadToken by remember { mutableIntStateOf(0) }
    var lastNonZeroVolume by remember { mutableIntStateOf(100) }

    val bunnyController = remember(playback.streamUrl) { BunnyStreamController() }
    var controlState by remember(playback.streamUrl) {
        mutableStateOf(
            PlayerControlState(
                isReady = false,
                isPlaying = false,
                isBuffering = true,
                currentTimeSec = (playback.startPositionMs / 1000.0).coerceAtLeast(0.0)
            )
        )
    }

    val useBunnyCustomControls = playerMode == PlayerMode.WEB_PLAYER && resolved.isBunnyStream
    val usesCustomControlDeck = useBunnyCustomControls || playerMode == PlayerMode.NATIVE_EXO

    val downloadOptions = remember(playback.downloadUrl, playback.downloadLinks) {
        resolveDownloadOptions(playback.downloadUrl, playback.downloadLinks)
    }

    if (showQualityDialog && downloadOptions.isNotEmpty()) {
        val displayLabel = "${playback.title} ${playback.episodeLabel}".trim()
        SelectDownloadQualityDialog(
            title = displayLabel,
            options = downloadOptions,
            onSelect = { option ->
                showQualityDialog = false
                val key = if (playback.episodeId.isNotBlank()) "episode_${playback.episodeId}" else "movie_${playback.contentId}"
                viewModel.startDownload(context, key, option.url, "${displayLabel}_${option.quality}")
            },
            onDismiss = { showQualityDialog = false }
        )
    }

    val inImmersiveFullscreen = isFullscreen || customFullscreenView != null

    val exitFullscreen: () -> Unit = {
        customViewCallback?.onCustomViewHidden()
        customFullscreenView = null
        customViewCallback = null
        showFullscreenControls = false
        isFullscreen = false
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    val closePlayer: () -> Unit = {
        exitFullscreen()
        activity?.setSystemBarsHidden(false)
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onClose()
    }

    // Keep system bars, cutout mode, and landscape lock synced with fullscreen state
    LaunchedEffect(inImmersiveFullscreen, activity) {
        activity?.setSystemBarsHidden(inImmersiveFullscreen)
        if (inImmersiveFullscreen) {
            showFullscreenControls = false
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    // Auto-hide fullscreen controls after 3.5s while video is playing
    LaunchedEffect(inImmersiveFullscreen, showFullscreenControls, fullscreenInteractionTick, controlState.isPlaying) {
        if (inImmersiveFullscreen && showFullscreenControls && controlState.isPlaying) {
            delay(3500L)
            showFullscreenControls = false
        }
    }

    // Clear tap/double-tap feedback indicator smoothly
    LaunchedEffect(gestureTick) {
        if (gestureFeedback != null) {
            delay(650L)
            gestureFeedback = null
        }
    }

    // Native Media3 ExoPlayer with cross-protocol redirect support
    val exoPlayer = remember(resolved.directStreamUrl, playerMode) {
        if (!isValidHttp || playerMode != PlayerMode.NATIVE_EXO) null
        else {
            val httpFactory = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setUserAgent("Mozilla/5.0 (Android 14; Mobile) FlixoraPlayer/1.0")
            ExoPlayer.Builder(context)
                .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
                .setSeekBackIncrementMs(10_000L)
                .setSeekForwardIncrementMs(10_000L)
                .build().apply {
                    setMediaItem(MediaItem.fromUri(resolved.directStreamUrl))
                    if (playback.startPositionMs > 0L) seekTo(playback.startPositionMs)
                    playWhenReady = true
                    prepare()
                }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                val buffering = state == Player.STATE_BUFFERING
                isBuffering = buffering
                val ready = state == Player.STATE_READY || state == Player.STATE_ENDED
                val dur = exoPlayer?.duration?.takeIf { it > 0L }?.div(1000.0) ?: 0.0
                val pos = exoPlayer?.currentPosition?.coerceAtLeast(0L)?.div(1000.0) ?: 0.0
                controlState = controlState.copy(
                    isReady = ready,
                    isBuffering = buffering,
                    currentTimeSec = pos,
                    durationSec = if (dur > 0.0) dur else controlState.durationSec,
                    isPlaying = exoPlayer?.isPlaying ?: false
                )
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                controlState = controlState.copy(isPlaying = isPlaying)
            }

            override fun onPlayerError(error: PlaybackException) {
                // Automatically switch to the in-app WebView player when a link isn't a raw container stream
                isBuffering = false
                statusNote = "Switched to in-app Web Player for this link."
                playerMode = PlayerMode.WEB_PLAYER
            }
        }
        exoPlayer?.addListener(listener)
        onDispose {
            exoPlayer?.let { p ->
                val pos = p.currentPosition
                val dur = p.duration
                if (dur > 0L && pos > 1000L) {
                    viewModel.savePlaybackProgress(playback, pos, dur)
                }
                p.removeListener(listener)
                p.release()
            }
        }
    }

    // Keep ExoPlayer progress & volume synced into the shared Flixora control state
    LaunchedEffect(exoPlayer) {
        while (exoPlayer != null) {
            val durMs = exoPlayer.duration
            val posMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            controlState = controlState.copy(
                currentTimeSec = posMs / 1000.0,
                durationSec = if (durMs > 0L) durMs / 1000.0 else controlState.durationSec,
                bufferedPercent = exoPlayer.bufferedPercentage.toFloat().coerceIn(0f, 100f),
                isPlaying = exoPlayer.isPlaying,
                isReady = exoPlayer.playbackState == Player.STATE_READY || exoPlayer.playbackState == Player.STATE_ENDED,
                isBuffering = exoPlayer.playbackState == Player.STATE_BUFFERING
            )
            delay(400L)
        }
    }

    // Periodically persist watch progress for Continue Watching (ExoPlayer + Bunny Stream)
    LaunchedEffect(exoPlayer) {
        while (exoPlayer != null) {
            delay(15_000L)
            if (exoPlayer.isPlaying && exoPlayer.duration > 0L) {
                viewModel.savePlaybackProgress(playback, exoPlayer.currentPosition, exoPlayer.duration)
            }
        }
    }

    val latestControlState by rememberUpdatedState(controlState)
    LaunchedEffect(useBunnyCustomControls) {
        while (useBunnyCustomControls) {
            delay(15_000L)
            val s = latestControlState
            if (s.isPlaying && s.durationSec > 0.0 && s.currentTimeSec > 1.0) {
                viewModel.savePlaybackProgress(
                    playback = playback,
                    positionMs = (s.currentTimeSec * 1000.0).toLong(),
                    durationMs = (s.durationSec * 1000.0).toLong()
                )
            }
        }
    }

    DisposableEffect(useBunnyCustomControls, playback.contentId) {
        onDispose {
            if (useBunnyCustomControls) {
                val s = latestControlState
                if (s.durationSec > 0.0 && s.currentTimeSec > 1.0) {
                    viewModel.savePlaybackProgress(
                        playback = playback,
                        positionMs = (s.currentTimeSec * 1000.0).toLong(),
                        durationMs = (s.durationSec * 1000.0).toLong()
                    )
                }
            }
        }
    }

    DisposableEffect(activity) {
        onDispose {
            activity?.setSystemBarsHidden(false)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Unified real action callbacks wired to Bunny Stream player.js OR Media3 ExoPlayer
    val onTogglePlayPause: () -> Unit = {
        val nextPlaying = !controlState.isPlaying
        if (playerMode == PlayerMode.NATIVE_EXO && exoPlayer != null) {
            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
        } else if (useBunnyCustomControls) {
            if (controlState.isPlaying) bunnyController.pause() else bunnyController.play()
            controlState = controlState.copy(isPlaying = nextPlaying)
        }
        gestureFeedback = if (nextPlaying) GestureFeedback.PLAY else GestureFeedback.PAUSE
        gestureTick++
    }

    val onSeekTo: (Double) -> Unit = { targetSec ->
        val safeTarget = if (controlState.durationSec > 0.0) {
            targetSec.coerceIn(0.0, controlState.durationSec)
        } else {
            targetSec.coerceAtLeast(0.0)
        }
        controlState = controlState.copy(currentTimeSec = safeTarget)
        if (playerMode == PlayerMode.NATIVE_EXO && exoPlayer != null) {
            exoPlayer.seekTo((safeTarget * 1000.0).toLong())
        } else if (useBunnyCustomControls) {
            bunnyController.seekTo(safeTarget)
        }
    }

    val onSeekBy: (Double) -> Unit = { deltaSec ->
        val base = controlState.currentTimeSec
        val target = if (controlState.durationSec > 0.0) {
            (base + deltaSec).coerceIn(0.0, controlState.durationSec)
        } else {
            (base + deltaSec).coerceAtLeast(0.0)
        }
        controlState = controlState.copy(currentTimeSec = target)
        if (playerMode == PlayerMode.NATIVE_EXO && exoPlayer != null) {
            exoPlayer.seekTo((target * 1000.0).toLong())
        } else if (useBunnyCustomControls) {
            bunnyController.seekBy(deltaSec)
        }
        gestureFeedback = if (deltaSec < 0) GestureFeedback.REWIND_10 else GestureFeedback.FORWARD_10
        gestureTick++
    }

    val onVolumeChange: (Int) -> Unit = { percent ->
        val clamped = percent.coerceIn(0, 100)
        if (clamped > 0) lastNonZeroVolume = clamped
        val muted = clamped == 0
        controlState = controlState.copy(volume = clamped, isMuted = muted)
        if (playerMode == PlayerMode.NATIVE_EXO && exoPlayer != null) {
            exoPlayer.volume = clamped / 100f
        } else if (useBunnyCustomControls) {
            bunnyController.setVolume(clamped)
        }
    }

    val onSetMuted: (Boolean) -> Unit = { muted ->
        val restoredVol = if (!muted && controlState.volume <= 0) lastNonZeroVolume.coerceAtLeast(50) else controlState.volume
        controlState = controlState.copy(isMuted = muted, volume = restoredVol)
        if (playerMode == PlayerMode.NATIVE_EXO && exoPlayer != null) {
            exoPlayer.volume = if (muted) 0f else restoredVol / 100f
        } else if (useBunnyCustomControls) {
            bunnyController.setMuted(muted)
            if (!muted) bunnyController.setVolume(restoredVol)
        }
    }

    val onSetSpeed: (Float) -> Unit = { speed ->
        val safe = speed.coerceIn(0.5f, 2.0f)
        controlState = controlState.copy(playbackRate = safe)
        if (playerMode == PlayerMode.NATIVE_EXO && exoPlayer != null) {
            exoPlayer.playbackParameters = PlaybackParameters(safe)
        } else if (useBunnyCustomControls) {
            bunnyController.setPlaybackRate(safe)
        }
    }

    val onSetLoop: (Boolean) -> Unit = { loop ->
        controlState = controlState.copy(isLooping = loop)
        if (playerMode == PlayerMode.NATIVE_EXO && exoPlayer != null) {
            exoPlayer.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        } else if (useBunnyCustomControls) {
            bunnyController.setLoop(loop)
        }
    }

    val onReloadStream: () -> Unit = {
        fatalError = null
        isBuffering = true
        controlState = controlState.copy(isReady = false, isBuffering = true)
        if (playerMode == PlayerMode.NATIVE_EXO && exoPlayer != null) {
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        } else if (useBunnyCustomControls) {
            bunnyReloadToken++
        }
    }

    if (showOptionsSheet && usesCustomControlDeck) {
        FlixoraPlayerOptionsSheet(
            state = controlState,
            onSpeedChange = onSetSpeed,
            onLoopChange = onSetLoop,
            onShowRemainingChange = { controlState = controlState.copy(showRemainingTime = it) },
            onMuteChange = onSetMuted,
            onReload = onReloadStream,
            onDismiss = { showOptionsSheet = false }
        )
    }

    BackHandler {
        if (showOptionsSheet) {
            showOptionsSheet = false
        } else if (inImmersiveFullscreen) {
            exitFullscreen()
        } else {
            closePlayer()
        }
    }

    // Root Box keeps the WebView/ExoPlayer mounted even when HTML5 custom fullscreen view is active
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .then(
                    if (inImmersiveFullscreen) Modifier
                    else Modifier
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                )
        ) {
            // Player Top Bar (hidden in fullscreen so video fills 100% of screen)
            if (!inImmersiveFullscreen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = closePlayer) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Close player",
                            tint = FlixoraTextPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(
                            text = playback.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = FlixoraTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (playback.subtitle.isNotBlank()) {
                            Text(
                                text = playback.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = FlixoraCyanLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = { isFullscreen = true },
                        modifier = Modifier.testTag("enter_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = "Enter fullscreen",
                            tint = FlixoraTextPrimary
                        )
                    }
                }
            }

            // Video Area (Native ExoPlayer OR Bunny Stream Player.js OR Generic In-App WebView Player)
            Box(
                modifier = Modifier
                    .then(
                        if (inImmersiveFullscreen) Modifier.fillMaxSize()
                        else Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                    )
                    .background(Color.Black)
                    .onSizeChanged { videoWidthPx = it.width.coerceAtLeast(1) },
                contentAlignment = Alignment.Center
            ) {
                when {
                    !isValidHttp -> {
                        PlayerErrorCard(
                            message = "Invalid streaming URL. Please use a link starting with https:// or http://",
                            onRetry = null
                        )
                    }
                    fatalError != null -> {
                        PlayerErrorCard(
                            message = fatalError.orEmpty(),
                            onRetry = onReloadStream
                        )
                    }
                    playerMode == PlayerMode.NATIVE_EXO && exoPlayer != null -> {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = exoPlayer
                                    useController = false
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    layoutParams = FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                }
                            },
                            update = { playerView ->
                                if (playerView.player !== exoPlayer) {
                                    playerView.player = exoPlayer
                                }
                                playerView.useController = false
                                playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        if (controlState.isBuffering) {
                            CircularProgressIndicator(color = FlixoraCyanLight)
                        }
                    }
                    useBunnyCustomControls -> {
                        BunnyStreamWebPlayer(
                            embedUrl = resolved.embedUrl,
                            startPositionMs = playback.startPositionMs,
                            reloadToken = bunnyReloadToken,
                            controller = bunnyController,
                            onStateUpdate = { transform ->
                                val updated = transform(controlState)
                                controlState = updated
                                isBuffering = updated.isBuffering
                            },
                            onLoadError = { err -> fatalError = err },
                            onShowCustomView = { view, callback ->
                                customFullscreenView = view
                                customViewCallback = callback
                                isFullscreen = true
                            },
                            onHideCustomView = {
                                customFullscreenView = null
                                customViewCallback = null
                                isFullscreen = false
                                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            }
                        )
                        if (controlState.isBuffering && !controlState.isReady) {
                            CircularProgressIndicator(color = FlixoraCyanLight)
                        }
                    }
                    else -> {
                        InAppWebVideoPlayer(
                            url = resolved.embedUrl,
                            youtubeVideoId = resolved.youtubeVideoId,
                            onLoadingChange = { isBuffering = it },
                            onLoadError = { err -> fatalError = err },
                            onShowCustomView = { view, callback ->
                                customFullscreenView = view
                                customViewCallback = callback
                                isFullscreen = true
                            },
                            onHideCustomView = {
                                customFullscreenView = null
                                customViewCallback = null
                                isFullscreen = false
                                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            }
                        )
                        if (isBuffering) {
                            CircularProgressIndicator(color = FlixoraCyanLight)
                        }
                    }
                }

                // Transparent tap / double-tap gesture shield keeps Bunny Stream's default controls hidden
                // in portrait mode and toggles Flixora's auto-hiding overlay in fullscreen.
                if (usesCustomControlDeck && isValidHttp && fatalError == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(inImmersiveFullscreen, videoWidthPx) {
                                detectTapGestures(
                                    onTap = {
                                        if (inImmersiveFullscreen) {
                                            showFullscreenControls = !showFullscreenControls
                                            fullscreenInteractionTick++
                                        } else {
                                            onTogglePlayPause()
                                        }
                                    },
                                    onDoubleTap = { offset ->
                                        if (offset.x < videoWidthPx * 0.45f) {
                                            onSeekBy(-10.0)
                                        } else if (offset.x > videoWidthPx * 0.55f) {
                                            onSeekBy(10.0)
                                        } else {
                                            onTogglePlayPause()
                                        }
                                    }
                                )
                            }
                            .testTag("player_gesture_overlay")
                    )

                    // Transient Center Feedback Badge for Tap / Double-Tap
                    androidx.compose.animation.AnimatedVisibility(
                        visible = gestureFeedback != null && !(inImmersiveFullscreen && showFullscreenControls),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        gestureFeedback?.let { fb ->
                            Column(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0xAA0D0E1F))
                                    .border(1.dp, FlixoraCyan.copy(alpha = 0.6f), CircleShape)
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                val icon = when (fb) {
                                    GestureFeedback.PLAY -> Icons.Rounded.PlayArrow
                                    GestureFeedback.PAUSE -> Icons.Rounded.Pause
                                    GestureFeedback.REWIND_10 -> Icons.Rounded.Replay10
                                    GestureFeedback.FORWARD_10 -> Icons.Rounded.Forward10
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = FlixoraCyanLight,
                                    modifier = Modifier.size(30.dp)
                                )
                                if (fb == GestureFeedback.REWIND_10 || fb == GestureFeedback.FORWARD_10) {
                                    Text(
                                        text = if (fb == GestureFeedback.REWIND_10) "-10s" else "+10s",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = FlixoraTextPrimary
                                    )
                                }
                            }
                        }
                    }

                    // Auto-hiding sleek controls overlay in Fullscreen mode
                    if (inImmersiveFullscreen && customFullscreenView == null) {
                        FlixoraFullscreenControlsOverlay(
                            visible = showFullscreenControls,
                            title = playback.title,
                            subtitle = playback.subtitle,
                            state = controlState,
                            onBack = exitFullscreen,
                            onTogglePlayPause = onTogglePlayPause,
                            onRewind10 = { onSeekBy(-10.0) },
                            onForward10 = { onSeekBy(10.0) },
                            onSeekTo = onSeekTo,
                            onToggleMute = { onSetMuted(!controlState.isMuted) },
                            onMoreOptions = { showOptionsSheet = true },
                            onExitFullscreen = exitFullscreen,
                            onInteraction = { fullscreenInteractionTick++ }
                        )
                    }
                }
            }

            if (!inImmersiveFullscreen) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(FlixoraBg)
                        .verticalScroll(rememberScrollState())
                ) {
                    // Dedicated Custom Flixora Playback Controls Section directly below the video
                    if (usesCustomControlDeck && isValidHttp && fatalError == null) {
                        FlixoraPlayerControlDeck(
                            state = controlState,
                            isFullscreen = inImmersiveFullscreen,
                            showVolumeSlider = showVolumeSlider,
                            onTogglePlayPause = onTogglePlayPause,
                            onRewind10 = { onSeekBy(-10.0) },
                            onForward10 = { onSeekBy(10.0) },
                            onSeekTo = onSeekTo,
                            onToggleVolumeSlider = { showVolumeSlider = !showVolumeSlider },
                            onVolumeChange = onVolumeChange,
                            onToggleMute = { onSetMuted(!controlState.isMuted) },
                            onMoreOptions = { showOptionsSheet = true },
                            onToggleFullscreen = { isFullscreen = true }
                        )
                    }

                    // Streaming Options Section directly below custom controls
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Streaming Options",
                                style = MaterialTheme.typography.titleMedium,
                                color = FlixoraTextPrimary
                            )
                            Surface(
                                color = FlixoraSurface,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.border(
                                    1.dp,
                                    FlixoraCyan.copy(alpha = 0.5f),
                                    RoundedCornerShape(999.dp)
                                )
                            ) {
                                Text(
                                    text = if (playerMode == PlayerMode.NATIVE_EXO) "Native HD Player" else "In-App Web Player",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FlixoraCyanLight,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = statusNote ?: "Direct MP4/HLS links use the Native Player; YouTube, Google Drive, Vimeo, and web stream pages play right inside the In-App Web Player.",
                            style = MaterialTheme.typography.bodySmall,
                            color = FlixoraTextSecondary
                        )

                        OutlinedButton(
                            onClick = {
                                fatalError = null
                                isBuffering = true
                                statusNote = null
                                showVolumeSlider = false
                                controlState = controlState.copy(isReady = false, isBuffering = true)
                                playerMode = if (playerMode == PlayerMode.NATIVE_EXO) {
                                    PlayerMode.WEB_PLAYER
                                } else {
                                    PlayerMode.NATIVE_EXO
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("switch_player_mode_button")
                        ) {
                            Icon(
                                imageVector = if (playerMode == PlayerMode.NATIVE_EXO) Icons.Rounded.Language else Icons.Rounded.PlayCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                text = if (playerMode == PlayerMode.NATIVE_EXO) "Switch to In-App Web Player" else "Try Native ExoPlayer",
                                maxLines = 1
                            )
                        }

                        if (downloadOptions.isNotEmpty()) {
                            FlixoraGradientButton(
                                text = "Download",
                                icon = Icons.Rounded.Download,
                                onClick = { showQualityDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                testTag = "player_download_button"
                            )
                        }
                    }
                }
            }
        }

        // Overlay HTML5 custom fullscreen view WITHOUT unmounting the underlying WebView
        if (customFullscreenView != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setBackgroundColor(android.graphics.Color.BLACK)
                        }
                    },
                    update = { container ->
                        val target = customFullscreenView
                        if (target != null && target.parent !== container) {
                            (target.parent as? ViewGroup)?.removeView(target)
                            container.removeAllViews()
                            container.addView(
                                target,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    },
                    onRelease = { container ->
                        container.removeAllViews()
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun InAppWebVideoPlayer(
    url: String,
    youtubeVideoId: String?,
    onLoadingChange: (Boolean) -> Unit,
    onLoadError: (String) -> Unit,
    onShowCustomView: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onHideCustomView: () -> Unit
) {
    val context = LocalContext.current
    val webView = remember(context) {
        WebView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.BLACK)
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                loadWithOverviewMode = true
                useWideViewPort = true
                allowFileAccess = false
                allowContentAccess = false
                setSupportMultipleWindows(false)
                javaScriptCanOpenWindowsAutomatically = false
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val target = request?.url ?: return true
                    val scheme = target.scheme?.lowercase() ?: ""
                    return scheme != "http" && scheme != "https"
                }

                override fun onPageStarted(view: WebView?, pageUrl: String?, favicon: Bitmap?) {
                    onLoadingChange(true)
                }

                override fun onPageFinished(view: WebView?, pageUrl: String?) {
                    onLoadingChange(false)
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        onLoadingChange(false)
                        onLoadError("Could not load this stream inside the app. Please retry or check the streaming link.")
                    }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    if (newProgress >= 65) onLoadingChange(false)
                }

                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view != null && callback != null) {
                        onShowCustomView(view, callback)
                    }
                }

                override fun onHideCustomView() {
                    onHideCustomView()
                }
            }
        }
    }

    LaunchedEffect(webView, url, youtubeVideoId) {
        onLoadingChange(true)
        val safeYtId = youtubeVideoId?.takeIf { Regex("^[a-zA-Z0-9_-]{11}$").matches(it) }
        if (safeYtId != null) {
            // Official fix for YouTube Error 153 on Android WebView: send HTTPS origin + Referer header
            val appOrigin = "https://${context.packageName}"
            val html = buildYouTubeEmbedHtml(videoId = safeYtId, origin = appOrigin)
            webView.loadDataWithBaseURL("$appOrigin/", html, "text/html", "UTF-8", null)
        } else {
            webView.loadUrl(url)
        }
    }

    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        }
    }

    AndroidView(
        factory = { webView },
        modifier = Modifier.fillMaxSize().testTag("in_app_web_player")
    )
}

private fun buildYouTubeEmbedHtml(videoId: String, origin: String): String {
    val embedSrc = "https://www.youtube.com/embed/$videoId?autoplay=1&playsinline=1&rel=0&fs=1&modestbranding=1&origin=$origin"
    return """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
          <meta name="referrer" content="strict-origin-when-cross-origin" />
          <style>
            * { margin: 0; padding: 0; box-sizing: border-box; }
            html, body { width: 100%; height: 100%; background: #000; overflow: hidden; }
            iframe { position: fixed; inset: 0; width: 100%; height: 100%; border: 0; background: #000; }
          </style>
        </head>
        <body>
          <iframe
            src="$embedSrc"
            title="YouTube video player"
            referrerpolicy="strict-origin-when-cross-origin"
            allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share; fullscreen"
            allowfullscreen>
          </iframe>
        </body>
        </html>
    """.trimIndent()
}

@Composable
private fun PlayerErrorCard(
    message: String,
    onRetry: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .padding(24.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(FlixoraSurface)
            .border(1.dp, FlixoraBorder, RoundedCornerShape(18.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = FlixoraError, modifier = Modifier.size(34.dp))
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = FlixoraTextPrimary,
            textAlign = TextAlign.Center
        )
        if (onRetry != null) {
            Spacer(Modifier.height(14.dp))
            FlixoraGradientButton(
                text = "Retry",
                icon = Icons.Rounded.Refresh,
                onClick = onRetry,
                testTag = "retry_playback_button"
            )
        }
    }
}

private fun Activity.setSystemBarsHidden(hidden: Boolean) {
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    if (hidden) {
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    } else {
        controller.show(WindowInsetsCompat.Type.systemBars())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
            }
        }
    }
}
