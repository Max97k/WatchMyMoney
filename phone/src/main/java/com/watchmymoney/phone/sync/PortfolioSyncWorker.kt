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
import com.watchmymoney.model.PortfolioSnapshotDto
import com.watchmymoney.model.WearSyncConstants
import com.watchmymoney.phone.data.local.AppDatabase
import com.watchmymoney.phone.data.remote.MarketRemoteDataSource
import com.watchmymoney.phone.data.remote.StockQuote
import com.watchmymoney.phone.data.repository.PhonePortfolioRepository
import com.watchmymoney.phone.logic.PortfolioMathEngine
import com.watchmymoney.phone.widget.PortfolioGlanceWidget
import java.util.concurrent.TimeUnit

class PortfolioSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    private val database = AppDatabase.getDatabase(appContext)
    private val repository = PhonePortfolioRepository.getInstance(appContext)
    private val remoteDataSource = MarketRemoteDataSource(
        historicalPriceDao = database.historicalPriceDao()
    )
    private val mathEngine = PortfolioMathEngine()
    private val wearDataSender = WearDataSender(appContext)

    override suspend fun doWork(): Result {
        return try {
            val settings = repository.getSettings()
            val holdings = database.holdingDao().getAllHoldingsList()

            if (holdings.isEmpty()) {
                val emptySnapshot = mathEngine.calculateSnapshot(
                    holdings = emptyList(),
                    quotes = emptyMap(),
                    fxRates = emptyMap(),
                    baseCurrency = settings.baseCurrency,
                    colorConvention = settings.colorConvention,
                    preferredMetric = settings.preferredMetric
                )
                repository.saveSnapshot(emptySnapshot)
                wearDataSender.sendSnapshot(emptySnapshot)
                updateWidgetData(emptySnapshot)
                return Result.success()
            }

            val quotes = mutableMapOf<String, StockQuote>()
            for (holding in holdings) {
                val quoteResult = remoteDataSource.getQuote(holding.symbol)
                quoteResult.onSuccess { quote ->
                    quotes[holding.symbol] = quote
                    // Backfill company name if user left it equal to symbol
                    if (holding.name.equals(holding.symbol, ignoreCase = true) && quote.shortName.isNotBlank()) {
                        database.holdingDao().updateHolding(holding.copy(name = quote.shortName))
                    }
                }
            }

            // Guard against overwriting live valuations with cost basis on complete network failure
            if (holdings.isNotEmpty() && quotes.isEmpty()) {
                return Result.retry()
            }

            val fxRates = remoteDataSource.getExchangeRates(settings.baseCurrency)
            val snapshot = mathEngine.calculateSnapshot(
                holdings = holdings,
                quotes = quotes,
                fxRates = fxRates,
                baseCurrency = settings.baseCurrency,
                colorConvention = settings.colorConvention,
                preferredMetric = settings.preferredMetric
            )

            // Persist snapshot locally on phone for instant UI & Widget rendering
            repository.saveSnapshot(snapshot)

            // Update Glance Widget
            updateWidgetData(snapshot)

            // Push to Wear OS Smartwatch
            wearDataSender.sendSnapshot(snapshot)

            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private suspend fun updateWidgetData(snapshot: PortfolioSnapshotDto) {
        val isTotalPreferred = snapshot.preferredMetric == WearSyncConstants.METRIC_TOTAL
        val displayPnLAmount = if (isTotalPreferred) snapshot.totalReturnAmount else snapshot.todayPnLAmount
        val displayPnLPercent = if (isTotalPreferred) snapshot.totalReturnRate else snapshot.todayPnLPercent

        val prefs = applicationContext.getSharedPreferences("portfolio_widget_prefs", Context.MODE_PRIVATE)
        prefs.edit()
            .putFloat("total_value", snapshot.totalValue.toFloat())
            .putFloat("today_pnl_amount", snapshot.todayPnLAmount.toFloat())
            .putFloat("today_pnl_percent", snapshot.todayPnLPercent.toFloat())
            .putFloat("display_pnl_amount", displayPnLAmount.toFloat())
            .putFloat("display_pnl_percent", displayPnLPercent.toFloat())
            .putString("base_currency", snapshot.baseCurrency)
            .putString("color_convention", snapshot.colorConvention)
            .putString("preferred_metric", snapshot.preferredMetric)
            .putLong("timestamp", snapshot.timestampMillis)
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
