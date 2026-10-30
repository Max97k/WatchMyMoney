package com.watchmymoney.portfolio.complication

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import com.watchmymoney.model.PortfolioSnapshotDto
import com.watchmymoney.portfolio.data.PortfolioRepository
import kotlinx.coroutines.test.runTest
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PortfolioComplicationServiceTest {

    private lateinit var context: Context
    private lateinit var service: PortfolioComplicationService
    private lateinit var repository: PortfolioRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.filesDir.parentFile?.resolve("datastore")?.deleteRecursively()
        service = Robolectric.buildService(PortfolioComplicationService::class.java).create().get()
        repository = PortfolioRepository.getInstance(context)
    }

    @Test
    fun testShortTextComplicationWithSnapshot() = runTest {
        val snapshot = PortfolioSnapshotDto(
            timestampMillis = System.currentTimeMillis(),
            baseCurrency = "USD",
            totalValue = 10000.0,
            todayPnLAmount = 240.0,
            todayPnLPercent = 2.4
        )
        repository.saveSnapshot(snapshot)

        val request = ComplicationRequest(
            complicationInstanceId = 1,
            complicationType = ComplicationType.SHORT_TEXT,
            immediateResponseRequired = true
        )

        val data = service.onComplicationRequest(request) as? ShortTextComplicationData
        assertNotNull(data)
        assertEquals("+2.4%", data!!.text.getTextAt(context.resources, Instant.now()).toString())
        assertNotNull(data.tapAction)
    }

    @Test
    fun testShortTextComplicationWithoutSnapshot() = runTest {
        repository.clear()

        val request = ComplicationRequest(
            complicationInstanceId = 1,
            complicationType = ComplicationType.SHORT_TEXT,
            immediateResponseRequired = true
        )

        val data = service.onComplicationRequest(request) as? ShortTextComplicationData
        assertNotNull(data)
        assertEquals("--%", data!!.text.getTextAt(context.resources, Instant.now()).toString())
    }

    @Test
    fun testRangedValueClampedToFivePercent() = runTest {
        // Test upper clamp: +12.0% -> clamped to 5.0
        val highSnapshot = PortfolioSnapshotDto(
            timestampMillis = System.currentTimeMillis(),
            baseCurrency = "USD",
            totalValue = 10000.0,
            todayPnLAmount = 1200.0,
            todayPnLPercent = 12.0
        )
        repository.saveSnapshot(highSnapshot)

        val request = ComplicationRequest(
            complicationInstanceId = 2,
            complicationType = ComplicationType.RANGED_VALUE,
            immediateResponseRequired = true
        )

        val data = service.onComplicationRequest(request) as? RangedValueComplicationData
        assertNotNull(data)
        assertEquals(5.0f, data!!.value, 0.001f)
        assertEquals(-5.0f, data.min, 0.001f)
        assertEquals(5.0f, data.max, 0.001f)

        // Test lower clamp: -10.0% -> clamped to -5.0
        val lowSnapshot = highSnapshot.copy(todayPnLPercent = -10.0)
        repository.saveSnapshot(lowSnapshot)

        val lowData = service.onComplicationRequest(request) as? RangedValueComplicationData
        assertNotNull(lowData)
        assertEquals(-5.0f, lowData!!.value, 0.001f)

        // Test NaN protection: NaN -> 0.0
        val nanSnapshot = highSnapshot.copy(todayPnLPercent = Double.NaN)
        repository.saveSnapshot(nanSnapshot)

        val nanData = service.onComplicationRequest(request) as? RangedValueComplicationData
        assertNotNull(nanData)
        assertEquals(0.0f, nanData!!.value, 0.001f)
    }

    @Test
    fun testGetPreviewData() {
        val shortTextPreview = service.getPreviewData(ComplicationType.SHORT_TEXT) as? ShortTextComplicationData
        assertNotNull(shortTextPreview)
        assertEquals("+2.5%", shortTextPreview!!.text.getTextAt(context.resources, Instant.now()).toString())

        val rangedPreview = service.getPreviewData(ComplicationType.RANGED_VALUE) as? RangedValueComplicationData
        assertNotNull(rangedPreview)
        assertEquals(2.5f, rangedPreview!!.value, 0.001f)
    }
}
