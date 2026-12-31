package com.kirinyt.app.ui.more.settings.appearance

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.preference.PreferenceManager
import com.google.android.material.color.DynamicColors
import com.kirinyt.app.R
import com.kirinyt.app.util.ThemeUtil
import java.util.Locale


private data class ThemePaletteOption(
    val value: String,
    val titleRes: Int,
    val colors: List<Color>
)

@Composable
internal fun ThemeSettingsScreen() {
    val context = LocalContext.current
    val preferences = remember(context) {
        PreferenceManager.getDefaultSharedPreferences(context)
    }

    var selectedMode by remember {
        mutableStateOf(preferences.getString("kirinyt_theme", "System") ?: "System")
    }
    var selectedAccent by remember {
        mutableStateOf(preferences.getString("theme_accent", "blue") ?: "blue")
    }
    var highContrast by remember {
        mutableStateOf(preferences.getBoolean("high_contrast", false))
    }
    var customColorArgb by remember {
        mutableStateOf(preferences.getInt("custom_theme_color", 0xFF6750A4.toInt()))
    }
    var showCustomColorDialog by remember { mutableStateOf(false) }
    var customColorHex by remember { mutableStateOf(formatHexColor(customColorArgb)) }

    val wallpaperColorsAvailable = remember { DynamicColors.isDynamicColorAvailable() }
    val palettes = remember(context, wallpaperColorsAvailable) {
        listOf(
            ThemePaletteOption(
                "Default",
                if (wallpaperColorsAvailable) R.string.material_you else R.string.defaultValue,
                listOf(
                    systemColor(context, "system_accent1_500", Color(0xFF6750A4)),
                    systemColor(context, "system_accent2_500", Color(0xFF625B71)),
                    systemColor(context, "system_accent3_500", Color(0xFF7D5260))
                )
            ),
            ThemePaletteOption("blue", R.string.blue, listOf(
                resourceColor(context, "blue_md_theme_light_primary", Color(0xFF0058CB)),
                resourceColor(context, "blue_md_theme_light_secondary", Color(0xFF575E71)),
                resourceColor(context, "blue_md_theme_light_tertiary", Color(0xFF725572))
            )),
            ThemePaletteOption("red", R.string.red, listOf(
                resourceColor(context, "red_md_theme_light_primary", Color(0xFF9F4034)),
                resourceColor(context, "red_md_theme_light_secondary", Color(0xFF775652)),
                resourceColor(context, "red_md_theme_light_tertiary", Color(0xFF705C2E))
            )),
            ThemePaletteOption("green", R.string.green, listOf(
                resourceColor(context, "green_md_theme_light_primary", Color(0xFF3E6A00)),
                resourceColor(context, "green_md_theme_light_secondary", Color(0xFF576249)),
                resourceColor(context, "green_md_theme_light_tertiary", Color(0xFF386663))
            )),
            ThemePaletteOption("purple", R.string.purple, listOf(
                resourceColor(context, "purple_md_theme_light_primary", Color(0xFF9B3489)),
                resourceColor(context, "purple_md_theme_light_secondary", Color(0xFF6F5767)),
                resourceColor(context, "purple_md_theme_light_tertiary", Color(0xFF815341))
            )),
            ThemePaletteOption("yellow", R.string.yellow, listOf(
                resourceColor(context, "yellow_md_theme_light_primary", Color(0xFFCF9B02)),
                resourceColor(context, "yellow_md_theme_light_secondary", Color(0xFF695D3F)),
                resourceColor(context, "yellow_md_theme_light_tertiary", Color(0xFF47664A))
            )),
            ThemePaletteOption("orange", R.string.orange, listOf(
                resourceColor(context, "orange_md_theme_light_primary", Color(0xFF855400)),
                resourceColor(context, "orange_md_theme_light_secondary", Color(0xFF705B41)),
                resourceColor(context, "orange_md_theme_light_tertiary", Color(0xFF53643E))
            )),
            ThemePaletteOption("monochrome", R.string.monochrome, listOf(
                resourceColor(context, "monochrome_theme_light_primary", Color(0xFF616161)),
                resourceColor(context, "monochrome_theme_light_secondary", Color(0xFF797979)),
                resourceColor(context, "monochrome_theme_light_tertiary", Color(0xFFDCDCDC))
            ))
        )
    }

    fun saveMode(value: String) {
        if (value == selectedMode) return
        selectedMode = value
        preferences.edit().putString("kirinyt_theme", value).apply()
        ThemeUtil.updateThemes()
    }

    fun saveAccent(value: String) {
        if (value == selectedAccent) return
        selectedAccent = value
        preferences.edit().putString("theme_accent", value).apply()
        ThemeUtil.updateThemes()
    }

    fun saveHighContrast(value: Boolean) {
        if (value == highContrast) return
        highContrast = value
        preferences.edit().putBoolean("high_contrast", value).apply()
        ThemeUtil.updateThemes()
    }

    fun saveCustomColor(value: Int) {
        customColorArgb = value
        selectedAccent = "custom"
        preferences.edit()
            .putInt("custom_theme_color", value)
            .putString("theme_accent", "custom")
            .apply()
        showCustomColorDialog = false
        ThemeUtil.updateThemes()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item { ThemePreviewCard() }

        item {
            ThemeSectionHeading(
                title = stringResource(R.string.theme_mode),
                subtitle = stringResource(R.string.theme_mode_desc)
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeModeCard(
                    modifier = Modifier.weight(1f),
                    title = stringResource(R.string.system),
                    selected = selectedMode == "System",
                    onClick = { saveMode("System") }
                )
                ThemeModeCard(
                    modifier = Modifier.weight(1f),
                    title = stringResource(R.string.light),
                    selected = selectedMode == "Light",
                    onClick = { saveMode("Light") }
                )
                ThemeModeCard(
                    modifier = Modifier.weight(1f),
                    title = stringResource(R.string.dark),
                    selected = selectedMode == "Dark",
                    onClick = { saveMode("Dark") }
                )
            }
        }

        item {
            ThemeSectionHeading(
                title = stringResource(R.string.theme_colors),
                subtitle = stringResource(R.string.theme_colors_desc)
            )
        }

        item {
            LazyRow(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                contentPadding = PaddingValues(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(palettes) { palette ->
                    ThemePaletteChoice(
                        title = stringResource(palette.titleRes),
                        colors = palette.colors,
                        selected = selectedAccent == palette.value,
                        onClick = { saveAccent(palette.value) }
                    )
                }
                item {
                    val customSwatch = listOf(
                        Color(customColorArgb),
                        Color(ColorUtils.blendARGB(customColorArgb, AndroidColor.WHITE, 0.34f)),
                        Color(ColorUtils.blendARGB(customColorArgb, AndroidColor.BLACK, 0.24f))
                    )
                    ThemePaletteChoice(
                        title = stringResource(R.string.custom),
                        colors = customSwatch,
                        selected = selectedAccent == "custom",
                        enabled = wallpaperColorsAvailable,
                        showEditIcon = true,
                        onClick = {
                            customColorHex = formatHexColor(customColorArgb).removePrefix("#")
                            showCustomColorDialog = true
                        }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(
                    if (wallpaperColorsAvailable) R.string.wallpaper_theme_desc
                    else R.string.preset_theme_desc
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!wallpaperColorsAvailable) {
                Text(
                    text = stringResource(R.string.custom_theme_android_12_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) }

        item {
            ThemeSectionHeading(title = stringResource(R.string.additional_settings))
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.high_contrast),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.high_contrast_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = highContrast,
                        onCheckedChange = { saveHighContrast(it) }
                    )
                }
            }
        }
    }

    if (showCustomColorDialog) {
        val parsedCustomColor = parseHexColor(customColorHex)
        AlertDialog(
            onDismissRequest = { showCustomColorDialog = false },
            title = {
                Text(stringResource(R.string.custom_theme_color))
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.custom_theme_color_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(44.dp),
                            shape = CircleShape,
                            color = Color(parsedCustomColor ?: customColorArgb),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {}
                        Text(
                            text = "#$customColorHex",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    OutlinedTextField(
                        value = customColorHex,
                        onValueChange = {
                            customColorHex = it
                                .removePrefix("#")
                                .filter { char -> char.isLetterOrDigit() }
                                .take(6)
                                .uppercase(Locale.ROOT)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.hex_color)) },
                        prefix = { Text("#") },
                        singleLine = true,
                        isError = parsedCustomColor == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        supportingText = {
                            if (parsedCustomColor == null) {
                                Text(stringResource(R.string.custom_theme_color_hex_error))
                            }
                        }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        parsedCustomColor?.let(::saveCustomColor)
                    },
                    enabled = parsedCustomColor != null
                ) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomColorDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun ThemePreviewCard() {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "KirinYT",
                style = MaterialTheme.typography.titleLarge,
                color = colors.primary
            )
            Text(
                text = stringResource(R.string.theme_preview_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(42.dp),
                    shape = RoundedCornerShape(13.dp),
                    color = colors.primaryContainer
                ) {}
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.theme_preview_video_title),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "KirinYT · 1080p",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = colors.secondaryContainer
                ) {
                    Text(
                        text = stringResource(R.string.theme_preview_ready),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        color = colors.onSecondaryContainer,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier.weight(0.55f).height(7.dp)
                        .clip(CircleShape).background(colors.primary)
                )
                Box(
                    modifier = Modifier.weight(0.25f).height(7.dp)
                        .clip(CircleShape).background(colors.secondary)
                )
                Box(
                    modifier = Modifier.weight(0.20f).height(7.dp)
                        .clip(CircleShape).background(colors.tertiary)
                )
            }
        }
    }
}

