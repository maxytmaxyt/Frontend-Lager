package de.smartlager.app.widget.layout

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.height
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.unit.ColorProvider

/**
 * A rectangular button displaying the provided icon on a background of
 * provided corner radius and colors.
 */
@Composable
fun RectangularIconButton(
    imageProvider: ImageProvider,
    onClick: Action,
    roundedCornerShape: RoundedCornerShape,
    contentDescription: String,
    iconSize: Dp,
    modifier: GlanceModifier,
    backgroundColor: ColorProvider = GlanceTheme.colors.primary,
    contentColor: ColorProvider = GlanceTheme.colors.onPrimary,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .background(backgroundColor)
            .cornerRadius(roundedCornerShape.cornerRadius)
            .semantics { this.contentDescription = contentDescription }
            .clickable(onClick)
    ) {
        Image(
            provider = imageProvider,
            contentDescription = null,
            colorFilter = ColorFilter.tint(contentColor),
            modifier = GlanceModifier.size(iconSize)
        )
    }
}

/**
 * A fixed height pill-shaped button meant to be displayed in a title bar.
 */
@Composable
fun PillShapedButton(
    iconImageProvider: ImageProvider,
    iconSize: Dp,
    backgroundColor: ColorProvider,
    contentColor: ColorProvider,
    contentDescription: String,
    onClick: Action,
    modifier: GlanceModifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .semantics { this.contentDescription = contentDescription }
            .height(48.dp)
            .clickable(onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = GlanceModifier
                .width(52.dp)
                .height(32.dp)
                .background(backgroundColor)
                .cornerRadius(RoundedCornerShape.FULL.cornerRadius)
        ) {
            Image(
                provider = iconImageProvider,
                contentDescription = null,
                colorFilter = ColorFilter.tint(contentColor),
                modifier = GlanceModifier.size(iconSize)
            )
        }
    }
}

enum class RoundedCornerShape(val cornerRadius: Dp) {
    FULL(100.dp),
    MEDIUM(16.dp),
}
