package de.smartlager.app.data.storage

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException

private val Context.scanSettingsDataStore by preferencesDataStore(name = "scan_settings")

object ScanSettingsStore {
    private val defaultQuantityKey = intPreferencesKey("default_scan_quantity")
    private val defaultLocationKey = stringPreferencesKey("default_stock_location")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    interface LoadCallback {
        fun onLoaded(defaultQuantity: Int, defaultLocation: String)
    }

    @JvmStatic
    fun load(context: Context, callback: LoadCallback) {
        val appContext = context.applicationContext
        scope.launch {
            val preferences = try {
                appContext.scanSettingsDataStore.data.first()
            } catch (exception: IOException) {
                null
            }
            val quantity = preferences?.get(defaultQuantityKey)?.coerceAtLeast(1) ?: 1
            val location = preferences?.get(defaultLocationKey).orEmpty()
            mainHandler.post {
                callback.onLoaded(quantity, location)
            }
        }
    }

    @JvmStatic
    fun save(context: Context, quantity: Int, location: String) {
        val appContext = context.applicationContext
        scope.launch {
            try {
                appContext.scanSettingsDataStore.edit { preferences ->
                    preferences[defaultQuantityKey] = quantity.coerceAtLeast(1)
                    preferences[defaultLocationKey] = location.trim()
                }
            } catch (exception: IOException) {
                // Keep scanning available if settings storage is temporarily unavailable.
            }
        }
    }
}