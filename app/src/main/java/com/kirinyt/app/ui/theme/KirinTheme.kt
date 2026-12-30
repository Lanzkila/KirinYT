package com.kirinyt.app.ui.theme

import android.content.Context
import android.util.TypedValue
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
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
    val darkTheme = isSystemInDarkTheme()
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
                error = error,
            )
        }
    }

    val typography = remember {
        Typography(
            displayLarge = TextStyle(
                fontSize = 34.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.8).sp
            ),
            headlineLarge = TextStyle(
                fontSize = 28.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp
            ),
            headlineMedium = TextStyle(
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.SemiBold
            ),
            titleLarge = TextStyle(
                fontSize = 18.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold
            ),
            titleMedium = TextStyle(
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold
            ),
            bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
            bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
            labelLarge = TextStyle(
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        )
    }

    val shapes = remember {
        Shapes(
            extraSmall = RoundedCornerShape(8.dp),
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(24.dp),
            extraLarge = RoundedCornerShape(30.dp)
        )
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = typography,
        shapes = shapes,
        content = content
    )
}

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
