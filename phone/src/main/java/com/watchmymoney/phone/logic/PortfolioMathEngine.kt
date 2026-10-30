package com.watchmymoney.phone.logic

import com.watchmymoney.model.HoldingItemSnapshotDto
import com.watchmymoney.model.HorizonStatsDto
import com.watchmymoney.model.PortfolioSnapshotDto
import com.watchmymoney.model.WearSyncConstants
import com.watchmymoney.phone.data.local.HoldingEntity
import com.watchmymoney.phone.data.remote.DailyClose
import com.watchmymoney.phone.data.remote.StockQuote
import kotlin.math.abs

class PortfolioMathEngine(
    private val currentTimeProvider: () -> Long = { System.currentTimeMillis() }
) {

    fun calculateSnapshot(
        holdings: List<HoldingEntity>,
        quotes: Map<String, StockQuote>,
        fxRates: Map<String, Double>,
        baseCurrency: String = "USD",
        colorConvention: String = WearSyncConstants.COLOR_CONVENTION_TW,
        preferredMetric: String = WearSyncConstants.METRIC_TOTAL
    ): PortfolioSnapshotDto {
        val now = currentTimeProvider()
        if (holdings.isEmpty()) {
            return PortfolioSnapshotDto(
                timestampMillis = now,
                baseCurrency = baseCurrency,
                totalValue = 0.0,
                todayPnLAmount = 0.0,
                todayPnLPercent = 0.0,
                totalCostBasis = 0.0,
                totalReturnAmount = 0.0,
                totalReturnRate = 0.0,
                colorConvention = colorConvention,
                preferredMetric = preferredMetric,
                isMarketOpen = false,
                portfolioHorizons = emptyMap(),
                items = emptyList()
            )
        }

        val itemSnapshots = mutableListOf<HoldingItemSnapshotDto>()
        var portfolioTotalValueBase = 0.0
        var portfolioTotalCostBase = 0.0
        var portfolioTodayPnLBase = 0.0
        var anyMarketOpen = false

        for (holding in holdings) {
            val quote = quotes[holding.symbol] ?: StockQuote(
                currentPrice = holding.costBasis,
                previousClose = holding.costBasis,
                todayPnLPercent = 0.0
            )
            if (quote.isMarketOpen) {
                anyMarketOpen = true
            }

            val nativePrice = quote.currentPrice
            val fxRateToBase = getFxRateToBase(holding.currency, baseCurrency, fxRates)

            val holdingValueBase = (holding.shares * nativePrice) * fxRateToBase
            val costBasisValueBase = (holding.shares * holding.costBasis) * fxRateToBase
            val unrealizedPnLBase = holdingValueBase - costBasisValueBase
            val unrealizedPnLPercent = if (costBasisValueBase > 0.0) {
                (unrealizedPnLBase / costBasisValueBase) * 100.0
            } else 0.0

            val todayChangeNative = nativePrice - quote.previousClose
            val todayPnLAmountBase = (holding.shares * todayChangeNative) * fxRateToBase
            val todayPnLPercent = if (quote.previousClose > 0.0) {
                (todayChangeNative / quote.previousClose) * 100.0
            } else {
                quote.todayPnLPercent
            }

            portfolioTotalValueBase += holdingValueBase
            portfolioTotalCostBase += costBasisValueBase
            portfolioTodayPnLBase += todayPnLAmountBase

            val horizons = calculateHoldingHorizons(
                shares = holding.shares,
                currentPrice = nativePrice,
                costBasis = holding.costBasis,
                previousClose = quote.previousClose,
                historicalCloses = quote.historicalCloses,
                fxRateToBase = fxRateToBase
            )

            val resolvedName = holding.name.ifBlank {
                quote.shortName.ifBlank { holding.symbol }
            }

            itemSnapshots.add(
                HoldingItemSnapshotDto(
                    symbol = holding.symbol,
                    name = resolvedName,
                    shares = holding.shares,
                    nativeCurrency = holding.currency,
                    nativeCurrentPrice = nativePrice,
                    nativeCostBasis = holding.costBasis,
                    holdingValueBaseCurrency = holdingValueBase,
                    costBasisValueBaseCurrency = costBasisValueBase,
                    unrealizedPnLAmountBaseCurrency = unrealizedPnLBase,
                    unrealizedPnLPercent = unrealizedPnLPercent,
                    todayPnLAmountBaseCurrency = todayPnLAmountBase,
                    todayPnLPercent = todayPnLPercent,
                    horizons = horizons
                )
            )
        }

        val prevTotalValueBase = portfolioTotalValueBase - portfolioTodayPnLBase
        val portfolioTodayPercent = if (prevTotalValueBase > 0.0) {
            (portfolioTodayPnLBase / prevTotalValueBase) * 100.0
        } else 0.0

        val totalReturnAmount = portfolioTotalValueBase - portfolioTotalCostBase
        val totalReturnRate = if (portfolioTotalCostBase > 0.0) {
            (totalReturnAmount / portfolioTotalCostBase) * 100.0
        } else 0.0

        val portfolioHorizons = calculatePortfolioHorizons(
            itemSnapshots = itemSnapshots,
            portfolioTodayPnLBase = portfolioTodayPnLBase,
            portfolioTodayPercent = portfolioTodayPercent,
            totalReturnAmount = totalReturnAmount,
            totalReturnRate = totalReturnRate
        )

        return PortfolioSnapshotDto(
            timestampMillis = now,
            baseCurrency = baseCurrency,
            totalValue = portfolioTotalValueBase,
            todayPnLAmount = portfolioTodayPnLBase,
            todayPnLPercent = portfolioTodayPercent,
            totalCostBasis = portfolioTotalCostBase,
            totalReturnAmount = totalReturnAmount,
            totalReturnRate = totalReturnRate,
            colorConvention = colorConvention,
            preferredMetric = preferredMetric,
            isMarketOpen = anyMarketOpen,
            portfolioHorizons = portfolioHorizons,
            items = itemSnapshots
        )
    }

    internal fun getFxRateToBase(fromCurrency: String, baseCurrency: String, fxRates: Map<String, Double>): Double {
        if (fromCurrency.equals(baseCurrency, ignoreCase = true)) return 1.0

        // If base is USD, conversion rate from TWD to USD is 1 / fxRates["TWD"]
        if (baseCurrency.equals("USD", ignoreCase = true)) {
            val rateFromUsd = fxRates[fromCurrency.uppercase()] ?: return 1.0
            return if (rateFromUsd > 0.0) 1.0 / rateFromUsd else 1.0
        }

        // If base is not USD (e.g. TWD)
        val usdToBase = fxRates[baseCurrency.uppercase()] ?: 1.0
        val usdToFrom = fxRates[fromCurrency.uppercase()] ?: 1.0
        return if (usdToFrom > 0.0) usdToBase / usdToFrom else 1.0
    }

    private fun calculateHoldingHorizons(
        shares: Double,
        currentPrice: Double,
        costBasis: Double,
        previousClose: Double,
        historicalCloses: List<DailyClose>,
        fxRateToBase: Double
    ): Map<String, HorizonStatsDto> {
        val map = mutableMapOf<String, HorizonStatsDto>()

        // Total: Unrealized gain against user purchase costBasis
        val totalDelta = currentPrice - costBasis
        val totalPercent = if (costBasis > 0.0) (totalDelta / costBasis) * 100.0 else 0.0
        map[WearSyncConstants.HORIZON_TOTAL] = HorizonStatsDto(
            returnPercent = totalPercent,
            returnAmount = (shares * totalDelta) * fxRateToBase,
            highPrice = maxOf(currentPrice, costBasis),
            lowPrice = minOf(currentPrice, costBasis),
            isPartialHistory = false
        )

        // 1D: Strictly anchored to previous trading day's official close
        val oneDayDelta = currentPrice - previousClose
        val oneDayPercent = if (previousClose > 0.0) (oneDayDelta / previousClose) * 100.0 else 0.0
        map["1D"] = HorizonStatsDto(
            returnPercent = oneDayPercent,
            returnAmount = (shares * oneDayDelta) * fxRateToBase,
            highPrice = maxOf(currentPrice, previousClose),
            lowPrice = minOf(currentPrice, previousClose),
            isPartialHistory = false
        )

        // Session lookbacks for multi-day periods
        val sortedCloses = historicalCloses.sortedBy { it.timestampSeconds }
        // If Yahoo Finance includes today's session close at the tail of historicalCloses,
        // strip the trailing entry so sortedCloses strictly represents completed prior sessions.
        val priorCloses = if (sortedCloses.size > 1 &&
            abs(sortedCloses.last().closePrice - currentPrice) < 0.0001 &&
            abs(sortedCloses.last().closePrice - previousClose) > 0.0001
        ) {
            sortedCloses.dropLast(1)
        } else {
            sortedCloses
        }

        val size = priorCloses.size

        // Trading sessions lookback (1D = 1 session ago, 3D = 3 sessions ago, etc.)
        val horizonOffsets = mapOf(
            "3D" to 3,
            "5D" to 5,
            "1M" to 21,
            "3M" to 63,
            "6M" to 126,
            "1Y" to 252
        )

        for ((key, offset) in horizonOffsets) {
            val isPartial = size in 1 until offset
            val basePrice = when {
                size >= offset -> priorCloses[size - offset].closePrice
                size > 0 -> priorCloses.first().closePrice
                else -> previousClose
            }

            val delta = currentPrice - basePrice
            val percent = if (basePrice > 0.0) (delta / basePrice) * 100.0 else 0.0
            map[key] = HorizonStatsDto(
                returnPercent = percent,
                returnAmount = (shares * delta) * fxRateToBase,
                highPrice = maxOf(currentPrice, basePrice),
                lowPrice = minOf(currentPrice, basePrice),
                isPartialHistory = isPartial
            )
        }

        return map
    }

    private fun calculatePortfolioHorizons(
        itemSnapshots: List<HoldingItemSnapshotDto>,
        portfolioTodayPnLBase: Double,
        portfolioTodayPercent: Double,
        totalReturnAmount: Double,
        totalReturnRate: Double
    ): Map<String, HorizonStatsDto> {
        val map = mutableMapOf<String, HorizonStatsDto>()

        map[WearSyncConstants.HORIZON_TOTAL] = HorizonStatsDto(
            returnPercent = totalReturnRate,
            returnAmount = totalReturnAmount
        )

        map["1D"] = HorizonStatsDto(
            returnPercent = portfolioTodayPercent,
            returnAmount = portfolioTodayPnLBase
        )

        val keys = listOf("3D", "5D", "1M", "3M", "6M", "1Y")
        for (key in keys) {
            var horizonReturnAmount = 0.0
            var baselineValue = 0.0
            var anyPartial = false

            for (item in itemSnapshots) {
                val stats = item.horizons[key]
                if (stats != null) {
                    horizonReturnAmount += stats.returnAmount
                    baselineValue += (item.holdingValueBaseCurrency - stats.returnAmount)
                    if (stats.isPartialHistory) anyPartial = true
                } else {
                    baselineValue += item.holdingValueBaseCurrency
                }
            }

            val horizonPercent = if (baselineValue > 0.0) {
                (horizonReturnAmount / baselineValue) * 100.0
            } else 0.0

            map[key] = HorizonStatsDto(
                returnPercent = horizonPercent,
                returnAmount = horizonReturnAmount,
                isPartialHistory = anyPartial
            )
        }

        return map
    }
}
