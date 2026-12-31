package com.kirinyt.app.ui.theme

import android.content.Context
import android.util.TypedValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import androidx.core.content.ContextCompat
import com.google.android.material.R as MaterialR

/**
 * KirinYT's Compose design system.
 *
 * Colors are resolved from the active Android theme so existing accent and
 * light/dark preferences remain authoritative across legacy Views and Compose.
 */
object KirinBrand {
    val Ember = Color(0xFFE56C50)
    val Jade = Color(0xFF50BFA7)
    val Gold = Color(0xFFFFC47D)
    val Night = Color(0xFF111820)
    val Slate = Color(0xFF202B35)
    val Mist = Color(0xFFEAF0F2)
}

@Composable
fun KirinTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val darkTheme = (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val scheme = remember(context, darkTheme) {
        val primary = context.resolveThemeColor(
            MaterialR.attr.colorPrimary,
            if (darkTheme) Color(0xFFFFA58E) else KirinBrand.Ember
        )
        val onPrimary = context.resolveThemeColor(
            MaterialR.attr.colorOnPrimary,
            if (darkTheme) Color(0xFF4A160C) else Color.White
        )
        val primaryContainer = context.resolveThemeColor(
            MaterialR.attr.colorPrimaryContainer,
            if (darkTheme) Color(0xFF713326) else Color(0xFFFFDAD1)
        )
        val onPrimaryContainer = context.resolveThemeColor(
            MaterialR.attr.colorOnPrimaryContainer,
            if (darkTheme) Color(0xFFFFDAD1) else Color(0xFF3C0B04)
        )
        val secondary = context.resolveThemeColor(
            MaterialR.attr.colorSecondary,
            if (darkTheme) KirinBrand.Jade else Color(0xFF3B7568)
        )
        val onSecondary = context.resolveThemeColor(
            MaterialR.attr.colorOnSecondary,
            Color.White
        )
        val secondaryContainer = context.resolveThemeColor(
            MaterialR.attr.colorSecondaryContainer,
            if (darkTheme) Color(0xFF244F45) else Color(0xFFC8EEE4)
        )
        val onSecondaryContainer = context.resolveThemeColor(
            MaterialR.attr.colorOnSecondaryContainer,
            if (darkTheme) Color(0xFFC8EEE4) else Color(0xFF062019)
        )
        val tertiary = context.resolveThemeColor(
            MaterialR.attr.colorTertiary,
            KirinBrand.Gold
        )
        val background = context.resolveThemeColor(
            android.R.attr.colorBackground,
            if (darkTheme) KirinBrand.Night else Color(0xFFF7F8F8)
        )
        val surface = context.resolveThemeColor(
            MaterialR.attr.colorSurface,
            if (darkTheme) Color(0xFF171F27) else Color(0xFFFFFFFF)
        )
        val surfaceVariant = context.resolveThemeColor(
            MaterialR.attr.colorSurfaceVariant,
            if (darkTheme) Color(0xFF303B45) else Color(0xFFE8ECEE)
        )
        val onSurface = context.resolveThemeColor(
            MaterialR.attr.colorOnSurface,
            if (darkTheme) Color(0xFFE6EBEF) else Color(0xFF17212A)
        )
        val onSurfaceVariant = context.resolveThemeColor(
            MaterialR.attr.colorOnSurfaceVariant,
            if (darkTheme) Color(0xFFC0CAD1) else Color(0xFF4D5A63)
        )
        val outline = context.resolveThemeColor(
            MaterialR.attr.colorOutline,
            if (darkTheme) Color(0xFF64717B) else Color(0xFF89959D)
        )
        val error = context.resolveThemeColor(
            MaterialR.attr.colorError,
            Color(0xFFBA1A1A)
        )

        if (darkTheme) {
            darkColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = secondary,
                onSecondary = onSecondary,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = onSecondaryContainer,
                tertiary = tertiary,
                background = background,
                surface = surface,
                surfaceVariant = surfaceVariant,
                onBackground = onSurface,
                onSurface = onSurface,
                onSurfaceVariant = onSurfaceVariant,
                outline = outline,
                error = error,
            )
        } else {
            lightColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = secondary,
                onSecondary = onSecondary,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = onSecondaryContainer,
                tertiary = tertiary,
                background = background,
                surface = surface,
                surfaceVariant = surfaceVariant,
                onBackground = onSurface,
                onSurface = onSurface,
                onSurfaceVariant = onSurfaceVariant,
                outline = outline,
                outlineVariant = Color(0xFFC7D0D8),
                surfaceContainerLowest = surface,
                surfaceContainerLow = surface,
                surfaceContainer = Color(0xFFF2F5F8),
                surfaceContainerHigh = Color(0xFFE7EDF2),
                surfaceContainerHighest = Color(0xFFDDE5EB),
                error = error,
            )
        }
    }

    val typography = remember {
        Typography(
            displayLarge = kirinTextStyle(40.sp, 46.sp, FontWeight.SemiBold, (-0.5).sp),
            displayMedium = kirinTextStyle(34.sp, 40.sp, FontWeight.SemiBold, (-0.4).sp),
            displaySmall = kirinTextStyle(30.sp, 36.sp, FontWeight.SemiBold, (-0.3).sp),
            headlineLarge = kirinTextStyle(26.sp, 32.sp, FontWeight.SemiBold, (-0.2).sp),
            headlineMedium = kirinTextStyle(23.sp, 29.sp, FontWeight.SemiBold, (-0.1).sp),
            headlineSmall = kirinTextStyle(20.sp, 26.sp, FontWeight.SemiBold),
            titleLarge = kirinTextStyle(19.sp, 25.sp, FontWeight.SemiBold),
            titleMedium = kirinTextStyle(16.sp, 22.sp, FontWeight.SemiBold),
            titleSmall = kirinTextStyle(14.sp, 20.sp, FontWeight.SemiBold),
            bodyLarge = kirinTextStyle(16.sp, 22.sp, isBody = true),
            bodyMedium = kirinTextStyle(14.sp, 20.sp, isBody = true),
            bodySmall = kirinTextStyle(12.5.sp, 17.sp, isBody = true),
            labelLarge = kirinTextStyle(14.sp, 20.sp, FontWeight.SemiBold),
            labelMedium = kirinTextStyle(12.5.sp, 16.sp, FontWeight.Medium),
            labelSmall = kirinTextStyle(11.5.sp, 15.sp, FontWeight.Medium)
        )
    }

    val shapes = remember {
        Shapes(
            extraSmall = RoundedCornerShape(6.dp),
            small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(12.dp),
            large = RoundedCornerShape(16.dp),
            extraLarge = RoundedCornerShape(20.dp)
        )
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = typography,
        shapes = shapes,
        content = content
    )
}

private fun kirinTextStyle(
    size: androidx.compose.ui.unit.TextUnit,
    lineHeight: androidx.compose.ui.unit.TextUnit,
    weight: FontWeight = FontWeight.Normal,
    spacing: androidx.compose.ui.unit.TextUnit = 0.sp,
    isBody: Boolean = false
) = TextStyle(
    fontSize = size,
    lineHeight = lineHeight,
    fontWeight = weight,
    letterSpacing = spacing,
    fontFeatureSettings = "tnum",
    lineBreak = if (isBody) LineBreak.Paragraph else LineBreak.Heading,
    textDirection = TextDirection.Content
)

private fun Context.resolveThemeColor(attribute: Int, fallback: Color): Color {
    val value = TypedValue()
    if (!theme.resolveAttribute(attribute, value, true)) return fallback

    val resolved = if (value.resourceId != 0) {
        runCatching { ContextCompat.getColor(this, value.resourceId) }
            .getOrDefault(value.data)
    } else {
        value.data
    }
    return Color(resolved)
}
