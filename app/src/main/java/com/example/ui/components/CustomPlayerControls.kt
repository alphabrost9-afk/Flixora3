package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FlixoraBg
import com.example.ui.theme.FlixoraBorder
import com.example.ui.theme.FlixoraCyan
import com.example.ui.theme.FlixoraCyanLight
import com.example.ui.theme.FlixoraNavy
import com.example.ui.theme.FlixoraPurple
import com.example.ui.theme.FlixoraSurface
import com.example.ui.theme.FlixoraSurfaceElevated
import com.example.ui.theme.FlixoraTextMuted
import com.example.ui.theme.FlixoraTextPrimary
import com.example.ui.theme.FlixoraTextSecondary
import com.example.ui.theme.FlixoraViolet
import java.util.Locale
import kotlin.math.roundToInt

data class PlayerControlState(
    val isReady: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val currentTimeSec: Double = 0.0,
    val durationSec: Double = 0.0,
    val bufferedPercent: Float = 0f,
    val volume: Int = 100,
    val isMuted: Boolean = false,
    val playbackRate: Float = 1.0f,
    val isLooping: Boolean = false,
    val showRemainingTime: Boolean = false
)

/**
 * Custom Flixora playback control deck placed directly below the video surface.
 * Every control invokes real playback API calls (Bunny Stream player.js or Media3 ExoPlayer).
 */
@Composable
fun FlixoraPlayerControlDeck(
    state: PlayerControlState,
    isFullscreen: Boolean,
    showVolumeSlider: Boolean,
    onTogglePlayPause: () -> Unit,
    onRewind10: () -> Unit,
    onForward10: () -> Unit,
    onSeekTo: (Double) -> Unit,
    onToggleVolumeSlider: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onMoreOptions: () -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    val safeDuration = state.durationSec.coerceAtLeast(0.0)
    val liveFraction = if (safeDuration > 0.0) {
        (state.currentTimeSec / safeDuration).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val displayedFraction = if (isScrubbing) scrubFraction else liveFraction
    val displayedTimeSec = if (isScrubbing && safeDuration > 0.0) {
        scrubFraction * safeDuration
    } else {
        state.currentTimeSec
    }

    val leftTimeText = remember(displayedTimeSec, safeDuration, state.showRemainingTime) {
        if (state.showRemainingTime && safeDuration > 0.0) {
            "-${formatPlaybackSeconds((safeDuration - displayedTimeSec).coerceAtLeast(0.0))}"
        } else {
            formatPlaybackSeconds(displayedTimeSec)
        }
    }
    val rightTimeText = remember(safeDuration) {
        if (safeDuration > 0.0) formatPlaybackSeconds(safeDuration) else "--:--"
    }

    val volumeIcon = when {
        state.isMuted || state.volume <= 0 -> Icons.AutoMirrored.Rounded.VolumeOff
        state.volume < 50 -> Icons.AutoMirrored.Rounded.VolumeDown
        else -> Icons.AutoMirrored.Rounded.VolumeUp
    }

    Column(modifier = modifier.fillMaxWidth()) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(FlixoraNavy, Color(0xFF0A0B1A))
                )
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // 1. Draggable Gradient Seek Bar with Buffered Track
        FlixoraSeekBar(
            progress = displayedFraction,
            buffered = (state.bufferedPercent / 100f).coerceIn(0f, 1f),
            enabled = safeDuration > 0.0,
            onScrubStart = { frac ->
                isScrubbing = true
                scrubFraction = frac
            },
            onScrubChange = { frac ->
                scrubFraction = frac
            },
            onScrubEnd = { frac ->
                isScrubbing = false
                if (safeDuration > 0.0) {
                    onSeekTo((frac * safeDuration).coerceIn(0.0, safeDuration))
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("player_seek_bar")
        )

        // 2. Time Readout Row + Status Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = leftTimeText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (isScrubbing) FlixoraCyanLight else FlixoraTextPrimary,
                maxLines = 1
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!state.isReady && state.isBuffering) {
                    Text(
                        text = "Connecting...",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = FlixoraCyanLight,
                        maxLines = 1
                    )
                } else if (state.playbackRate != 1.0f) {
                    Surface(
                        color = FlixoraPurple.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.border(0.8.dp, FlixoraPurple.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                    ) {
                        Text(
                            text = formatSpeedLabel(state.playbackRate),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = FlixoraCyanLight,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = rightTimeText,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = FlixoraTextSecondary,
                    maxLines = 1
                )
            }
        }

        Spacer(Modifier.height(2.dp))

        // 3. Main Playback Controls Row (all 48.dp minimum touch targets)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Transport Controls (Play/Pause, -10s, +10s)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(FlixoraViolet, FlixoraPurple, FlixoraCyan)
                            )
                        )
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("player_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.isBuffering && !state.isReady) {
                        CircularProgressIndicator(
                            color = FlixoraTextPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = FlixoraTextPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onRewind10,
                    modifier = Modifier.testTag("player_rewind_10_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay10,
                        contentDescription = "Rewind 10 seconds",
                        tint = FlixoraTextPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                IconButton(
                    onClick = onForward10,
                    modifier = Modifier.testTag("player_forward_10_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Forward10,
                        contentDescription = "Forward 10 seconds",
                        tint = FlixoraTextPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            // Utility Controls (Volume, More Options, Fullscreen)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = onToggleVolumeSlider,
                    modifier = Modifier.testTag("player_volume_button")
                ) {
                    Icon(
                        imageVector = volumeIcon,
                        contentDescription = "Volume control",
                        tint = if (showVolumeSlider || state.isMuted) FlixoraCyanLight else FlixoraTextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                IconButton(
                    onClick = onMoreOptions,
                    modifier = Modifier.testTag("player_more_options_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = "More options",
                        tint = FlixoraTextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier.testTag("player_fullscreen_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = if (isFullscreen) "Exit fullscreen" else "Enter fullscreen",
                        tint = FlixoraTextPrimary,
                        modifier = Modifier.size(25.dp)
                    )
                }
            }
        }

        // 4. Collapsible Inline Volume Slider Strip
        AnimatedVisibility(
            visible = showVolumeSlider,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(FlixoraSurface)
                    .border(1.dp, FlixoraBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("player_mute_toggle_button")
                ) {
                    Icon(
                        imageVector = volumeIcon,
                        contentDescription = if (state.isMuted) "Unmute audio" else "Mute audio",
                        tint = FlixoraCyanLight,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Slider(
                    value = if (state.isMuted) 0f else state.volume.toFloat(),
                    onValueChange = { onVolumeChange(it.roundToInt().coerceIn(0, 100)) },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = FlixoraCyanLight,
                        activeTrackColor = FlixoraCyan,
                        inactiveTrackColor = FlixoraBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("player_volume_slider")
                )

                Text(
                    text = if (state.isMuted) "Muted" else "${state.volume}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FlixoraTextSecondary,
                    modifier = Modifier.padding(end = 10.dp)
                )
            }
        }
    }

    // Crisp hairline border separating controls from Streaming Options
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        FlixoraPurple.copy(alpha = 0.2f),
                        FlixoraCyan.copy(alpha = 0.45f),
                        FlixoraPurple.copy(alpha = 0.2f)
                    )
                )
            )
    )
    }
}

