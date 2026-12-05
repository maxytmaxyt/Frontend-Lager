package de.smartlager.app.widget.layout

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.components.CircleIconButton
import androidx.glance.appwidget.components.Scaffold
import androidx.glance.appwidget.components.TitleBar
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.preview.ExperimentalGlancePreviewApi
import androidx.glance.preview.Preview
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import de.smartlager.app.R
import de.smartlager.app.ui.ArticleListActivity
import de.smartlager.app.ui.ShoppingListActivity
import de.smartlager.app.widget.layout.CheckListLayoutDimensions.checkListRowEndPadding
import de.smartlager.app.widget.layout.CheckListLayoutDimensions.checkListRowStartPadding
import de.smartlager.app.widget.layout.CheckListLayoutDimensions.scaffoldHorizontalPadding
import de.smartlager.app.widget.layout.CheckListLayoutDimensions.verticalItemSpacing
import de.smartlager.app.widget.layout.CheckListLayoutDimensions.widgetPadding
import de.smartlager.app.widget.layout.CheckListLayoutSize.Companion.isWiderThan
import de.smartlager.app.widget.layout.CheckListLayoutSize.Companion.showTitleBar
import de.smartlager.app.widget.layout.CheckListLayoutSize.Small
import de.smartlager.app.widget.theme.SmartLagerGlanceTheme

/**
 * Canonical Check List layout presenting items inside a [Scaffold] below a [TitleBar].
 */
@Composable
fun CheckListLayout(
    title: String,
    @DrawableRes titleIconRes: Int,
    @DrawableRes titleBarActionIconRes: Int,
    titleBarActionIconContentDescription: String,
    titleBarAction: Action,
    items: List<CheckListItem>,
    checkedItems: List<Long>,
    @DrawableRes checkedIconRes: Int,
    @DrawableRes unCheckedIconRes: Int,
    checkButtonContentDescription: String,
    onCheckAction: (Long) -> Action,
    emptyText: String,
    @DrawableRes emptyIconRes: Int,
    emptyActionText: String,
    @DrawableRes emptyActionIconRes: Int,
    emptyAction: Action,
    trailingActionIconRes: Int? = null,
    trailingActionContentDescription: String? = null,
    trailingAction: ((Long) -> Action)? = null,
) {
    val checkListLayoutSize = CheckListLayoutSize.fromLocalSize()

    val titleBar: @Composable () -> Unit = {
        TitleBar(
            startIcon = ImageProvider(titleIconRes),
            title = title.takeIf { checkListLayoutSize != Small } ?: "",
            iconColor = GlanceTheme.colors.primary,
            textColor = GlanceTheme.colors.onSurface,
            actions = {
                CircleIconButton(
                    imageProvider = ImageProvider(titleBarActionIconRes),
                    contentDescription = titleBarActionIconContentDescription,
                    contentColor = GlanceTheme.colors.secondary,
                    backgroundColor = null,
                    onClick = titleBarAction
                )
            }
        )
    }

    val scaffoldTopPadding = if (showTitleBar()) 0.dp else widgetPadding

    Scaffold(
        backgroundColor = GlanceTheme.colors.widgetBackground,
        horizontalPadding = scaffoldHorizontalPadding,
        modifier = GlanceModifier.padding(
            top = scaffoldTopPadding,
            bottom = widgetPadding
        ),
        titleBar = if (showTitleBar()) titleBar else null
    ) {
        if (items.isEmpty()) {
            NoDataContent(
                noDataIconRes = emptyIconRes,
                noDataText = emptyText,
                actionButtonText = emptyActionText,
                actionButtonIcon = emptyActionIconRes,
                actionButtonOnClick = emptyAction
            )
        } else {
            RoundedScrollingLazyColumn(
                modifier = GlanceModifier.fillMaxSize(),
                items = items,
                verticalItemsSpacing = verticalItemSpacing,
                itemIdProvider = { it.key },
                itemContentProvider = { item ->
                    CheckListItemRow(
                        item = item,
                        isChecked = checkedItems.contains(item.key),
                        checkedIconRes = checkedIconRes,
                        unCheckedIconRes = unCheckedIconRes,
                        checkButtonContentDescription = checkButtonContentDescription,
                        onCheckAction = onCheckAction,
                        trailingActionIconRes = trailingActionIconRes,
                        trailingActionContentDescription = trailingActionContentDescription,
                        trailingAction = trailingAction,
                    )
                }
            )
        }
    }
}

