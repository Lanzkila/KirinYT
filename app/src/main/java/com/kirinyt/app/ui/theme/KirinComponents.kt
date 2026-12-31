package com.kirinyt.app.ui.theme

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import androidx.compose.ui.input.nestedscroll.nestedScroll

/** SealPlus-style Material 3 page structure, with KirinYT keeping its own brand. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KirinPage(
    title: String,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.systemBars,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            )
        }
    ) { insets ->
        Box(
            modifier = Modifier.fillMaxSize().padding(insets),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 640.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                content = content
            )
        }
    }
}

@Composable
fun KirinHeroPanel(
    title: String,
    subtitle: String,
    logoResource: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ytAccent = remember(context.applicationContext) {
        KirinHomeBrandPalette.current(context.applicationContext)
    }
    val ytStart = title.lastIndexOf("YT")
    val styledTitle = buildAnnotatedString {
        if (ytStart >= 0) {
            append(title.substring(0, ytStart))
            withStyle(SpanStyle(color = ytAccent)) {
                append(title.substring(ytStart, ytStart + 2))
            }
            append(title.substring(ytStart + 2))
        } else {
            append(title)
        }
    }
    val configuration = LocalConfiguration.current
    val isDarkTheme = (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    val heroGradient = if (isDarkTheme) {
        listOf(KirinBrand.Night, KirinBrand.Slate, Color(0xFF3C2927))
    } else {
        listOf(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.surface
        )
    }
    val heroEyebrowColor = if (isDarkTheme) KirinBrand.Jade else MaterialTheme.colorScheme.primary
    val heroTitleColor = if (isDarkTheme) Color.White else MaterialTheme.colorScheme.onSurface
    val heroSubtitleColor = if (isDarkTheme) Color(0xFFD2D9DE) else MaterialTheme.colorScheme.onSurfaceVariant

    val heroContainerColor = if (isDarkTheme) {
        Color.Transparent
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val heroBorder = if (isDarkTheme) {
        null
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }

    Card(
        modifier = modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = heroContainerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = heroBorder
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        heroGradient
                    )
                )
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MEDIA WORKSPACE",
                    color = heroEyebrowColor,
                    style = MaterialTheme.typography.labelLarge,
                    letterSpacing = 1.2.sp
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    text = styledTitle,
                    color = heroTitleColor,
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    color = heroSubtitleColor,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Spacer(Modifier.width(12.dp))
            androidx.compose.foundation.Image(
                painter = painterResource(logoResource),
                contentDescription = title,
                modifier = Modifier.size(62.dp)
            )
        }
    }
}

@Composable
fun KirinSectionHeading(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Compact reusable preference row with Kirin branding. */
@Composable
fun KirinActionCard(
    title: String,
    description: String,
    iconResource: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    onLongClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier.fillMaxWidth()
            .animateContentSize()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accent.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconResource),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "›",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 24.sp,
                fontWeight = FontWeight.Light
            )
        }
    }
}

/** Data for the compact, scrollable navigation used by download queues. */
data class KirinTabItem(
    val title: String,
    val badgeCount: Int? = null
)

private data class KirinTabIndicatorPosition(
    val left: Float,
    val width: Float
)

/**
 * Scrollable queue tabs with a springy worm underline and count badges that pop
 * when they first appear or their value changes.
 */
