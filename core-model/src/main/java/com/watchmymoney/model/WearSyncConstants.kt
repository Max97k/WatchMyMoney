package com.watchmymoney.model

import java.text.DecimalFormat
import java.util.Locale

object WearSyncConstants {
    const val PATH_PORTFOLIO_SNAPSHOT = "/portfolio/snapshot"
    const val KEY_SNAPSHOT_JSON = "snapshot_json"
    const val PREFS_KEY_SNAPSHOT = "cached_portfolio_snapshot_json"

    const val COLOR_CONVENTION_TW = "TW" // Red Up, Green Down
    const val COLOR_CONVENTION_US = "US" // Green Up, Red Down

    const val METRIC_TOTAL = "TOTAL"
    const val METRIC_1D = "1D"

    const val HORIZON_TOTAL = "Total"
    val HORIZONS = listOf("Total", "1D", "3D", "5D", "1M", "3M", "6M", "1Y")
    val MARKET_HORIZONS = listOf("1D", "3D", "5D", "1M", "3M", "6M", "1Y")
    val SUPPORTED_CURRENCIES = listOf("TWD", "USD", "JPY", "EUR")

    fun currencySymbolFor(currencyCode: String): String {
        return when (currencyCode.uppercase(Locale.US)) {
            "USD" -> "$"
            "TWD" -> "NT$"
            "EUR" -> "€"
            "GBP" -> "£"
            "JPY" -> "¥"
            else -> "$"
        }
    }

    fun inferCurrencyFromSymbol(symbol: String, fallbackCurrency: String = "USD"): String {
        val clean = symbol.trim().uppercase(Locale.US)
        return when {
            clean.endsWith(".TW") || clean.endsWith(".TWO") -> "TWD"
            clean.endsWith(".T") -> "JPY"
            clean.endsWith(".DE") || clean.endsWith(".PA") || clean.endsWith(".AS") -> "EUR"
            else -> fallbackCurrency.uppercase(Locale.US)
        }
    }

    fun formatShares(shares: Double): String {
        return if (shares % 1.0 == 0.0) {
            String.format(Locale.US, "%,.0f", shares)
        } else {
            DecimalFormat("#,##0.####").format(shares)
        }
    }
}
