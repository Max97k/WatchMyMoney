package com.watchmymoney.portfolio.tile

import androidx.concurrent.futures.ResolvableFuture
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture
import com.watchmymoney.portfolio.data.PortfolioRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PortfolioTileService : TileService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        val future = ResolvableFuture.create<TileBuilders.Tile>()
        serviceScope.launch {
            try {
                val repository = PortfolioRepository.getInstance(applicationContext)
                val snapshot = repository.getSnapshot()
                val tile = PortfolioTileRenderer.renderTile(applicationContext, requestParams, snapshot)
                future.set(tile)
            } catch (e: Exception) {
                future.setException(e)
            }
        }
        return future
    }

    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> {
        val future = ResolvableFuture.create<ResourceBuilders.Resources>()
        future.set(
            ResourceBuilders.Resources.Builder()
                .setVersion(PortfolioTileRenderer.RESOURCES_VERSION)
                .build()
        )
        return future
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
