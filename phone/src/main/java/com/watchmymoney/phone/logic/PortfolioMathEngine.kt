package com.watchmymoney.phone.logic

import com.watchmymoney.model.HoldingItemSnapshotDto
import com.watchmymoney.model.HorizonStatsDto
import com.watchmymoney.model.PortfolioSnapshotDto
import com.watchmymoney.phone.data.local.HoldingEntity
import com.watchmymoney.phone.data.remote.DailyClose
import com.watchmymoney.phone.data.remote.StockQuote

class PortfolioMathEngine(
    private val currentTimeProvider: () -> Long = { System.currentTimeMillis() }
) {

    fun calculateSnapshot(
        holdings: List<HoldingEntity>,
        quotes: Map<String, StockQuote>,
        fxRates: Map<String, Double>,
        baseCurrency: String = "USD"
    ): PortfolioSnapshotDto {
        val now = currentTimeProvider()
        if (holdings.isEmpty()) {
            return PortfolioSnapshotDto(
                timestampMillis = now,
                baseCurrency = baseCurrency,
                totalValue = 0.0,
                todayPnLAmount = 0.0,
                todayPnLPercent = 0.0,
                portfolioHorizons = emptyMap(),
                items = emptyList()
            )
        }

        val itemSnapshots = mutableListOf<HoldingItemSnapshotDto>()
        var portfolioTotalValueBase = 0.0
        var portfolioTodayPnLBase = 0.0

        for (holding in holdings) {
            val quote = quotes[holding.symbol] ?: StockQuote(
                currentPrice = holding.costBasis,
                previousClose = holding.costBasis,
                todayPnLPercent = 0.0
            )

            val nativePrice = quote.currentPrice
            val fxRateToBase = getFxRateToBase(holding.currency, baseCurrency, fxRates)

            val holdingValueBase = (holding.shares * nativePrice) * fxRateToBase
            val todayChangeNative = nativePrice - quote.previousClose
            val todayPnLAmountBase = (holding.shares * todayChangeNative) * fxRateToBase

            portfolioTotalValueBase += holdingValueBase
            portfolioTodayPnLBase += todayPnLAmountBase

            val horizons = calculateHoldingHorizons(
                shares = holding.shares,
                currentPrice = nativePrice,
                previousClose = quote.previousClose,
                historicalCloses = quote.historicalCloses,
                fxRateToBase = fxRateToBase
            )

            itemSnapshots.add(
                HoldingItemSnapshotDto(
                    symbol = holding.symbol,
                    name = holding.name.ifEmpty { holding.symbol },
                    shares = holding.shares,
                    nativeCurrency = holding.currency,
                    nativeCurrentPrice = nativePrice,
                    holdingValueBaseCurrency = holdingValueBase,
                    todayPnLAmountBaseCurrency = todayPnLAmountBase,
                    todayPnLPercent = quote.todayPnLPercent,
                    horizons = horizons
                )
            )
        }

        val prevTotalValueBase = portfolioTotalValueBase - portfolioTodayPnLBase
        val portfolioTodayPercent = if (prevTotalValueBase > 0.0) {
            (portfolioTodayPnLBase / prevTotalValueBase) * 100.0
        } else 0.0

        val portfolioHorizons = calculatePortfolioHorizons(
            itemSnapshots = itemSnapshots,
            portfolioTotalValueBase = portfolioTotalValueBase,
            portfolioTodayPnLBase = portfolioTodayPnLBase,
            portfolioTodayPercent = portfolioTodayPercent
        )

        return PortfolioSnapshotDto(
            timestampMillis = now,
            baseCurrency = baseCurrency,
            totalValue = portfolioTotalValueBase,
            todayPnLAmount = portfolioTodayPnLBase,
            todayPnLPercent = portfolioTodayPercent,
            portfolioHorizons = portfolioHorizons,
            items = itemSnapshots
        )
    }

    private fun getFxRateToBase(fromCurrency: String, baseCurrency: String, fxRates: Map<String, Double>): Double {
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
        previousClose: Double,
        historicalCloses: List<DailyClose>,
        fxRateToBase: Double
    ): Map<String, HorizonStatsDto> {
        val map = mutableMapOf<String, HorizonStatsDto>()

        // 1D: Strictly anchored to previous trading day's official close
        val oneDayDelta = currentPrice - previousClose
        val oneDayPercent = if (previousClose > 0.0) (oneDayDelta / previousClose) * 100.0 else 0.0
        map["1D"] = HorizonStatsDto(
            returnPercent = oneDayPercent,
            returnAmount = (shares * oneDayDelta) * fxRateToBase,
            highPrice = maxOf(currentPrice, previousClose),
            lowPrice = minOf(currentPrice, previousClose)
        )

        // Session lookbacks for multi-day periods
        val sortedCloses = historicalCloses.sortedBy { it.timestampSeconds }
        val size = sortedCloses.size

        // Mapping trading sessions approximate
        val horizonOffsets = mapOf(
            "3D" to 3,
            "5D" to 5,
            "1M" to 21,
            "3M" to 63,
            "6M" to 126,
            "1Y" to 252
        )

        for ((key, offset) in horizonOffsets) {
            val basePrice = if (size >= offset) {
                sortedCloses[size - offset].closePrice
            } else if (size > 0) {
                sortedCloses.first().closePrice
            } else {
                previousClose
            }

            val delta = currentPrice - basePrice
            val percent = if (basePrice > 0.0) (delta / basePrice) * 100.0 else 0.0
            map[key] = HorizonStatsDto(
                returnPercent = percent,
                returnAmount = (shares * delta) * fxRateToBase,
                highPrice = maxOf(currentPrice, basePrice),
                lowPrice = minOf(currentPrice, basePrice)
            )
        }

        return map
    }

    private fun calculatePortfolioHorizons(
        itemSnapshots: List<HoldingItemSnapshotDto>,
        portfolioTotalValueBase: Double,
        portfolioTodayPnLBase: Double,
        portfolioTodayPercent: Double
    ): Map<String, HorizonStatsDto> {
        val map = mutableMapOf<String, HorizonStatsDto>()

        map["1D"] = HorizonStatsDto(
            returnPercent = portfolioTodayPercent,
            returnAmount = portfolioTodayPnLBase
        )

        val keys = listOf("3D", "5D", "1M", "3M", "6M", "1Y")
        for (key in keys) {
            var horizonReturnAmount = 0.0
            var baselineValue = 0.0

            for (item in itemSnapshots) {
                val stats = item.horizons[key]
                if (stats != null) {
                    horizonReturnAmount += stats.returnAmount
                    baselineValue += (item.holdingValueBaseCurrency - stats.returnAmount)
                } else {
                    baselineValue += item.holdingValueBaseCurrency
                }
            }

            val horizonPercent = if (baselineValue > 0.0) {
                (horizonReturnAmount / baselineValue) * 100.0
            } else 0.0

            map[key] = HorizonStatsDto(
                returnPercent = horizonPercent,
                returnAmount = horizonReturnAmount
            )
        }

        return map
    }
}