/**
 * Custom Canvas-backed seekable bar with gradient active track, buffered segment, and glowing thumb.
 * Minimum interactive height is 36dp inside the control deck for effortless touch scrubbing.
 */
@Composable
fun FlixoraSeekBar(
    progress: Float,
    buffered: Float,
    enabled: Boolean,
    onScrubStart: (Float) -> Unit,
    onScrubChange: (Float) -> Unit,
    onScrubEnd: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFrac by remember { mutableFloatStateOf(progress) }

    val activeFrac = if (isDragging) dragFrac else progress.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .height(34.dp)
            .onSizeChanged { size -> trackWidthPx = size.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val frac = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                    onScrubStart(frac)
                    onScrubEnd(frac)
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val frac = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                        dragFrac = frac
                        onScrubStart(frac)
                    },
                    onDragEnd = {
                        isDragging = false
                        onScrubEnd(dragFrac)
                    },
                    onDragCancel = {
                        isDragging = false
                        onScrubEnd(dragFrac)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                        dragFrac = frac
                        onScrubChange(frac)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
        ) {
            val thumbRadius = if (isDragging) 9.dp.toPx() else 7.dp.toPx()
            val trackHeight = if (isDragging) 5.dp.toPx() else 4.dp.toPx()
            val usableWidth = (size.width - thumbRadius * 2f).coerceAtLeast(1f)
            val centerY = size.height / 2f
            val startX = thumbRadius
            val trackTop = centerY - trackHeight / 2f
            val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

            // Background track
            drawRoundRect(
                color = Color(0xFF282B52),
                topLeft = Offset(startX, trackTop),
                size = Size(usableWidth, trackHeight),
                cornerRadius = corner
            )

            // Buffered track
            val bufW = (usableWidth * buffered.coerceIn(0f, 1f))
            if (bufW > 0f) {
                drawRoundRect(
                    color = Color(0xFF474E80),
                    topLeft = Offset(startX, trackTop),
                    size = Size(bufW, trackHeight),
                    cornerRadius = corner
                )
            }

            // Active gradient track
            val fillW = (usableWidth * activeFrac.coerceIn(0f, 1f))
            if (fillW > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(FlixoraPurple, FlixoraCyanLight),
                        startX = startX,
                        endX = startX + usableWidth
                    ),
                    topLeft = Offset(startX, trackTop),
                    size = Size(fillW, trackHeight),
                    cornerRadius = corner
                )
            }

            // Thumb glow + solid thumb
            val thumbX = startX + fillW
            if (isDragging) {
                drawCircle(
                    color = FlixoraCyan.copy(alpha = 0.28f),
                    radius = 16.dp.toPx(),
                    center = Offset(thumbX, centerY)
                )
            }
            drawCircle(
                color = if (enabled) FlixoraCyanLight else FlixoraTextMuted,
                radius = thumbRadius,
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = FlixoraBg,
                radius = thumbRadius * 0.42f,
                center = Offset(thumbX, centerY)
            )
        }
    }
}

