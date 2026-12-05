package de.smartlager.app.widget.layout

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.components.Scaffold
import androidx.glance.appwidget.components.TitleBar
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.preview.ExperimentalGlancePreviewApi
import androidx.glance.preview.Preview
import de.smartlager.app.R
import de.smartlager.app.ui.ArticleListActivity
import de.smartlager.app.ui.MainActivity
import de.smartlager.app.ui.ShoppingListActivity
import de.smartlager.app.widget.layout.ToolBarLayoutDimens.iconSize
import de.smartlager.app.widget.layout.ToolBarLayoutDimens.itemsSpacing
import de.smartlager.app.widget.layout.ToolBarLayoutDimens.minButtonSize
import de.smartlager.app.widget.layout.ToolBarLayoutDimens.widgetPadding
import de.smartlager.app.widget.layout.ToolBarLayoutSize.Companion.canShowHeaderTitle
import de.smartlager.app.widget.layout.ToolBarLayoutSize.Companion.canUseFilledButtons
import de.smartlager.app.widget.layout.ToolBarLayoutSize.Companion.numberOfContentButtonsInTwoRowGrid
import de.smartlager.app.widget.layout.ToolBarLayoutSize.Companion.numberOfItemsThatFit
import de.smartlager.app.widget.layout.ToolBarLayoutSize.HeaderTwoRowGrid
import de.smartlager.app.widget.layout.ToolBarLayoutSize.HorizontalRow
import de.smartlager.app.widget.layout.ToolBarLayoutSize.TwoRowGrid
import de.smartlager.app.widget.layout.ToolBarLayoutSize.VerticalColumn
import de.smartlager.app.widget.theme.SmartLagerGlanceTheme

/**
 * Canonical Standard Toolbar layout presenting a brand icon, a prominent featured action,
 * and 4 additional quick-access actions across responsive breakpoints.
 */
