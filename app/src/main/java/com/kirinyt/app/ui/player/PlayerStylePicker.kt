package com.kirinyt.app.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Eight player previews adapted from the KVideo style picker. */
@Composable
internal fun PlayerStylePickerSheet(
    selectedStyle: PlayerStyle,
    onSelect: (PlayerStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 680.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Player design",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = "Choose how the playback controls look.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(PlayerStyle.entries, key = PlayerStyle::key) { style ->
                val selected = style == selectedStyle
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(style) },
                    shape = RoundedCornerShape(18.dp),
                    border = CardDefaults.outlinedCardBorder(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.54f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PlayerStylePreview(
                            style = style,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(88.dp),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = style.title,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = style.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            RadioButton(
                                selected = selected,
                                onClick = { onSelect(style) },
                            )
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun PlayerStylePreview(
    style: PlayerStyle,
    modifier: Modifier = Modifier,
) {
    val accent = when (style) {
        PlayerStyle.STUDIO -> Color(0xFF9EC5FF)
        PlayerStyle.STORYBOARD, PlayerStyle.CINEMA -> Color(0xFFD0B4FF)
        else -> Color(0xFF60E5CE)
    }
    Canvas(modifier = modifier) {
        drawRoundRect(
            color = Color(0xFF17212A),
            size = size,
            cornerRadius = CornerRadius(14.dp.toPx()),
        )
        drawRoundRect(
            color = Color(0x443F5360),
            topLeft = Offset(size.width * 0.035f, size.height * 0.09f),
            size = Size(size.width * 0.93f, size.height * 0.82f),
            cornerRadius = CornerRadius(12.dp.toPx()),
        )
        val cx = size.width / 2f
        val cy = size.height * 0.46f
        when (style) {
            PlayerStyle.STORYBOARD -> {
                drawCircle(accent, size.minDimension * 0.12f, Offset(cx, cy))
                drawRoundRect(
                    accent,
                    Offset(size.width * 0.05f, size.height * 0.75f),
                    Size(size.width * 0.42f, 3.dp.toPx()),
                    CornerRadius(2.dp.toPx()),
                )
                repeat(6) { index ->
                    drawRoundRect(
                        color = Color(0xFF5B526E),
                        topLeft = Offset(size.width * (0.05f + index * 0.15f), size.height * 0.83f),
                        size = Size(size.width * 0.12f, size.height * 0.1f),
                        cornerRadius = CornerRadius(4.dp.toPx()),
                    )
                }
            }
            PlayerStyle.CINEMA -> {
                drawRoundRect(
                    Color(0xCC262430),
                    Offset(size.width * 0.06f, size.height * 0.62f),
                    Size(size.width * 0.88f, size.height * 0.27f),
                    CornerRadius(12.dp.toPx()),
                )
                drawRoundRect(
                    accent,
                    Offset(size.width * 0.1f, size.height * 0.76f),
                    Size(size.width * 0.45f, 3.dp.toPx()),
                    CornerRadius(2.dp.toPx()),
                )
            }
            PlayerStyle.YOUTUBE -> {
                drawRoundRect(
                    accent,
                    Offset(size.width * 0.05f, size.height * 0.76f),
                    Size(size.width * 0.9f, 2.dp.toPx()),
                    CornerRadius(2.dp.toPx()),
                )
                drawCircle(Color.White, 5.dp.toPx(), Offset(size.width * 0.1f, size.height * 0.84f))
                drawRoundRect(
                    Color(0x88303038),
                    Offset(size.width * 0.7f, size.height * 0.81f),
                    Size(size.width * 0.22f, size.height * 0.12f),
                    CornerRadius(8.dp.toPx()),
                )
            }
            PlayerStyle.FOCUS -> {
                drawRoundRect(
                    Color(0x994A5660),
                    Offset(cx - size.width * 0.17f, cy - 10.dp.toPx()),
                    Size(size.width * 0.34f, 22.dp.toPx()),
                    CornerRadius(18.dp.toPx()),
                )
                drawCircle(accent, 8.dp.toPx(), Offset(cx, cy))
                drawRoundRect(
                    accent,
                    Offset(size.width * 0.05f, size.height * 0.78f),
                    Size(size.width * 0.9f, 2.dp.toPx()),
                    CornerRadius(2.dp.toPx()),
                )
            }
            PlayerStyle.BROWSER_CINEMA -> {
                drawRoundRect(
                    Color(0xE51D1D23),
                    Offset(size.width * 0.04f, size.height * 0.59f),
                    Size(size.width * 0.92f, size.height * 0.31f),
                    CornerRadius(14.dp.toPx()),
                )
                drawCircle(accent, 9.dp.toPx(), Offset(cx, size.height * 0.74f))
                drawRoundRect(
                    accent,
                    Offset(size.width * 0.12f, size.height * 0.83f),
                    Size(size.width * 0.76f, 2.dp.toPx()),
                    CornerRadius(2.dp.toPx()),
                )
            }
            PlayerStyle.MINIMAL -> {
                drawCircle(accent, size.minDimension * 0.17f, Offset(cx, cy))
                drawRoundRect(
                    Color.White,
                    Offset(size.width * 0.05f, size.height * 0.84f),
                    Size(size.width * 0.9f, 2.dp.toPx()),
                    CornerRadius(2.dp.toPx()),
                )
            }
            PlayerStyle.GLASS -> {
                drawRoundRect(
                    Color(0x665B6670),
                    Offset(size.width * 0.05f, size.height * 0.68f),
                    Size(size.width * 0.9f, size.height * 0.22f),
                    CornerRadius(18.dp.toPx()),
                )
                drawCircle(accent, 10.dp.toPx(), Offset(cx, cy))
                drawRoundRect(
                    Color(0x995B6670),
                    Offset(size.width * 0.9f, size.height * 0.25f),
                    Size(size.width * 0.05f, size.height * 0.42f),
                    CornerRadius(8.dp.toPx()),
                )
            }
            PlayerStyle.STUDIO -> {
                drawRoundRect(
                    Color(0xDD192338),
                    Offset(size.width * 0.04f, size.height * 0.58f),
                    Size(size.width * 0.92f, size.height * 0.32f),
                    CornerRadius(12.dp.toPx()),
                )
                drawRoundRect(
                    Color(0xFF9EC5FF),
                    Offset(size.width * 0.1f, size.height * 0.68f),
                    Size(size.width * 0.18f, 4.dp.toPx()),
                    CornerRadius(2.dp.toPx()),
                )
                drawRoundRect(
                    accent,
                    Offset(size.width * 0.1f, size.height * 0.8f),
                    Size(size.width * 0.56f, 3.dp.toPx()),
                    CornerRadius(2.dp.toPx()),
                )
            }
        }
    }
}