@Composable
fun KirinSegmentedTabs(
    items: List<KirinTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val tabPositions = remember { mutableStateMapOf<Int, KirinTabIndicatorPosition>() }
    val indicatorLeft = remember { Animatable(0f) }
    val indicatorWidth = remember { Animatable(0f) }
    var indicatorInitialized = remember { androidx.compose.runtime.mutableStateOf(false) }
    val selectedPosition = tabPositions[selectedIndex]

    LaunchedEffect(selectedIndex) {
        val target = snapshotFlow { tabPositions[selectedIndex] }
            .filterNotNull()
            .first()

        if (!indicatorInitialized.value) {
            indicatorLeft.snapTo(target.left)
            indicatorWidth.snapTo(target.width)
            indicatorInitialized.value = true
            return@LaunchedEffect
        }

        val startLeft = indicatorLeft.value
        val startWidth = indicatorWidth.value
        val contractedWidth = (startWidth * 0.48f).coerceAtLeast(1f)
        val contractedLeft = startLeft + (startWidth - contractedWidth) / 2f
        val contractedRight = contractedLeft + contractedWidth
        val targetRight = target.left + target.width
        val easing = FastOutSlowInEasing

        // First compress at the current tab before the worm starts moving.
        coroutineScope {
            launch {
                indicatorLeft.animateTo(
                    contractedLeft,
                    animationSpec = tween(durationMillis = 90, easing = easing)
                )
            }
            launch {
                indicatorWidth.animateTo(
                    contractedWidth,
                    animationSpec = tween(durationMillis = 90, easing = easing)
                )
            }
        }

        if (target.left >= contractedLeft) {
            // Moving right: the front stretches toward the destination while the tail stays put.
            indicatorWidth.animateTo(
                targetRight - contractedLeft,
                animationSpec = tween(durationMillis = 230, easing = easing)
            )
            // The tail catches up, leaving the underline exactly the width of the target tab.
            coroutineScope {
                launch {
                    indicatorLeft.animateTo(
                        target.left,
                        animationSpec = tween(durationMillis = 180, easing = easing)
                    )
                }
                launch {
                    indicatorWidth.animateTo(
                        target.width,
                        animationSpec = tween(durationMillis = 180, easing = easing)
                    )
                }
            }
        } else {
            // Moving left: the front stretches leftward while the right edge stays put.
            coroutineScope {
                launch {
                    indicatorLeft.animateTo(
                        target.left,
                        animationSpec = tween(durationMillis = 230, easing = easing)
                    )
                }
                launch {
                    indicatorWidth.animateTo(
                        contractedRight - target.left,
                        animationSpec = tween(durationMillis = 230, easing = easing)
                    )
                }
            }
            // The tail catches up from the right and restores the target tab width.
            indicatorWidth.animateTo(
                target.width,
                animationSpec = tween(durationMillis = 180, easing = easing)
            )
        }

        indicatorLeft.snapTo(target.left)
        indicatorWidth.snapTo(target.width)
    }

    val indicatorColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        Box(modifier = Modifier.wrapContentWidth()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    val selected = index == selectedIndex
                    Row(
                        modifier = Modifier
                            .onGloballyPositioned { coordinates ->
                                val position = KirinTabIndicatorPosition(
                                    left = coordinates.positionInParent().x,
                                    width = coordinates.size.width.toFloat()
                                )
                                if (tabPositions[index] != position) {
                                    tabPositions[index] = position
                                }
                            }
                            .clip(RoundedCornerShape(50))
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                onClick = { if (!selected) onSelect(index) }
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.title,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                        item.badgeCount?.takeIf { it > 0 }?.let { count ->
                            KirinTabCountBadge(
                                count = count,
                                selected = selected
                            )
                        }
                    }
                }
            }

            Canvas(modifier = Modifier.matchParentSize()) {
                if (indicatorWidth.value > 0f) {
                    val underlineHeight = 3.dp.toPx()
                    drawRoundRect(
                        color = indicatorColor,
                        topLeft = Offset(
                            x = indicatorLeft.value,
                            y = size.height - underlineHeight
                        ),
                        size = Size(
                            width = indicatorWidth.value,
                            height = underlineHeight
                        ),
                        cornerRadius = CornerRadius(underlineHeight / 2f)
                    )
                }
            }
        }
    }
}

@Composable
private fun KirinTabCountBadge(
    count: Int,
    selected: Boolean
) {
    val scale = remember { Animatable(0.72f) }

    LaunchedEffect(count) {
        scale.snapTo(0.72f)
        scale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.38f,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .clip(CircleShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surfaceContainerHighest
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = count.toString(),
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1
        )
    }
}

