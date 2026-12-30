package com.kirinyt.app.ui.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kirinyt.app.R
import com.kirinyt.app.ui.theme.KirinActionCard
import com.kirinyt.app.ui.theme.KirinHeroPanel
import com.kirinyt.app.ui.theme.KirinPage
import com.kirinyt.app.ui.theme.KirinSectionHeading

internal data class KirinMoreAction(
    val title: String,
    val description: String,
    val iconResource: Int,
    val accent: androidx.compose.ui.graphics.Color,
    val onLongClick: (() -> Unit)? = null,
    val onClick: () -> Unit
)

internal data class KirinMoreSection(
    val title: String,
    val subtitle: String,
    val actions: List<KirinMoreAction>
)

@Composable
internal fun KirinMoreScreen(sections: List<KirinMoreSection>) {
    KirinPage {
        KirinHeroPanel(
            title = "KirinYT",
            subtitle = "Downloads, playback and media tools in one place.",
            logoResource = R.drawable.kirinyt_readme_logo
        )

        sections.filter { it.actions.isNotEmpty() }.forEach { section ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KirinSectionHeading(
                    title = section.title,
                    subtitle = section.subtitle
                )
                section.actions.forEach { action ->
                    KirinActionCard(
                        title = action.title,
                        description = action.description,
                        iconResource = action.iconResource,
                        accent = action.accent,
                        onClick = action.onClick,
                        onLongClick = action.onLongClick
                    )
                }
            }
        }

        Text(
            text = "KIRINYT  •  BUILT FOR YOUR MEDIA",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
