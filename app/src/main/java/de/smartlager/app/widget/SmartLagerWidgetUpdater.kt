package de.smartlager.app.widget

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Coordinates Glance widget state updates whenever local .lager inventory data changes.
 */
object SmartLagerWidgetUpdater {
    private const val TAG = "SmartLagerWidgetUpdater"
    val KEY_REVISION = intPreferencesKey("widget_revision")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @JvmStatic
    fun notifyDataChanged(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            updateShoppingListWidgets(appContext)
        }
    }

    suspend fun updateShoppingListWidgets(context: Context) {
        try {
            val manager = GlanceAppWidgetManager(context)
            val glanceIds = manager.getGlanceIds(ShoppingListWidget::class.java)
            if (glanceIds.isEmpty()) return
            val widget = ShoppingListWidget()
            for (glanceId in glanceIds) {
                updateAppWidgetState(context, glanceId) { prefs ->
                    prefs[KEY_REVISION] = (prefs[KEY_REVISION] ?: 0) + 1
                }
                widget.update(context, glanceId)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to update Glance widgets", e)
        }
    }
}
