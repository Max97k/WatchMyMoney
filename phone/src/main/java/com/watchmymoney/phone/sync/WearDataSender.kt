package com.watchmymoney.phone.sync

import android.content.Context
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.watchmymoney.model.PortfolioSnapshotDto
import com.watchmymoney.model.WearSyncConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit

class WearDataSender(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        allowSpecialFloatingPointValues = true
    }

    suspend fun sendSnapshot(snapshot: PortfolioSnapshotDto): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val jsonString = json.encodeToString(snapshot)
            val putDataMapRequest = PutDataMapRequest.create(WearSyncConstants.PATH_PORTFOLIO_SNAPSHOT).apply {
                dataMap.putString(WearSyncConstants.KEY_SNAPSHOT_JSON, jsonString)
                dataMap.putLong("timestamp", System.currentTimeMillis())
            }

            val putDataRequest = putDataMapRequest.asPutDataRequest().setUrgent()
            val task = Wearable.getDataClient(context).putDataItem(putDataRequest)
            Tasks.await(task, 10, TimeUnit.SECONDS)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