/**
 * Auto-hiding minimal overlay shown ONLY in fullscreen when the user taps the video.
 * Disappears completely during playback so zero icons clutter the fullscreen view.
 */
@Composable
fun FlixoraFullscreenControlsOverlay(
    visible: Boolean,
    title: String,
    subtitle: String,
    state: PlayerControlState,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onRewind10: () -> Unit,
    onForward10: () -> Unit,
    onSeekTo: (Double) -> Unit,
    onToggleMute: () -> Unit,
    onMoreOptions: () -> Unit,
    onExitFullscreen: () -> Unit,
    onInteraction: () -> Unit
) {
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    val safeDuration = state.durationSec.coerceAtLeast(0.0)
    val liveFraction = if (safeDuration > 0.0) {
        (state.currentTimeSec / safeDuration).toFloat().coerceIn(0f, 1f)
    } else 0f
    val displayedFraction = if (isScrubbing) scrubFraction else liveFraction
    val displayedTimeSec = if (isScrubbing && safeDuration > 0.0) scrubFraction * safeDuration else state.currentTimeSec

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x6604040C))
        ) {
            // Minimal Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xCC04040C), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onInteraction(); onBack() }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Exit fullscreen",
                        tint = FlixoraTextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = FlixoraTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = FlixoraCyanLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Center Transport Controls
            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(Color(0x990D0E1F))
                        .border(1.dp, FlixoraBorder, CircleShape)
                        .clickable { onInteraction(); onRewind10() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay10,
                        contentDescription = "Rewind 10 seconds",
                        tint = FlixoraTextPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(FlixoraViolet, FlixoraPurple, FlixoraCyan))
                        )
                        .clickable { onInteraction(); onTogglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = FlixoraTextPrimary,
                        modifier = Modifier.size(36.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(Color(0x990D0E1F))
                        .border(1.dp, FlixoraBorder, CircleShape)
                        .clickable { onInteraction(); onForward10() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Forward10,
                        contentDescription = "Forward 10 seconds",
                        tint = FlixoraTextPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            // Bottom Seek & Action Strip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xD904040C))
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                FlixoraSeekBar(
                    progress = displayedFraction,
                    buffered = (state.bufferedPercent / 100f).coerceIn(0f, 1f),
                    enabled = safeDuration > 0.0,
                    onScrubStart = {
                        onInteraction()
                        isScrubbing = true
                        scrubFraction = it
                    },
                    onScrubChange = {
                        onInteraction()
                        scrubFraction = it
                    },
                    onScrubEnd = {
                        onInteraction()
                        isScrubbing = false
                        if (safeDuration > 0.0) onSeekTo((it * safeDuration).coerceIn(0.0, safeDuration))
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val leftLabel = if (state.showRemainingTime && safeDuration > 0.0) {
                        "-${formatPlaybackSeconds((safeDuration - displayedTimeSec).coerceAtLeast(0.0))}"
                    } else {
                        formatPlaybackSeconds(displayedTimeSec)
                    }
                    val rightLabel = if (safeDuration > 0.0) formatPlaybackSeconds(safeDuration) else "--:--"
                    Text(
                        text = "$leftLabel / $rightLabel",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = FlixoraTextPrimary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onInteraction(); onToggleMute() }) {
                            Icon(
                                imageVector = if (state.isMuted || state.volume <= 0) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (state.isMuted) "Unmute" else "Mute",
                                tint = if (state.isMuted) FlixoraCyanLight else FlixoraTextPrimary
                            )
                        }
                        IconButton(onClick = { onInteraction(); onMoreOptions() }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "More options",
                                tint = FlixoraTextPrimary
                            )
                        }
                        IconButton(onClick = { onInteraction(); onExitFullscreen() }) {
                            Icon(
                                imageVector = Icons.Rounded.FullscreenExit,
                                contentDescription = "Exit fullscreen",
                                tint = FlixoraTextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Functional More Options sheet backed by real Bunny Stream / ExoPlayer playback controls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlixoraPlayerOptionsSheet(
    state: PlayerControlState,
    onSpeedChange: (Float) -> Unit,
    onLoopChange: (Boolean) -> Unit,
    onShowRemainingChange: (Boolean) -> Unit,
    onMuteChange: (Boolean) -> Unit,
    onReload: () -> Unit,
    onDismiss: () -> Unit
) {
    val speeds = remember { listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = FlixoraSurface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Playback Options",
                style = MaterialTheme.typography.headlineSmall,
                color = FlixoraTextPrimary
            )

            // Playback Speed
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Speed, null, tint = FlixoraCyanLight, modifier = Modifier.size(18.dp))
                    Text("Playback Speed", style = MaterialTheme.typography.titleSmall, color = FlixoraTextPrimary)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(speeds) { speed ->
                        val active = state.playbackRate == speed
                        Surface(
                            color = if (active) FlixoraPurple.copy(alpha = 0.35f) else FlixoraSurfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .border(
                                    width = 1.dp,
                                    color = if (active) FlixoraCyan else FlixoraBorder,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSpeedChange(speed) }
                                .testTag("speed_option_$speed")
                        ) {
                            Text(
                                text = formatSpeedLabel(speed),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
                                color = if (active) FlixoraCyanLight else FlixoraTextPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }

            // Audio Mute Toggle
            OptionSwitchRow(
                icon = if (state.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                title = "Mute Audio",
                subtitle = if (state.isMuted) "Audio is muted" else "Volume at ${state.volume}%",
                checked = state.isMuted,
                onCheckedChange = onMuteChange,
                testTag = "option_mute_switch"
            )

            // Loop Video Toggle
            OptionSwitchRow(
                icon = Icons.Rounded.Loop,
                title = "Loop Playback",
                subtitle = "Replay automatically when finished",
                checked = state.isLooping,
                onCheckedChange = onLoopChange,
                testTag = "option_loop_switch"
            )

            // Time Format Toggle
            OptionSwitchRow(
                icon = Icons.Rounded.Schedule,
                title = "Show Remaining Time",
                subtitle = if (state.showRemainingTime) "Showing countdown (-HH:MM:SS)" else "Showing elapsed time",
                checked = state.showRemainingTime,
                onCheckedChange = onShowRemainingChange,
                testTag = "option_remaining_time_switch"
            )

            // Reload Stream Action
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(FlixoraSurfaceElevated)
                    .border(1.dp, FlixoraBorder, RoundedCornerShape(14.dp))
                    .clickable {
                        onDismiss()
                        onReload()
                    }
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .testTag("option_reload_stream_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = FlixoraCyanLight, modifier = Modifier.size(20.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Reload Stream", style = MaterialTheme.typography.titleSmall, color = FlixoraTextPrimary)
                    Text("Reconnect player if buffering stalls", style = MaterialTheme.typography.labelSmall, color = FlixoraTextMuted)
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun OptionSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(FlixoraSurfaceElevated)
            .border(1.dp, if (checked) FlixoraCyan.copy(alpha = 0.55f) else FlixoraBorder, RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = FlixoraCyanLight, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = FlixoraTextPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = FlixoraTextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = FlixoraTextPrimary,
                checkedTrackColor = FlixoraCyan,
                uncheckedThumbColor = FlixoraTextSecondary,
                uncheckedTrackColor = FlixoraSurface
            )
        )
    }
}

fun formatPlaybackSeconds(totalSeconds: Double): String {
    val safeSec = totalSeconds.toLong().coerceAtLeast(0L)
    val h = safeSec / 3600L
    val m = (safeSec % 3600L) / 60L
    val s = safeSec % 60L
    return if (h > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%d:%02d", m, s)
    }
}

private fun formatSpeedLabel(rate: Float): String {
    return if (rate % 1.0f == 0f) "${rate.toInt()}x" else "${rate}x"
}
