package com.kirinyt.app.ui.player

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Complete KirinYT player chrome adapted from VidKirin's control model.
 * Media3 remains the playback engine; this class owns only the interactive overlay.
 */
@Composable
internal fun KirinPlayerChrome(
    player: Player?,
    style: PlayerStyle,
    activity: Activity,
    videoSurface: View,
    feedbackHost: FrameLayout,
    gesturePreferences: SharedPreferences,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    playbackSpeed: Float,
    resizeMode: Int,
    locked: Boolean,
    fullscreen: Boolean,
    onBack: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onAudioTracks: () -> Unit,
    onSubtitles: () -> Unit,
    onResize: () -> Unit,
    onQueue: () -> Unit,
    onAddFiles: () -> Unit,
    onPictureInPicture: () -> Unit,
    onFullscreen: () -> Unit,
    onPlayerStyle: () -> Unit,
    onLockChanged: (Boolean) -> Unit,
    onSpeedChanged: (Float) -> Unit,
    onVolumeChanged: (Float) -> Unit,
) {
    var positionMs by remember(player) { mutableStateOf(0L) }
    var durationMs by remember(player) { mutableStateOf(0L) }
    var isPlaying by remember(player) { mutableStateOf(player?.isPlaying == true) }
    var title by remember(player) {
        mutableStateOf(
            player?.currentMediaItem?.mediaMetadata?.title?.toString()
                ?.takeIf { it.isNotBlank() } ?: "Nothing playing"
        )
    }
    var controlsVisible by remember(player) { mutableStateOf(true) }
    var isScrubbing by remember(player) { mutableStateOf(false) }
    var scrubValue by remember(player) { mutableStateOf(0f) }
    var moreExpanded by remember { mutableStateOf(false) }
    var speedDialogOpen by remember { mutableStateOf(false) }
    var volumeDialogOpen by remember { mutableStateOf(false) }
    var volume by remember(player) { mutableStateOf(player?.volume ?: 1f) }

    LaunchedEffect(player) {
        if (player != null) {
            while (true) {
                positionMs = player.currentPosition.coerceAtLeast(0L)
                val duration = player.duration
                durationMs = if (duration != C.TIME_UNSET && duration > 0L) duration else 0L
                isPlaying = player.isPlaying
                title = player.currentMediaItem?.mediaMetadata?.title?.toString()
                    ?.takeIf { it.isNotBlank() } ?: "Nothing playing"
                volume = player.volume.coerceIn(0f, 1f)
                delay(350)
            }
        }
    }

    LaunchedEffect(isPlaying, controlsVisible, isScrubbing, locked) {
        if (isPlaying && controlsVisible && !isScrubbing && !locked) {
            delay(5_000)
            controlsVisible = false
        }
    }

    val accent = when (style) {
        PlayerStyle.STUDIO -> Color(0xFF9EC5FF)
        PlayerStyle.STORYBOARD, PlayerStyle.CINEMA -> Color(0xFFD0B4FF)
        else -> Color(0xFF60E5CE)
    }
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val currentPosition = if (isScrubbing) {
        (scrubValue * durationMs).toLong().coerceAtLeast(0L)
    } else positionMs

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Phone player surfaces stay compact in both portrait and landscape.
        val compact = isLandscape || maxHeight < 280.dp
        val transportSize = if (compact) 34.dp else 44.dp
        val panelWidth = when (style) {
            PlayerStyle.CINEMA -> 0.96f
            PlayerStyle.BROWSER_CINEMA -> 0.97f
            PlayerStyle.FOCUS -> 0.98f
            PlayerStyle.GLASS -> 0.96f
            PlayerStyle.STUDIO -> if (isLandscape) 0.82f else 0.99f
            else -> 1f
        }
        val panelShape = when (style) {
            PlayerStyle.CINEMA -> RoundedCornerShape(24.dp)
            PlayerStyle.BROWSER_CINEMA -> RoundedCornerShape(18.dp)
            PlayerStyle.GLASS -> RoundedCornerShape(28.dp)
            PlayerStyle.STUDIO -> RoundedCornerShape(16.dp)
            else -> RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
        }
        val panelColor = when (style) {
            PlayerStyle.GLASS -> Color(0xB35B6670)
            PlayerStyle.STUDIO -> Color(0xE5192238)
            PlayerStyle.YOUTUBE -> Color(0xD9000000)
            PlayerStyle.FOCUS -> Color(0xCC20262D)
            PlayerStyle.MINIMAL -> Color(0xAA101418)
            else -> Color(0xE51D1D23)
        }

        val currentPlayerState = rememberUpdatedState(player)
        val currentDurationState = rememberUpdatedState(durationMs)
        val currentLockedState = rememberUpdatedState(locked)

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                KirinPlayerGestureLayer(
                    context = context,
                    activity = activity,
                    videoSurface = videoSurface,
                    feedbackHost = feedbackHost,
                    prefs = gesturePreferences,
                    initiallyEnabled = !locked,
                    onSingleTap = {
                        if (!currentLockedState.value) controlsVisible = !controlsVisible
                    },
                    onDoubleTap = { leftHalf ->
                        val activePlayer = currentPlayerState.value
                        if (!currentLockedState.value && activePlayer != null &&
                            currentDurationState.value > 0L
                        ) {
                            val target = if (leftHalf) {
                                (activePlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                            } else {
                                (activePlayer.currentPosition + 10_000L)
                                    .coerceAtMost(currentDurationState.value)
                            }
                            activePlayer.seekTo(target)
                            controlsVisible = true
                        }
                    },
                )
            },
            update = { gestureLayer ->
                gestureLayer.updateGesturesEnabled(!locked)
            },
        )

        if (locked) {
            Surface(
                onClick = { onLockChanged(false); controlsVisible = true },
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                    .semantics { contentDescription = "Unlock player controls" },
                shape = CircleShape,
                color = Color(0xCC20242A),
            ) {
                Text("UNLOCK", color = Color.White, fontSize = 10.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp))
            }
        } else if (controlsVisible) {
            Row(
                modifier = Modifier.align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xD9000000), Color.Transparent)))
                    .padding(horizontal = 10.dp, vertical = if (compact) 3.dp else 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayerActionButton(
                    label = "‹",
                    description = "Back",
                    size = if (compact) 38.dp else 42.dp,
                    background = Color(0x55303038),
                    foreground = Color.White,
                    fontSize = 25.sp,
                    onClick = onBack,
                )
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = if (compact) 11.sp else 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                )
                PlayerActionButton(
                    label = "CC",
                    description = "Subtitle tracks",
                    size = if (compact) 38.dp else 42.dp,
                    background = Color(0x55303038),
                    foreground = Color.White,
                    fontSize = 11.sp,
                    onClick = onSubtitles,
                )
                Spacer(Modifier.width(5.dp))
                PlayerActionButton(
                    label = if (fullscreen) "↙" else "⛶",
                    description = if (fullscreen) "Exit fullscreen" else "Enter fullscreen",
                    size = if (compact) 36.dp else 42.dp,
                    background = Color(0x55303038),
                    foreground = Color.White,
                    fontSize = 18.sp,
                    onClick = onFullscreen,
                )
                Spacer(Modifier.width(5.dp))
                Box {
                    PlayerActionButton(
                        label = "⋮",
                        description = "More player controls",
                        size = if (compact) 38.dp else 42.dp,
                        background = Color(0x55303038),
                        foreground = Color.White,
                        fontSize = 22.sp,
                        onClick = { moreExpanded = true },
                    )
                    DropdownMenu(
                        expanded = moreExpanded,
                        onDismissRequest = { moreExpanded = false },
                    ) {
                        PlayerMenuItem("Audio track", "♪") { moreExpanded = false; onAudioTracks() }
                        PlayerMenuItem("Subtitles", "CC") { moreExpanded = false; onSubtitles() }
                        PlayerMenuItem("Playback speed", "1×") { moreExpanded = false; speedDialogOpen = true }
                        PlayerMenuItem("Volume", "◖") { moreExpanded = false; volumeDialogOpen = true }
                        PlayerMenuItem("Fit / Zoom / Fill", "▣") { moreExpanded = false; onResize() }
                        PlayerMenuItem("Queue / Playlist", "☷") { moreExpanded = false; onQueue() }
                        PlayerMenuItem("Add media", "+") { moreExpanded = false; onAddFiles() }
                        PlayerMenuItem("Shuffle", "⇄") { moreExpanded = false; onToggleShuffle() }
                        PlayerMenuItem("Repeat", "↻") { moreExpanded = false; onToggleRepeat() }
                        PlayerMenuItem("Player design", "◫") { moreExpanded = false; onPlayerStyle() }
                        PlayerMenuItem("Picture in Picture", "▣") { moreExpanded = false; onPictureInPicture() }
                        PlayerMenuItem("Lock controls", "⌑") { moreExpanded = false; onLockChanged(true) }
                    }
                }
            }

            if (style == PlayerStyle.FOCUS) {
                Surface(
                    modifier = Modifier.align(Alignment.Center),
                    shape = RoundedCornerShape(30.dp),
                    color = Color(0x99505A63),
                ) {
                    TransportControls(
                        player = player, isPlaying = isPlaying, positionMs = positionMs,
                        durationMs = durationMs, accent = accent, buttonSize = transportSize,
                        onPrevious = onPrevious, onNext = onNext,
                        onReveal = { controlsVisible = true },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            } else if (style == PlayerStyle.MINIMAL) {
                PlayerActionButton(
                    label = if (isPlaying) "Ⅱ" else "▶",
                    description = if (isPlaying) "Pause" else "Play",
                    size = if (compact) 60.dp else 76.dp,
                    background = accent.copy(alpha = 0.9f),
                    foreground = Color(0xFF102020),
                    fontSize = 30.sp,
                    modifier = Modifier.align(Alignment.Center),
                    onClick = {
                        if (player?.isPlaying == true) player.pause() else player?.play()
                        controlsVisible = true
                    },
                )
            }

            Surface(
                modifier = Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth(panelWidth)
                    .padding(bottom = if (compact) 1.dp else 8.dp),
                shape = panelShape,
                color = panelColor,
                contentColor = Color.White,
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = if (compact) 7.dp else 12.dp,
                        vertical = if (compact) 2.dp else 7.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 4.dp),
                ) {
                    if (style != PlayerStyle.FOCUS) {
                        TransportControls(
                            player = player, isPlaying = isPlaying, positionMs = positionMs,
                            durationMs = durationMs, accent = accent, buttonSize = transportSize,
                            onPrevious = onPrevious, onNext = onNext,
                            onReveal = { controlsVisible = true },
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                    }

                    PlayerTimeline(
                        positionMs = currentPosition,
                        durationMs = durationMs,
                        scrubValue = scrubValue,
                        isScrubbing = isScrubbing,
                        accent = accent,
                        compact = compact,
                        showTime = style != PlayerStyle.BROWSER_CINEMA && style != PlayerStyle.STUDIO,
                        onScrubStart = { isScrubbing = true; controlsVisible = true },
                        onScrub = { scrubValue = it },
                        onScrubFinished = { fraction ->
                            if (durationMs > 0L) player?.seekTo((fraction * durationMs).toLong())
                            isScrubbing = false
                            controlsVisible = true
                        },
                    )

                    if (style == PlayerStyle.STORYBOARD) {
                        PlayerStoryboardStrip(
                            player = player,
                            durationMs = durationMs,
                            positionMs = currentPosition,
                            compact = compact,
                            accent = accent,
                            onSeek = { target ->
                                player?.seekTo(target)
                                controlsVisible = true
                            },
                        )
                    }

                    if (!compact) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PlayerActionChip("♪ Audio", "Audio tracks", onAudioTracks)
                            PlayerActionChip("CC Sub", "Subtitle tracks", onSubtitles)
                            PlayerActionChip("${playbackSpeed}×", "Playback speed", { speedDialogOpen = true })
                            PlayerActionChip(resizeLabel(resizeMode), "Fit / Zoom / Fill", onResize)
                            PlayerActionChip(if (shuffleEnabled) "⇄ ON" else "⇄", "Shuffle", onToggleShuffle, shuffleEnabled)
                            PlayerActionChip(repeatLabel(repeatMode), "Repeat mode", onToggleRepeat, repeatMode != Player.REPEAT_MODE_OFF)
                            PlayerActionChip("☷ Queue", "Queue and playlist", onQueue)
                            PlayerActionChip("+ Add", "Add media files", onAddFiles)
                            PlayerActionChip("▣ PiP", "Picture in Picture", onPictureInPicture)
                            PlayerActionChip("⌑ Lock", "Lock controls", { onLockChanged(true) })
                        }
                    }
                }
            }
        }
    }

    if (speedDialogOpen) {
        val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f)
        AlertDialog(
            onDismissRequest = { speedDialogOpen = false },
            title = { Text("Playback speed") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    speeds.forEach { speed ->
                        TextButton(
                            onClick = {
                                onSpeedChanged(speed)
                                speedDialogOpen = false
                                controlsVisible = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (kotlin.math.abs(playbackSpeed - speed) < 0.001f) "✓  ${speed}×" else "${speed}×",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { speedDialogOpen = false }) { Text("Close") } },
        )
    }

    if (volumeDialogOpen) {
        AlertDialog(
            onDismissRequest = { volumeDialogOpen = false },
            title = { Text("Player volume") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${(volume * 100).toInt()}%")
                    Slider(
                        value = volume,
                        onValueChange = {
                            volume = it.coerceIn(0f, 1f)
                            player?.volume = volume
                            onVolumeChanged(volume)
                        },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                        ),
                    )
                }
            },
            confirmButton = { TextButton(onClick = { volumeDialogOpen = false }) { Text("Done") } },
            dismissButton = {
                TextButton(onClick = { volume = 1f; player?.volume = 1f; onVolumeChanged(1f) }) {
                    Text("Reset")
                }
            },
        )
    }
}

