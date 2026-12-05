package de.smartlager.app.widget.layout

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.glance.GlanceModifier
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding

/**
 * Arranges the provided [items] vertically spaced by given [spacing].
 */
@Composable
fun SpacedColumn(
    items: List<@Composable () -> Unit>,
    spacing: Dp,
    modifier: GlanceModifier = GlanceModifier.fillMaxHeight(),
) {
    val padding = spacing / 2

    Row(modifier = modifier) {
        Column(
            modifier = GlanceModifier
                .fillMaxHeight()
                .defaultWeight()
        ) {
            items.forEachIndexed { index, item ->
                val paddingModifier = when (index) {
                    0 -> GlanceModifier.padding(bottom = padding)
                    items.lastIndex -> GlanceModifier.padding(top = padding)
                    else -> GlanceModifier.padding(top = padding, bottom = padding)
                }

                Box(
                    modifier = paddingModifier
                        .fillMaxWidth()
                        .defaultWeight()
                ) {
                    item()
                }
            }
        }
    }
}

/**
 * Arranges the provided [items] horizontally spaced by given [spacing].
 */
@Composable
fun SpacedRow(
    items: List<@Composable () -> Unit>,
    spacing: Dp,
    modifier: GlanceModifier = GlanceModifier.fillMaxWidth(),
) {
    val padding = spacing / 2

    Column(modifier = modifier) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
        ) {
            items.forEachIndexed { index, item ->
                val paddingModifier = when (index) {
                    0 -> GlanceModifier.padding(end = padding)
                    items.lastIndex -> GlanceModifier.padding(start = padding)
                    else -> GlanceModifier.padding(start = padding, end = padding)
                }

                Box(
                    modifier = paddingModifier
                        .fillMaxHeight()
                        .defaultWeight()
                ) {
                    item()
                }
            }
        }
    }
}

/**
 * Arranges given [items] in a grid of up to 2 rows spaced by [spacing] in the available space.
 */
@Composable
fun TwoRowGrid(
    items: List<@Composable () -> Unit>,
    spacing: Dp,
    modifier: GlanceModifier = GlanceModifier.fillMaxSize(),
) {
    val middle = items.size / 2
    val rowOneItems = items.subList(0, middle)
    val rowTwoItems = items.subList(middle, items.size)

    Column(modifier = modifier) {
        if (rowOneItems.isNotEmpty()) {
            SpacedRow(
                items = rowOneItems,
                spacing = spacing,
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
                    .padding(bottom = spacing / 2),
            )
        }
        if (rowTwoItems.isNotEmpty()) {
            SpacedRow(
                items = rowTwoItems,
                spacing = spacing,
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(top = spacing / 2)
                    .defaultWeight()
            )
        }
    }
}
