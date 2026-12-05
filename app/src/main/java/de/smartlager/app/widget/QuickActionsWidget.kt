package de.smartlager.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.LocalContext
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import de.smartlager.app.R
import de.smartlager.app.ui.ArticleListActivity
import de.smartlager.app.ui.MainActivity
import de.smartlager.app.ui.ShoppingListActivity
import de.smartlager.app.widget.layout.ToolBarButton
import de.smartlager.app.widget.layout.ToolBarLayout
import de.smartlager.app.widget.theme.SmartLagerGlanceTheme

/**
 * Homescreen Standard Toolbar widget offering quick-launch buttons for SmartLager workflows.
 */
class QuickActionsWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            SmartLagerGlanceTheme {
                WidgetContent()
            }
        }
    }

    @Composable
    private fun WidgetContent() {
        val context = LocalContext.current
        ToolBarLayout(
            appName = "SmartLager",
            appIconRes = R.drawable.ic_logo_box,
            headerButton = ToolBarButton(
                iconRes = R.drawable.ic_barcode_scan,
                contentDescription = context.getString(R.string.mode_add),
                onClick = actionStartMainWithMode(context, "ADD")
            ),
            buttons = listOf(
                ToolBarButton(
                    iconRes = R.drawable.ic_remove_box,
                    contentDescription = context.getString(R.string.mode_remove),
                    onClick = actionStartMainWithMode(context, "REMOVE")
                ),
                ToolBarButton(
                    iconRes = R.drawable.ic_add_box,
                    contentDescription = context.getString(R.string.mode_create),
                    onClick = actionStartMainWithMode(context, "CREATE")
                ),
                ToolBarButton(
                    iconRes = R.drawable.ic_inventory,
                    contentDescription = context.getString(R.string.btn_view_articles),
                    onClick = actionStartActivity<ArticleListActivity>()
                ),
                ToolBarButton(
                    iconRes = R.drawable.ic_shopping_cart,
                    contentDescription = context.getString(R.string.widget_shopping_list_open_cd),
                    onClick = actionStartActivity<ShoppingListActivity>()
                )
            )
        )
    }

    override fun onCompositionError(
        context: Context,
        glanceId: GlanceId,
        appWidgetId: Int,
        throwable: Throwable
    ) {
        val fallback = RemoteViews(context.packageName, R.layout.widget_error_fallback)
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback)
    }

    private fun actionStartMainWithMode(context: Context, mode: String) =
        actionStartActivity(
            Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_WIDGET_ACTION, mode)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        )
}

class QuickActionsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickActionsWidget()
}