@Composable
private fun PlayerMenuItem(label: String, icon: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Text(icon, fontSize = 18.sp) },
        onClick = onClick,
    )
}

@Composable
private fun PlayerActionChip(
    label: String,
    description: String,
    onClick: () -> Unit,
    selected: Boolean = false,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = description },
        shape = RoundedCornerShape(13.dp),
        color = if (selected) Color(0xCC6B558A) else Color(0x66303038),
        contentColor = Color.White,
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun TransportControls(
    player: Player?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    accent: Color,
    buttonSize: Dp,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onReveal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerActionButton(
            label = "|◀",
            description = "Previous item",
            size = buttonSize,
            background = Color(0x66303038),
            foreground = Color.White,
            fontSize = 11.sp,
            onClick = { onPrevious(); onReveal() },
        )
        PlayerActionButton(
            label = "↶10",
            description = "Rewind 10 seconds",
            size = buttonSize,
            background = Color(0x66303038),
            foreground = Color.White,
            fontSize = 11.sp,
            onClick = {
                player?.seekTo((positionMs - 10_000L).coerceAtLeast(0L))
                onReveal()
            },
        )
        PlayerActionButton(
            label = if (isPlaying) "Ⅱ" else "▶",
            description = if (isPlaying) "Pause" else "Play",
            size = if (buttonSize < 44.dp) buttonSize else 52.dp,
            background = accent,
            foreground = Color(0xFF102020),
            fontSize = 22.sp,
            onClick = {
                if (player?.isPlaying == true) player.pause() else player?.play()
                onReveal()
            },
        )
        PlayerActionButton(
            label = "+10↷",
            description = "Forward 10 seconds",
            size = buttonSize,
            background = Color(0x66303038),
            foreground = Color.White,
            fontSize = 11.sp,
            onClick = {
                val target = positionMs + 10_000L
                player?.seekTo(if (durationMs > 0L) target.coerceAtMost(durationMs) else target)
                onReveal()
            },
        )
        PlayerActionButton(
            label = "▶|",
            description = "Next item",
            size = buttonSize,
            background = Color(0x66303038),
            foreground = Color.White,
            fontSize = 11.sp,
            onClick = { onNext(); onReveal() },
        )
    }
}

