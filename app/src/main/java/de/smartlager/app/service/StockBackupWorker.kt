package de.smartlager.app.service

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import de.smartlager.app.data.room.RoomRepository
import de.smartlager.app.data.storage.LagerBackupManager
import de.smartlager.app.data.storage.LagerFileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class StockBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            Log.d("StockBackupWorker", "Starting scheduled background backup and Room DB sync...")

            // 1. External file backup
            LagerBackupManager.backup(applicationContext)

            // 2. Room DB sync
            val data = LagerFileStore.loadData(applicationContext)
            val roomRepo = RoomRepository(applicationContext)
            roomRepo.syncFromArticles(data.articles)

            Log.d("StockBackupWorker", "Background backup and Room DB sync completed successfully.")
            Result.success()
        } catch (e: Exception) {
            Log.e("StockBackupWorker", "Error during background backup execution", e)
            Result.retry()
        }
    }
}
