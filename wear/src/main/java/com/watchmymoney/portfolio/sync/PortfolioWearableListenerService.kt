package com.watchmymoney.portfolio.sync

import android.content.ComponentName
import android.util.Log
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService
import com.watchmymoney.model.WearSyncConstants
import com.watchmymoney.portfolio.complication.PortfolioComplicationService
import com.watchmymoney.portfolio.data.PortfolioRepository
import com.watchmymoney.portfolio.tile.PortfolioTileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PortfolioWearableListenerService : WearableListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED) {
                val dataItem = event.dataItem
                if (dataItem.uri.path == WearSyncConstants.PATH_PORTFOLIO_SNAPSHOT) {
                    val dataMap = DataMapItem.fromDataItem(dataItem).dataMap
                    val jsonString = dataMap.getString(WearSyncConstants.KEY_SNAPSHOT_JSON)
                    if (!jsonString.isNullOrBlank()) {
                        serviceScope.launch {
                            handleSnapshotReceived(jsonString)
                        }
                    }
                }
            }
        }
    }

    private suspend fun handleSnapshotReceived(jsonString: String) {
        try {
            val repository = PortfolioRepository.getInstance(applicationContext)
            repository.saveSnapshotJson(jsonString)

            // Request Complication update
            try {
                val requester = ComplicationDataSourceUpdateRequester.create(
                    applicationContext,
                    ComponentName(applicationContext, PortfolioComplicationService::class.java)
                )
                requester.requestUpdateAll()
            } catch (e: Exception) {
                Log.w("PortfolioWearListener", "Failed to update complications", e)
            }

            // Request Tile update
            try {
                TileService.getUpdater(applicationContext)
                    .requestUpdate(PortfolioTileService::class.java)
            } catch (e: Exception) {
                Log.w("PortfolioWearListener", "Failed to update tile", e)
            }
        } catch (e: Exception) {
            Log.e("PortfolioWearListener", "Error saving received snapshot", e)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