/**
 * Keeps one solid YT accent color for the current app process and advances the
 * persisted palette index on the next cold app launch.
 */
internal object KirinHomeBrandPalette {
    private const val PREFERENCES_NAME = "kirin_home_brand"
    private const val NEXT_COLOR_KEY = "next_yt_accent_index"

    private val colors = listOf(
        Color(0xFF2196F3), // Blue
        Color(0xFFE53935), // Red
        Color(0xFF43A047), // Green
        Color(0xFFFB8C00), // Orange
        Color(0xFF8E24AA), // Purple
        Color(0xFF00ACC1), // Cyan
        Color(0xFFD81B60), // Pink
        Color(0xFFB08A00)  // Gold
    )

    @Volatile
    private var activeColor: Color? = null

    /**
     * Advance only for a fresh MainActivity launch. Configuration recreation
     * keeps the current color; a newly opened app task advances the palette.
     */
    @Synchronized
    fun beginLaunch(context: Context, restoredInstance: Boolean) {
        if (restoredInstance) {
            if (activeColor == null) current(context)
        } else {
            activeColor = null
            current(context)
        }
    }

    fun current(context: Context): Color {
        activeColor?.let { return it }

        return synchronized(this) {
            activeColor ?: run {
                val preferences = context.applicationContext.getSharedPreferences(
                    PREFERENCES_NAME,
                    Context.MODE_PRIVATE
                )
                val index = Math.floorMod(
                    preferences.getInt(NEXT_COLOR_KEY, 0),
                    colors.size
                )
                val selectedColor = colors[index]
                preferences.edit()
                    .putInt(NEXT_COLOR_KEY, (index + 1) % colors.size)
                    .apply()
                activeColor = selectedColor
                selectedColor
            }
        }
    }
}

/** Compose replacement for the former MaterialToolbar on the Home screen. */
@Composable
fun KirinHomeHeader(
    logoResource: Int,
    isGridLayout: Boolean = false,
    onToggleLayout: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ytAccent = remember(context.applicationContext) {
        KirinHomeBrandPalette.current(context.applicationContext)
    }
    val appName = androidx.compose.ui.res.stringResource(
        id = com.kirinyt.app.R.string.app_name
    )
    val ytStart = appName.lastIndexOf("YT")
    val styledAppName = buildAnnotatedString {
        if (ytStart >= 0) {
            append(appName.substring(0, ytStart))
            withStyle(SpanStyle(color = ytAccent)) {
                append(appName.substring(ytStart, ytStart + 2))
            }
            append(appName.substring(ytStart + 2))
        } else {
            append(appName)
        }
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.foundation.Image(
            painter = painterResource(id = logoResource),
            contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            modifier = Modifier.size(32.dp)
        )
        Text(
            text = styledAppName,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.weight(1f))
        IconButton(onClick = onToggleLayout) {
            AnimatedContent(
                targetState = isGridLayout,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(190, easing = FastOutSlowInEasing)) +
                        scaleIn(initialScale = 0.84f, animationSpec = tween(190, easing = FastOutSlowInEasing))) togetherWith
                        (fadeOut(animationSpec = tween(150, easing = FastOutSlowInEasing)) +
                            scaleOut(targetScale = 0.84f, animationSpec = tween(150, easing = FastOutSlowInEasing)))
                },
                label = "Home grid and list toggle"
            ) { gridLayout ->
                androidx.compose.material3.Icon(
                    painter = painterResource(
                        id = if (gridLayout) {
                            com.kirinyt.app.R.drawable.ic_view_list_24
                        } else {
                            com.kirinyt.app.R.drawable.ic_view_grid_24
                        }
                    ),
                    contentDescription = androidx.compose.ui.res.stringResource(
                        id = if (gridLayout) {
                            com.kirinyt.app.R.string.switch_to_list
                        } else {
                            com.kirinyt.app.R.string.switch_to_grid
                        }
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
