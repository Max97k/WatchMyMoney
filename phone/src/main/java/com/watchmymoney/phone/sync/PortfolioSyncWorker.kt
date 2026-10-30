package com.watchmymoney.phone.sync

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.watchmymoney.phone.data.local.AppDatabase
import com.watchmymoney.phone.data.remote.MarketRemoteDataSource
import com.watchmymoney.phone.data.remote.StockQuote
import com.watchmymoney.phone.logic.PortfolioMathEngine
import com.watchmymoney.phone.widget.PortfolioGlanceWidget
import java.util.concurrent.TimeUnit

class PortfolioSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    private val database = AppDatabase.getDatabase(appContext)
    private val remoteDataSource = MarketRemoteDataSource()
    private val mathEngine = PortfolioMathEngine()
    private val wearDataSender = WearDataSender(appContext)

    override suspend fun doWork(): Result {
        return try {
            val holdings = database.holdingDao().getAllHoldingsList()
            if (holdings.isEmpty()) {
                val emptySnapshot = mathEngine.calculateSnapshot(
                    holdings = emptyList(),
                    quotes = emptyMap(),
                    fxRates = emptyMap()
                )
                wearDataSender.sendSnapshot(emptySnapshot)
                updateWidgetData(0.0, 0.0, 0.0, "USD", System.currentTimeMillis())
                return Result.success()
            }

            val quotes = mutableMapOf<String, StockQuote>()
            for (holding in holdings) {
                val quoteResult = remoteDataSource.getQuote(holding.symbol)
                quoteResult.onSuccess { quotes[holding.symbol] = it }
            }

            // Guard against overwriting live valuations with cost basis on complete network failure
            if (holdings.isNotEmpty() && quotes.isEmpty()) {
                return Result.retry()
            }

            val fxRates = remoteDataSource.getExchangeRates("USD")
            val snapshot = mathEngine.calculateSnapshot(
                holdings = holdings,
                quotes = quotes,
                fxRates = fxRates,
                baseCurrency = "USD"
            )

            // Update Glance Widget
            updateWidgetData(
                totalValue = snapshot.totalValue,
                todayPnLAmount = snapshot.todayPnLAmount,
                todayPnLPercent = snapshot.todayPnLPercent,
                baseCurrency = snapshot.baseCurrency,
                timestamp = snapshot.timestampMillis
            )

            // Push to Wear OS Smartwatch
            wearDataSender.sendSnapshot(snapshot)

            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private suspend fun updateWidgetData(
        totalValue: Double,
        todayPnLAmount: Double,
        todayPnLPercent: Double,
        baseCurrency: String,
        timestamp: Long
    ) {
        val prefs = applicationContext.getSharedPreferences("portfolio_widget_prefs", Context.MODE_PRIVATE)
        prefs.edit()
            .putFloat("total_value", totalValue.toFloat())
            .putFloat("today_pnl_amount", todayPnLAmount.toFloat())
            .putFloat("today_pnl_percent", todayPnLPercent.toFloat())
            .putString("base_currency", baseCurrency)
            .putLong("timestamp", timestamp)
            .commit()

        PortfolioGlanceWidget().updateAll(applicationContext)
    }

    companion object {
        private const val WORK_NAME = "portfolio_sync_work"

        fun schedulePeriodicSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val syncRequest = PeriodicWorkRequestBuilder<PortfolioSyncWorker>(
                15, TimeUnit.MINUTES,
                5, TimeUnit.MINUTES
            ).setConstraints(constraints).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                syncRequest
            )
        }
    }
}