@Composable
private fun PlayerTimeline(
    positionMs: Long,
    durationMs: Long,
    scrubValue: Float,
    isScrubbing: Boolean,
    accent: Color,
    compact: Boolean,
    showTime: Boolean = true,
    onScrubStart: () -> Unit,
    onScrub: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
) {
    val currentFraction = if (durationMs > 0L) {
        if (isScrubbing) scrubValue else
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    Row(
        modifier = Modifier.fillMaxWidth().height(if (compact) 24.dp else 28.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showTime) {
            Text(
                text = formatPlayerTime(positionMs),
                color = Color.White.copy(alpha = 0.88f),
                fontSize = if (compact) 9.sp else 10.sp,
                maxLines = 1,
                modifier = Modifier.width(40.dp),
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(26.dp)
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        if (durationMs > 0L && size.width > 0) {
                            val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onScrubStart()
                            onScrub(fraction)
                            onScrubFinished(fraction)
                        }
                    }
                }
                .pointerInput(durationMs) {
                    var latestFraction = currentFraction
                    detectDragGestures(
                        onDragStart = { offset ->
                            if (durationMs > 0L && size.width > 0) {
                                latestFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                onScrubStart()
                                onScrub(latestFraction)
                            }
                        },
                        onDrag = { change, _ ->
                            if (durationMs > 0L && size.width > 0) {
                                latestFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                onScrub(latestFraction)
                            }
                        },
                        onDragEnd = {
                            if (durationMs > 0L) onScrubFinished(latestFraction)
                        },
                        onDragCancel = {
                            if (durationMs > 0L) onScrubFinished(latestFraction)
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier.fillMaxWidth().height(if (compact) 3.dp else 4.dp),
            ) {
                val y = size.height / 2f
                val stroke = size.height
                drawLine(
                    color = Color(0x66FFFFFF),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                if (currentFraction > 0f) {
                    val activeX = (size.width * currentFraction).coerceIn(0f, size.width)
                    drawLine(
                        color = accent,
                        start = Offset(0f, y),
                        end = Offset(activeX, y),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(
                        color = accent,
                        radius = if (isScrubbing) 4.dp.toPx() else 3.dp.toPx(),
                        center = Offset(activeX, y),
                    )
                }
            }
        }
        if (showTime) {
            Text(
                text = if (durationMs > 0L) formatPlayerTime(durationMs) else "LIVE",
                color = Color.White.copy(alpha = 0.72f),
                fontSize = if (compact) 9.sp else 10.sp,
                maxLines = 1,
                modifier = Modifier.width(44.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        }
    }
}

private data class PlayerStoryboardFrame(
    val positionMs: Long,
    val image: androidx.compose.ui.graphics.ImageBitmap?,
)

@Composable
private fun PlayerStoryboardStrip(
    player: Player?,
    durationMs: Long,
    positionMs: Long,
    compact: Boolean,
    accent: Color,
    onSeek: (Long) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val mediaItem = player?.currentMediaItem
    val uri = mediaItem?.localConfiguration?.uri
    val isVideo = mediaItem?.localConfiguration?.mimeType?.startsWith("video/") == true
    val frames by produceState(
        initialValue = emptyList<PlayerStoryboardFrame>(),
        uri,
        durationMs,
        isVideo,
    ) {
        value = if (uri == null || durationMs <= 0L || !isVideo ||
            (uri.scheme != "content" && uri.scheme != "file")
        ) {
            emptyList()
        } else {
            loadPlayerStoryboardFrames(context, uri, durationMs)
        }
    }
    if (frames.isEmpty()) return

    val activeIndex = frames.indexOfLast { it.positionMs <= positionMs }.coerceAtLeast(0)
    Row(
        modifier = Modifier.fillMaxWidth()
            .height(if (compact) 36.dp else 44.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        frames.forEachIndexed { index, frame ->
            val selected = index == activeIndex
            Surface(
                onClick = { onSeek(frame.positionMs) },
                modifier = Modifier
                    .width(if (compact) 54.dp else 66.dp)
                    .height(if (compact) 30.dp else 38.dp),
                shape = RoundedCornerShape(7.dp),
                color = if (selected) accent.copy(alpha = 0.2f) else Color(0xFF25252B),
                border = BorderStroke(
                    if (selected) 1.5.dp else 0.5.dp,
                    if (selected) accent else Color.White.copy(alpha = 0.16f),
                ),
            ) {
                Box(Modifier.fillMaxSize()) {
                    val bitmap = frame.image
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = "Seek to ${formatPlayerTime(frame.positionMs)}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize().background(Color(0xFF34343A)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = formatPlayerTime(frame.positionMs),
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 8.sp,
                            )
                        }
                    }
                    Text(
                        text = formatPlayerTime(frame.positionMs),
                        color = Color.White,
                        fontSize = 8.sp,
                        modifier = Modifier.align(Alignment.BottomStart)
                            .background(Color.Black.copy(alpha = 0.68f))
                            .padding(horizontal = 3.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}

private suspend fun loadPlayerStoryboardFrames(
    context: Context,
    uri: Uri,
    durationMs: Long,
): List<PlayerStoryboardFrame> = withContext(Dispatchers.IO) {
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        (1..6).map { index ->
            val targetMs = ((durationMs / 7L) * index)
                .coerceIn(0L, (durationMs - 1L).coerceAtLeast(0L))
            val bitmap = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        targetMs * 1_000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        144,
                        82,
                    )
                } else {
                    val original = retriever.getFrameAtTime(
                        targetMs * 1_000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    )
                    if (original == null) null else {
                        val scale = minOf(144f / original.width, 82f / original.height)
                        val width = (original.width * scale).toInt().coerceAtLeast(1)
                        val height = (original.height * scale).toInt().coerceAtLeast(1)
                        Bitmap.createScaledBitmap(original, width, height, true).also {
                            if (it !== original) original.recycle()
                        }
                    }
                }
            }.getOrNull()
            PlayerStoryboardFrame(targetMs, bitmap?.asImageBitmap())
        }
    } catch (_: Exception) {
        emptyList()
    } finally {
        runCatching { retriever.release() }
    }
}

@Composable
private fun PlayerActionButton(
    label: String,
    description: String,
    size: Dp,
    background: Color,
    foreground: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(size).semantics { contentDescription = description },
        shape = CircleShape,
        color = background,
        contentColor = foreground,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = foreground,
                fontSize = fontSize,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

private fun resizeLabel(mode: Int): String = when (mode) {
    androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "ZOOM"
    androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL -> "FILL"
    else -> "FIT"
}

private fun repeatLabel(mode: Int): String = when (mode) {
    Player.REPEAT_MODE_ALL -> "↻ ALL"
    Player.REPEAT_MODE_ONE -> "↻ ONE"
    else -> "↻"
}