@Composable
private fun ThemeSectionHeading(title: String, subtitle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ThemeModeCard(
    modifier: Modifier,
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = modifier.selectable(
            selected = selected,
            role = Role.RadioButton,
            onClick = onClick
        ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) colors.primaryContainer else colors.surfaceContainerLow
        ),
        border = BorderStroke(
            1.dp,
            if (selected) colors.primary else colors.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 15.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = if (selected) "✓" else " ",
                color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = title,
                color = if (selected) colors.onPrimaryContainer else colors.onSurface,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ThemePaletteChoice(
    title: String,
    colors: List<Color>,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    showEditIcon: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.width(68.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier.size(52.dp)
                .clip(CircleShape)
                .selectable(
                    selected = selected,
                    enabled = enabled,
                    role = Role.RadioButton,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(colors[0], startAngle = 180f, sweepAngle = 180f, useCenter = true)
                drawArc(colors[1], startAngle = 90f, sweepAngle = 90f, useCenter = true)
                drawArc(colors[2], startAngle = 0f, sweepAngle = 90f, useCenter = true)
                if (selected) {
                    drawCircle(
                        color = scheme.primary,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
            if (selected) {
                Box(
                    modifier = Modifier.size(22.dp).background(scheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✓", color = scheme.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (showEditIcon) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomEnd).size(21.dp),
                    shape = CircleShape,
                    color = if (enabled) scheme.primary else scheme.surfaceVariant,
                    border = BorderStroke(1.dp, scheme.surface)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_edit_24),
                        contentDescription = stringResource(R.string.edit_custom_color),
                        modifier = Modifier.padding(4.dp),
                        tint = if (enabled) scheme.onPrimary else scheme.onSurfaceVariant
                    )
                }
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = when {
                !enabled -> scheme.onSurfaceVariant.copy(alpha = 0.45f)
                selected -> scheme.primary
                else -> scheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun parseHexColor(value: String): Int? {
    val hex = value.trim().removePrefix("#")
    if (hex.length != 6 || hex.any { it.digitToIntOrNull(16) == null }) return null
    return runCatching { AndroidColor.parseColor("#$hex") }.getOrNull()
}

private fun formatHexColor(color: Int): String =
    "%06X".format(Locale.ROOT, 0xFFFFFF and color)

private fun resourceColor(context: android.content.Context, name: String, fallback: Color): Color {
    val id = context.resources.getIdentifier(name, "color", context.packageName)
    return if (id == 0) fallback else runCatching { Color(context.getColor(id)) }.getOrDefault(fallback)
}

private fun systemColor(context: android.content.Context, name: String, fallback: Color): Color {
    val id = context.resources.getIdentifier(name, "color", "android")
    return if (id == 0) fallback else runCatching { Color(context.getColor(id)) }.getOrDefault(fallback)
}
