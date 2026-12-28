package com.kirinyt.app.ui.player

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Player
import kotlinx.coroutines.delay

/**
 * KirinYT's native Media3 chrome with eight selectable presentations.
 * The player, queue and session remain owned by Media3; only this overlay changes layout.
 */
@Composable
internal fun KirinPlayerChrome(
    player: Player?,
    style: PlayerStyle,
    onOpenStylePicker: () -> Unit,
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

    LaunchedEffect(player) {
        if (player != null) {
            while (true) {
                positionMs = player.currentPosition.coerceAtLeast(0L)
                val duration = player.duration
                durationMs = if (duration != C.TIME_UNSET && duration > 0L) duration else 0L
                isPlaying = player.isPlaying
                title = player.currentMediaItem?.mediaMetadata?.title?.toString()
                    ?.takeIf { it.isNotBlank() } ?: "Nothing playing"
                delay(400)
            }
        }
    }

    LaunchedEffect(isPlaying, controlsVisible, isScrubbing) {
        if (isPlaying && controlsVisible && !isScrubbing) {
            delay(3_500)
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

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
    ) {
        val compact = maxHeight < 250.dp
        val buttonSize = if (compact) 40.dp else 48.dp
        val currentPosition = if (isScrubbing) {
            (scrubValue * durationMs).toLong().coerceAtLeast(0L)
        } else {
            positionMs
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Transparent)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { controlsVisible = !controlsVisible },
        )

        if (controlsVisible) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xB8000000), Color.Transparent),
                        ),
                    )
                    .padding(horizontal = 12.dp, vertical = if (compact) 4.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = if (compact) 12.sp else 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = onOpenStylePicker,
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = 0.25f),
                    contentColor = Color.White,
                ) {
                    Text(
                        text = "STYLE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            when (style) {
                PlayerStyle.STORYBOARD -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        PlayerTimeline(
                            positionMs = currentPosition,
                            durationMs = durationMs,
                            scrubValue = scrubValue,
                            isScrubbing = isScrubbing,
                            accent = accent,
                            compact = compact,
                            onScrubStart = { isScrubbing = true },
                            onScrub = { scrubValue = it },
                            onScrubFinished = {
                                if (durationMs > 0L) player?.seekTo((scrubValue * durationMs).toLong())
                                isScrubbing = false
                            },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            repeat(5) { index ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(3.dp)
                                        .background(
                                            if (index == 0) accent else Color(0x665B526E),
                                            RoundedCornerShape(4.dp),
                                        ),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) {
                            TransportControls(player, isPlaying, positionMs, durationMs, accent, buttonSize)
                        }
                    }
                }

                PlayerStyle.CINEMA -> {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(0.95f)
                            .padding(bottom = 10.dp),
                        shape = RoundedCornerShape(26.dp),
                        color = Color(0xE51D1D23),
                        contentColor = Color.White,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            PlayerTimeline(
                                positionMs = currentPosition,
                                durationMs = durationMs,
                                scrubValue = scrubValue,
                                isScrubbing = isScrubbing,
                                accent = accent,
                                compact = compact,
                                onScrubStart = { isScrubbing = true },
                                onScrub = { scrubValue = it },
                                onScrubFinished = {
                                    if (durationMs > 0L) player?.seekTo((scrubValue * durationMs).toLong())
                                    isScrubbing = false
                                },
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                TransportControls(player, isPlaying, positionMs, durationMs, accent, buttonSize)
                            }
                        }
                    }
                }

                PlayerStyle.YOUTUBE -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color(0x99000000))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        PlayerTimeline(
                            positionMs = currentPosition,
                            durationMs = durationMs,
                            scrubValue = scrubValue,
                            isScrubbing = isScrubbing,
                            accent = accent,
                            compact = compact,
                            onScrubStart = { isScrubbing = true },
                            onScrub = { scrubValue = it },
                            onScrubFinished = {
                                if (durationMs > 0L) player?.seekTo((scrubValue * durationMs).toLong())
                                isScrubbing = false
                            },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TransportControls(player, isPlaying, positionMs, durationMs, accent, buttonSize)
                        }
                    }
                }

                PlayerStyle.FOCUS -> {
                    Surface(
                        modifier = Modifier.align(Alignment.Center),
                        shape = RoundedCornerShape(30.dp),
                        color = Color(0x99505A63),
                    ) {
                        TransportControls(
                            player,
                            isPlaying,
                            positionMs,
                            durationMs,
                            accent,
                            buttonSize,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                    ) {
                        PlayerTimeline(
                            positionMs = currentPosition,
                            durationMs = durationMs,
                            scrubValue = scrubValue,
                            isScrubbing = isScrubbing,
                            accent = accent,
                            compact = compact,
                            onScrubStart = { isScrubbing = true },
                            onScrub = { scrubValue = it },
                            onScrubFinished = {
                                if (durationMs > 0L) player?.seekTo((scrubValue * durationMs).toLong())
                                isScrubbing = false
                            },
                        )
                    }
                }

                PlayerStyle.BROWSER_CINEMA -> {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(0.96f)
                            .padding(bottom = 8.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xE51D1D23),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (durationMs > 0L) {
                                        "${formatPlayerTime(currentPosition)} / ${formatPlayerTime(durationMs)}"
                                    } else {
                                        formatPlayerTime(currentPosition)
                                    },
                                    color = Color.White.copy(alpha = 0.82f),
                                    fontSize = 10.sp,
                                )
                                TransportControls(player, isPlaying, positionMs, durationMs, accent, buttonSize)
                            }
                            PlayerTimeline(
                                positionMs = currentPosition,
                                durationMs = durationMs,
                                scrubValue = scrubValue,
                                isScrubbing = isScrubbing,
                                accent = accent,
                                compact = compact,
                                showTime = false,
                                onScrubStart = { isScrubbing = true },
                                onScrub = { scrubValue = it },
                                onScrubFinished = {
                                    if (durationMs > 0L) player?.seekTo((scrubValue * durationMs).toLong())
                                    isScrubbing = false
                                },
                            )
                        }
                    }
                }

                PlayerStyle.MINIMAL -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        PlayerActionButton(
                            label = if (isPlaying) "Ⅱ" else "▶",
                            description = if (isPlaying) "Pause" else "Play",
                            size = if (compact) 58.dp else 72.dp,
                            background = accent.copy(alpha = 0.88f),
                            foreground = Color(0xFF102020),
                            fontSize = 28.sp,
                        ) {
                            if (player?.isPlaying == true) player.pause() else player?.play()
                        }
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color(0x66000000))
                            .padding(horizontal = 18.dp, vertical = 4.dp),
                    ) {
                        PlayerTimeline(
                            positionMs = currentPosition,
                            durationMs = durationMs,
                            scrubValue = scrubValue,
                            isScrubbing = isScrubbing,
                            accent = accent,
                            compact = compact,
                            onScrubStart = { isScrubbing = true },
                            onScrub = { scrubValue = it },
                            onScrubFinished = {
                                if (durationMs > 0L) player?.seekTo((scrubValue * durationMs).toLong())
                                isScrubbing = false
                            },
                        )
                    }
                }

                PlayerStyle.GLASS -> {
                    if (isLandscape) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 12.dp),
                            shape = RoundedCornerShape(28.dp),
                            color = Color(0x995B6670),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                TransportControls(
                                    player,
                                    isPlaying,
                                    positionMs,
                                    durationMs,
                                    accent,
                                    buttonSize,
                                    vertical = true,
                                )
                            }
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                        ) {
                            PlayerTimeline(
                                positionMs = currentPosition,
                                durationMs = durationMs,
                                scrubValue = scrubValue,
                                isScrubbing = isScrubbing,
                                accent = accent,
                                compact = compact,
                                onScrubStart = { isScrubbing = true },
                                onScrub = { scrubValue = it },
                                onScrubFinished = {
                                    if (durationMs > 0L) player?.seekTo((scrubValue * durationMs).toLong())
                                    isScrubbing = false
                                },
                            )
                        }
                    } else {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp),
                            shape = RoundedCornerShape(28.dp),
                            color = Color(0x995B6670),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                PlayerTimeline(
                                    positionMs = currentPosition,
                                    durationMs = durationMs,
                                    scrubValue = scrubValue,
                                    isScrubbing = isScrubbing,
                                    accent = accent,
                                    compact = compact,
                                    onScrubStart = { isScrubbing = true },
                                    onScrub = { scrubValue = it },
                                    onScrubFinished = {
                                        if (durationMs > 0L) player?.seekTo((scrubValue * durationMs).toLong())
                                        isScrubbing = false
                                    },
                                )
                                TransportControls(
                                    player,
                                    isPlaying,
                                    positionMs,
                                    durationMs,
                                    accent,
                                    buttonSize,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }

                PlayerStyle.STUDIO -> {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(if (isLandscape) 0.78f else 1f)
                            .padding(bottom = 8.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xDD192338),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = if (durationMs > 0L) {
                                    "${formatPlayerTime(currentPosition)}  /  ${formatPlayerTime(durationMs)}"
                                } else {
                                    "LIVE"
                                },
                                color = Color(0xFFB7D2FF),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            PlayerTimeline(
                                positionMs = currentPosition,
                                durationMs = durationMs,
                                scrubValue = scrubValue,
                                isScrubbing = isScrubbing,
                                accent = accent,
                                compact = compact,
                                showTime = false,
                                onScrubStart = { isScrubbing = true },
                                onScrub = { scrubValue = it },
                                onScrubFinished = {
                                    if (durationMs > 0L) player?.seekTo((scrubValue * durationMs).toLong())
                                    isScrubbing = false
                                },
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                TransportControls(player, isPlaying, positionMs, durationMs, accent, buttonSize)
                            }
                        }
                    }
                }
            }
        }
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
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
) {
    val rewind: () -> Unit = {
        player?.seekTo((positionMs - 10_000L).coerceAtLeast(0L))
    }
    val forward: () -> Unit = {
        val target = positionMs + 10_000L
        player?.seekTo(if (durationMs > 0L) target.coerceAtMost(durationMs) else target)
    }
    val content: @Composable () -> Unit = {
        PlayerActionButton(
            label = "↶10",
            description = "Rewind 10 seconds",
            size = buttonSize,
            background = Color(0x66303038),
            foreground = Color.White,
            fontSize = 11.sp,
            onClick = rewind,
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
            },
        )
        PlayerActionButton(
            label = "+10↷",
            description = "Forward 10 seconds",
            size = buttonSize,
            background = Color(0x66303038),
            foreground = Color.White,
            fontSize = 11.sp,
            onClick = forward,
        )
    }
    if (vertical) {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) { content() }
    } else {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { content() }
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
    onScrubFinished: () -> Unit,
) {
    Column {
        Slider(
            value = if (isScrubbing) scrubValue else playerProgress(positionMs, durationMs),
            onValueChange = {
                onScrubStart()
                onScrub(it)
            },
            onValueChangeFinished = onScrubFinished,
            enabled = durationMs > 0L,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Color(0x66FFFFFF),
                disabledThumbColor = Color(0x99FFFFFF),
                disabledActiveTrackColor = Color(0x55FFFFFF),
                disabledInactiveTrackColor = Color(0x33FFFFFF),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 24.dp else 28.dp),
        )
        if (showTime) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatPlayerTime(positionMs),
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 10.sp,
                )
                Text(
                    text = if (durationMs > 0L) formatPlayerTime(durationMs) else "LIVE",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 10.sp,
                )
            }
        }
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
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(size).semantics { contentDescription = description },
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
