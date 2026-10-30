package com.watchmymoney.portfolio.tile

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.wear.protolayout.DeviceParametersBuilders
import androidx.wear.tiles.RequestBuilders
import com.watchmymoney.model.HoldingItemSnapshotDto
import com.watchmymoney.model.PortfolioSnapshotDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PortfolioTileServiceTest {

    private lateinit var context: Context
    private lateinit var tileRequest: RequestBuilders.TileRequest

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()

        val deviceParams = DeviceParametersBuilders.DeviceParameters.Builder()
            .setScreenWidthDp(192)
            .setScreenHeightDp(192)
            .setScreenDensity(2.0f)
            .setScreenShape(DeviceParametersBuilders.SCREEN_SHAPE_ROUND)
            .build()

        tileRequest = RequestBuilders.TileRequest.Builder()
            .setDeviceConfiguration(deviceParams)
            .build()
    }

    @Test
    fun testBuildTileWithSnapshot() {
        val snapshot = PortfolioSnapshotDto(
            timestampMillis = System.currentTimeMillis(),
            baseCurrency = "USD",
            totalValue = 250000.0,
            todayPnLAmount = 5200.0,
            todayPnLPercent = 2.12,
            items = listOf(
                HoldingItemSnapshotDto(
                    symbol = "NVDA",
                    name = "NVIDIA Corp",
                    shares = 50.0,
                    nativeCurrency = "USD",
                    nativeCurrentPrice = 120.0,
                    holdingValueBaseCurrency = 6000.0,
                    todayPnLAmountBaseCurrency = 180.0,
                    todayPnLPercent = 3.09
                )
            )
        )

        val tile = PortfolioTileRenderer.renderTile(context, tileRequest, snapshot)
        assertNotNull(tile)
        assertEquals("1", tile.resourcesVersion)
        assertNotNull(tile.tileTimeline)
        assertEquals(1, tile.tileTimeline!!.timelineEntries.size)
    }

    @Test
    fun testBuildTileWithNullSnapshot() {
        val tile = PortfolioTileRenderer.renderTile(context, tileRequest, null)
        assertNotNull(tile)
        assertEquals("1", tile.resourcesVersion)
        assertNotNull(tile.tileTimeline)
        assertEquals(1, tile.tileTimeline!!.timelineEntries.size)
    }
}
