package de.smartlager.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.currentState
import androidx.glance.state.PreferencesGlanceStateDefinition
import de.smartlager.app.R
import de.smartlager.app.core.ActionMode
import de.smartlager.app.data.repository.StockRepository
import de.smartlager.app.data.storage.LagerFileStore
import de.smartlager.app.ui.ArticleListActivity
import de.smartlager.app.ui.ShoppingListActivity
import de.smartlager.app.widget.layout.CheckListItem
import de.smartlager.app.widget.layout.CheckListLayout
import de.smartlager.app.widget.theme.SmartLagerGlanceTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Homescreen Check List widget displaying SmartLager articles at or below minimum stock.
 * Tapping the check circle adds +1 to stock directly from the home screen.
 */
class ShoppingListWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initialItems = withContext(Dispatchers.IO) {
            loadShoppingItems(context)
        }

        provideContent {
            val prefs = currentState<Preferences>()
            val revision = prefs[SmartLagerWidgetUpdater.KEY_REVISION] ?: 0
            val items by produceState(initialValue = initialItems, key1 = revision) {
                value = withContext(Dispatchers.IO) {
                    loadShoppingItems(context)
                }
            }

            SmartLagerGlanceTheme {
                WidgetContent(items = items)
            }
        }
    }

    @Composable
    private fun WidgetContent(items: List<CheckListItem>) {
        val context = LocalContext.current
        CheckListLayout(
            title = context.getString(R.string.widget_shopping_list_name),
            titleIconRes = R.drawable.ic_shopping_cart,
            titleBarActionIconRes = R.drawable.ic_add_plus,
            titleBarActionIconContentDescription = context.getString(R.string.widget_shopping_list_open_cd),
            titleBarAction = actionStartActivity(
                Intent(context, ShoppingListActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
            ),
            items = items,
            checkedItems = emptyList(),
            checkedIconRes = R.drawable.ic_check_circle,
            unCheckedIconRes = R.drawable.ic_circle_outline,
            checkButtonContentDescription = context.getString(R.string.widget_shopping_list_check_cd),
            onCheckAction = { articleId ->
                actionRunCallback<RestockOneAction>(
                    actionParametersOf(RestockOneAction.KEY_ARTICLE_ID to articleId)
                )
            },
            emptyText = context.getString(R.string.widget_shopping_list_empty),
            emptyIconRes = R.drawable.ic_no_shopping_data,
            emptyActionText = context.getString(R.string.widget_shopping_list_open_action),
            emptyActionIconRes = R.drawable.ic_inventory,
            emptyAction = actionStartActivity<ArticleListActivity>(),
            trailingActionIconRes = R.drawable.ic_chevron_right,
            trailingActionContentDescription = context.getString(R.string.widget_shopping_list_open_cd),
            trailingAction = {
                actionStartActivity(
                    Intent(context, ShoppingListActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                )
            }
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

    private fun loadShoppingItems(context: Context): List<CheckListItem> {
        val data = LagerFileStore.loadData(context.applicationContext)
        return data.articles
            .asSequence()
            .filter { it.menge <= it.minStock }
            .sortedWith(compareBy({ it.menge }, { it.name.orEmpty() }))
            .map { article ->
                val suggested = (article.minStock - article.menge + 1).coerceAtLeast(1)
                val name = article.name?.takeIf(String::isNotBlank) ?: "Unbenannter Artikel"
                CheckListItem(
                    key = article.id,
                    title = name,
                    supportingText = "Bestand: ${article.menge} / Min: ${article.minStock} · +$suggested nachfüllen"
                )
            }
            .toList()
    }
}

class RestockOneAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val articleId = parameters[KEY_ARTICLE_ID] ?: return
        val appContext = context.applicationContext

        val identifier = withContext(Dispatchers.IO) {
            val data = LagerFileStore.loadData(appContext)
            val target = data.articles.firstOrNull { it.id == articleId }
            when {
                target == null -> null
                !target.barcode.isNullOrBlank() -> target.barcode.trim()
                else -> target.id.toString()
            }
        } ?: return

        suspendCancellableCoroutine { continuation ->
            StockRepository.executeMovement(
                appContext,
                ActionMode.ADD,
                identifier,
                1,
                object : StockRepository.Callback {
                    override fun onSuccess(response: String?) {
                        if (continuation.isActive) continuation.resume(Unit)
                    }

                    override fun onError(message: String?) {
                        if (continuation.isActive) continuation.resume(Unit)
                    }
                }
            )
        }

        SmartLagerWidgetUpdater.updateShoppingListWidgets(appContext)
    }

    companion object {
        val KEY_ARTICLE_ID = ActionParameters.Key<Long>("article_id")
    }
}

class ShoppingListWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ShoppingListWidget()
}