@Composable
fun ToolBarLayout(
    appName: String,
    @DrawableRes appIconRes: Int,
    headerButton: ToolBarButton,
    buttons: List<ToolBarButton>,
) {
    val appIconItem: @Composable () -> Unit = {
        FluidHeaderAppIcon(iconRes = appIconRes)
    }
    val headerButtonItem: @Composable () -> Unit = {
        FluidHeaderIconButton(button = headerButton)
    }

    val header: @Composable () -> Unit = {
        Header(
            appIconRes = appIconRes,
            actionButton = headerButton,
            title = if (canShowHeaderTitle()) appName else "",
        )
    }

    val buttonItems: List<@Composable () -> Unit> =
        buttons.map { { FluidContentIconButton(it, filled = canUseFilledButtons()) } }

    when (val layoutSize = ToolBarLayoutSize.fromLocalSize()) {
        HorizontalRow, VerticalColumn -> {
            Scaffold(
                backgroundColor = GlanceTheme.colors.widgetBackground,
                modifier = GlanceModifier.padding(vertical = widgetPadding),
                horizontalPadding = widgetPadding,
            ) {
                val horizontal = layoutSize == HorizontalRow
                val numberOfItems = numberOfItemsThatFit(
                    horizontal = horizontal,
                    minItemSize = minButtonSize,
                    spacing = itemsSpacing
                )
                val allItems = listOf(appIconItem, headerButtonItem) + buttonItems
                val finalItems = allItems.take(numberOfItems)

                if (horizontal) {
                    SpacedRow(
                        items = finalItems,
                        spacing = itemsSpacing,
                        modifier = GlanceModifier.fillMaxSize()
                    )
                } else {
                    SpacedColumn(
                        items = finalItems,
                        spacing = itemsSpacing,
                        modifier = GlanceModifier.fillMaxSize()
                    )
                }
            }
        }

        TwoRowGrid -> {
            val contentButtonsToShow = buttonItems.take(numberOfContentButtonsInTwoRowGrid())

            Scaffold(
                backgroundColor = GlanceTheme.colors.widgetBackground,
                modifier = GlanceModifier.padding(vertical = widgetPadding),
                horizontalPadding = widgetPadding
            ) {
                TwoRowGrid(
                    items = listOf(appIconItem, headerButtonItem) + contentButtonsToShow,
                    spacing = itemsSpacing,
                    modifier = GlanceModifier.fillMaxSize(),
                )
            }
        }

        HeaderTwoRowGrid -> {
            Scaffold(
                backgroundColor = GlanceTheme.colors.widgetBackground,
                modifier = GlanceModifier.padding(bottom = widgetPadding),
                horizontalPadding = widgetPadding,
                titleBar = header,
            ) {
                TwoRowGrid(
                    items = buttonItems,
                    spacing = itemsSpacing,
                    modifier = GlanceModifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun Header(
    appIconRes: Int,
    title: String,
    actionButton: ToolBarButton,
) {
    TitleBar(
        startIcon = ImageProvider(appIconRes),
        title = title,
        iconColor = GlanceTheme.colors.primary,
        textColor = GlanceTheme.colors.onSurface,
        actions = {
            PillShapedButton(
                iconImageProvider = ImageProvider(actionButton.iconRes),
                contentDescription = actionButton.contentDescription,
                iconSize = iconSize,
                backgroundColor = if (canUseFilledButtons()) {
                    GlanceTheme.colors.primary
                } else {
                    androidx.glance.color.ColorProvider(Color.Transparent, Color.Transparent)
                },
                contentColor = if (canUseFilledButtons()) {
                    GlanceTheme.colors.onPrimary
                } else {
                    GlanceTheme.colors.primary
                },
                onClick = actionButton.onClick,
                modifier = GlanceModifier.padding(end = widgetPadding)
            )
        }
    )
}

@Composable
private fun FluidHeaderAppIcon(@DrawableRes iconRes: Int) {
    Box(
        modifier = GlanceModifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Image(
            provider = ImageProvider(iconRes),
            contentDescription = null,
            modifier = GlanceModifier.size(iconSize),
            colorFilter = ColorFilter.tint(GlanceTheme.colors.primary)
        )
    }
}

@Composable
private fun FluidHeaderIconButton(button: ToolBarButton) {
    RectangularIconButton(
        imageProvider = ImageProvider(button.iconRes),
        contentDescription = button.contentDescription,
        contentColor = if (canUseFilledButtons()) {
            GlanceTheme.colors.onPrimary
        } else {
            GlanceTheme.colors.onSecondaryContainer
        },
        backgroundColor = if (canUseFilledButtons()) {
            GlanceTheme.colors.primary
        } else {
            androidx.glance.color.ColorProvider(Color.Transparent, Color.Transparent)
        },
        roundedCornerShape = RoundedCornerShape.FULL,
        iconSize = iconSize,
        modifier = GlanceModifier.fillMaxSize(),
        onClick = button.onClick
    )
}

@Composable
private fun FluidContentIconButton(button: ToolBarButton, filled: Boolean = true) {
    RectangularIconButton(
        imageProvider = ImageProvider(button.iconRes),
        contentDescription = button.contentDescription,
        iconSize = iconSize,
        roundedCornerShape = RoundedCornerShape.MEDIUM,
        backgroundColor = if (filled) {
            GlanceTheme.colors.secondaryContainer
        } else {
            androidx.glance.color.ColorProvider(Color.Transparent, Color.Transparent)
        },
        contentColor = GlanceTheme.colors.onSecondaryContainer,
        onClick = button.onClick,
        modifier = GlanceModifier.fillMaxSize()
    )
}

data class ToolBarButton(
    @DrawableRes val iconRes: Int,
    val contentDescription: String,
    val onClick: Action,
)

private enum class ToolBarLayoutSize {
    HorizontalRow,
    VerticalColumn,
    TwoRowGrid,
    HeaderTwoRowGrid;

    companion object {
        @Composable
        fun fromLocalSize(): ToolBarLayoutSize {
            val size = LocalSize.current
            val height = size.height
            val width = size.width

            return if (height < 128.dp) {
                HorizontalRow
            } else if (width < 128.dp) {
                VerticalColumn
            } else if (height < 172.dp) {
                TwoRowGrid
            } else {
                HeaderTwoRowGrid
            }
        }

        @Composable
        fun canUseFilledButtons(): Boolean {
            val localSize = LocalSize.current
            return localSize.height >= 72.dp && localSize.width >= 72.dp
        }

        @Composable
        fun numberOfItemsThatFit(
            horizontal: Boolean,
            minItemSize: Dp,
            spacing: Dp,
        ): Int {
            val size = if (horizontal) LocalSize.current.width else LocalSize.current.height
            val normalizedWidth: Dp = size + spacing
            val normalizedButtonWidth: Dp = minItemSize + spacing
            return (normalizedWidth / normalizedButtonWidth).toInt()
        }

        @Composable
        fun numberOfContentButtonsInTwoRowGrid() =
            if (LocalSize.current.width >= 240.dp) 4 else 2

        @Composable
        fun canShowHeaderTitle() =
            LocalSize.current.width >= 240.dp && LocalSize.current.height >= 172.dp
    }
}

private object ToolBarLayoutDimens {
    val minButtonSize = 48.dp
    val widgetPadding = 12.dp
    val itemsSpacing = 8.dp
    val iconSize = 24.dp
}

@OptIn(ExperimentalGlancePreviewApi::class)
@Preview(widthDp = 56, heightDp = 56)
@Preview(widthDp = 128, heightDp = 48)
@Preview(widthDp = 128, heightDp = 72)
@Preview(widthDp = 296, heightDp = 48)
@Preview(widthDp = 296, heightDp = 72)
@Preview(widthDp = 72, heightDp = 228)
@Preview(widthDp = 128, heightDp = 128)
@Preview(widthDp = 296, heightDp = 128)
@Preview(widthDp = 128, heightDp = 228)
@Preview(widthDp = 240, heightDp = 228)
@Composable
private fun ToolbarPreview() {
    SmartLagerGlanceTheme {
        ToolBarLayout(
            appName = "SmartLager",
            appIconRes = R.drawable.ic_logo_box,
            headerButton = ToolBarButton(
                iconRes = R.drawable.ic_barcode_scan,
                contentDescription = "Wareneingang",
                onClick = actionStartActivity<MainActivity>()
            ),
            buttons = listOf(
                ToolBarButton(
                    iconRes = R.drawable.ic_remove_box,
                    contentDescription = "Warenausgang",
                    onClick = actionStartActivity<MainActivity>()
                ),
                ToolBarButton(
                    iconRes = R.drawable.ic_add_box,
                    contentDescription = "Ohne Barcode",
                    onClick = actionStartActivity<MainActivity>()
                ),
                ToolBarButton(
                    iconRes = R.drawable.ic_inventory,
                    contentDescription = "Bestandsliste",
                    onClick = actionStartActivity<ArticleListActivity>()
                ),
                ToolBarButton(
                    iconRes = R.drawable.ic_shopping_cart,
                    contentDescription = "Einkaufsliste",
                    onClick = actionStartActivity<ShoppingListActivity>()
                )
            )
        )
    }
}