@Composable
private fun CheckListItemRow(
    item: CheckListItem,
    isChecked: Boolean,
    @DrawableRes checkedIconRes: Int,
    @DrawableRes unCheckedIconRes: Int,
    checkButtonContentDescription: String,
    onCheckAction: (Long) -> Action,
    @DrawableRes trailingActionIconRes: Int?,
    trailingActionContentDescription: String?,
    trailingAction: ((Long) -> Action)?,
    modifier: GlanceModifier = GlanceModifier,
) {
    val showTrailing = trailingActionIconRes != null &&
        trailingAction != null &&
        CheckListLayoutSize.fromLocalSize().isWiderThan(CheckListLayoutSize.Medium)
    val listItemEndPadding = if (showTrailing) 0.dp else checkListRowEndPadding

    ListItem(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = checkListRowStartPadding, end = listItemEndPadding),
        contentSpacing = 0.dp,
        leadingContent = {
            CircleIconButton(
                imageProvider = ImageProvider(if (isChecked) checkedIconRes else unCheckedIconRes),
                backgroundColor = null,
                contentColor = if (isChecked) GlanceTheme.colors.primary else GlanceTheme.colors.secondary,
                contentDescription = checkButtonContentDescription,
                enabled = !isChecked,
                onClick = onCheckAction(item.key)
            )
        },
        headlineContent = {
            Text(
                text = item.title,
                style = CheckListLayoutTextStyles.titleText,
                maxLines = 2,
            )
        },
        supportingContent = {
            Text(
                text = item.supportingText,
                style = CheckListLayoutTextStyles.supportingText,
                maxLines = 2,
            )
        },
        trailingContent = if (showTrailing) {
            {
                CircleIconButton(
                    imageProvider = ImageProvider(trailingActionIconRes!!),
                    backgroundColor = null,
                    contentColor = GlanceTheme.colors.secondary,
                    contentDescription = trailingActionContentDescription,
                    onClick = trailingAction!!.invoke(item.key)
                )
            }
        } else {
            null
        }
    )
}

data class CheckListItem(
    val key: Long,
    val title: String,
    val supportingText: String,
)

private enum class CheckListLayoutSize(val maxWidth: Dp) {
    Small(maxWidth = 260.dp),
    Medium(maxWidth = 304.dp),
    Large(maxWidth = 348.dp),
    XLarge(maxWidth = 396.dp),
    XXLarge(maxWidth = Dp.Infinity);

    companion object {
        @Composable
        fun fromLocalSize(): CheckListLayoutSize {
            val size = LocalSize.current
            entries.forEach {
                if (size.width < it.maxWidth) {
                    return it
                }
            }
            return XXLarge
        }

        fun CheckListLayoutSize.isWiderThan(other: CheckListLayoutSize): Boolean {
            return this.maxWidth > other.maxWidth
        }

        @Composable
        fun showTitleBar(): Boolean = LocalSize.current.height >= 180.dp
    }
}

private object CheckListLayoutTextStyles {
    val titleText: TextStyle
        @Composable get() = TextStyle(
            fontWeight = FontWeight.Medium,
            fontSize = if (CheckListLayoutSize.fromLocalSize() == Small) 14.sp else 16.sp,
            color = GlanceTheme.colors.onSurface
        )

    val supportingText: TextStyle
        @Composable get() = TextStyle(
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            color = GlanceTheme.colors.secondary
        )
}

private object CheckListLayoutDimensions {
    val widgetPadding = 12.dp
    val verticalItemSpacing = 4.dp
    val scaffoldHorizontalPadding = 0.dp
    val checkListRowStartPadding = 2.dp
    val checkListRowEndPadding = widgetPadding
}

@OptIn(ExperimentalGlancePreviewApi::class)
@Preview(widthDp = 259, heightDp = 200)
@Preview(widthDp = 303, heightDp = 200)
@Preview(widthDp = 350, heightDp = 200)
private annotation class CheckListBreakpointPreviews

@CheckListBreakpointPreviews
@SmallWidgetPreview
@MediumWidgetPreview
@LargeWidgetPreview
@Composable
private fun CheckListLayoutPreview() {
    val context = LocalContext.current
    SmartLagerGlanceTheme {
        CheckListLayout(
            title = context.getString(R.string.widget_shopping_list_name),
            titleIconRes = R.drawable.ic_shopping_cart,
            titleBarActionIconRes = R.drawable.ic_add_plus,
            titleBarActionIconContentDescription = context.getString(R.string.widget_shopping_list_open_cd),
            titleBarAction = actionStartActivity<ShoppingListActivity>(),
            items = listOf(
                CheckListItem(1L, "Vollmilch 3,5%", "Bestand: 1 / Min: 3 · Vorschlag: +3"),
                CheckListItem(2L, "Barilla Spaghetti", "Bestand: 0 / Min: 2 · Vorschlag: +3"),
            ),
            checkedItems = emptyList(),
            checkedIconRes = R.drawable.ic_check_circle,
            unCheckedIconRes = R.drawable.ic_circle_outline,
            checkButtonContentDescription = context.getString(R.string.widget_shopping_list_check_cd),
            onCheckAction = { actionStartActivity<ShoppingListActivity>() },
            emptyText = context.getString(R.string.widget_shopping_list_empty),
            emptyIconRes = R.drawable.ic_no_shopping_data,
            emptyActionText = context.getString(R.string.widget_shopping_list_open_action),
            emptyActionIconRes = R.drawable.ic_inventory,
            emptyAction = actionStartActivity<ArticleListActivity>(),
        )
    }
}
