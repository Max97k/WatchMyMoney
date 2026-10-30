package com.watchmymoney.model

import kotlinx.serialization.Serializable

@Serializable
data class PortfolioSnapshotDto(
    val timestampMillis: Long,
    val baseCurrency: String,
    val totalValue: Double,
    val todayPnLAmount: Double,
    val todayPnLPercent: Double,
    val totalCostBasis: Double = 0.0,
    val totalReturnAmount: Double = 0.0,
    val totalReturnRate: Double = 0.0,
    val colorConvention: String = WearSyncConstants.COLOR_CONVENTION_TW, // "TW" (Red Up/Green Down) or "US" (Green Up/Red Down)
    val preferredMetric: String = WearSyncConstants.METRIC_TOTAL, // "TOTAL" or "1D"
    val isMarketOpen: Boolean = false,
    val portfolioHorizons: Map<String, HorizonStatsDto> = emptyMap(),
    val items: List<HoldingItemSnapshotDto> = emptyList()
)

@Serializable
data class HoldingItemSnapshotDto(
    val symbol: String,
    val name: String,
    val shares: Double,
    val nativeCurrency: String,
    val nativeCurrentPrice: Double,
    val nativeCostBasis: Double = 0.0,
    val holdingValueBaseCurrency: Double,
    val costBasisValueBaseCurrency: Double = 0.0,
    val unrealizedPnLAmountBaseCurrency: Double = 0.0,
    val unrealizedPnLPercent: Double = 0.0,
    val todayPnLAmountBaseCurrency: Double,
    val todayPnLPercent: Double,
    val horizons: Map<String, HorizonStatsDto> = emptyMap()
)

@Serializable
data class HorizonStatsDto(
    val returnPercent: Double,
    val returnAmount: Double,
    val highPrice: Double = 0.0,
    val lowPrice: Double = 0.0,
    val isPartialHistory: Boolean = false
)
