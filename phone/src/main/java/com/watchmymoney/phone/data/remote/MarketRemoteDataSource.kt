package com.watchmymoney.phone.data.remote

import com.watchmymoney.phone.data.local.HistoricalPriceDao
import com.watchmymoney.phone.data.local.HistoricalPriceEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class StockQuote(
    val currentPrice: Double,
    val previousClose: Double,
    val todayPnLPercent: Double,
    val highPrice: Double = 0.0,
    val lowPrice: Double = 0.0,
    val shortName: String = "",
    val currency: String = "",
    val isMarketOpen: Boolean = false,
    val historicalCloses: List<DailyClose> = emptyList()
)

data class DailyClose(
    val timestampSeconds: Long,
    val closePrice: Double
)

class MarketRemoteDataSource(
    private val historicalPriceDao: HistoricalPriceDao? = null,
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build(),
    private val currentTimeProvider: () -> Long = { System.currentTimeMillis() }
) {

    companion object {
        private const val CACHE_TTL_MS = 20 * 60 * 60 * 1000L // 20 hours
    }

    suspend fun getQuote(symbol: String): Result<StockQuote> = withContext(Dispatchers.IO) {
        val cleanSymbol = symbol.trim().uppercase(Locale.US)
        try {
            val cachedEntities = historicalPriceDao?.getClosesForSymbol(cleanSymbol).orEmpty()
            val nowMs = currentTimeProvider()
            val hasRecentCache = cachedEntities.isNotEmpty() &&
                (nowMs - cachedEntities.last().updatedAtMillis) < CACHE_TTL_MS

            if (hasRecentCache) {
                // Tier 1: Fetch lightweight 1D intraday quote first
                val intradayQuote = fetchYahooChart(cleanSymbol, range = "1d", interval = "5m")
                if (intradayQuote != null && intradayQuote.currentPrice > 0.0) {
                    val cachedCloses = cachedEntities.map { DailyClose(it.timestampSeconds, it.closePrice) }
                    if (isCacheConsistentWithPreviousClose(cachedCloses, intradayQuote.previousClose)) {
                        return@withContext Result.success(
                            intradayQuote.copy(historicalCloses = cachedCloses)
                        )
                    }
                }
            }

            // Tier 2: Fetch full 1Y daily chart and update local cache
            val fullQuote = fetchYahooChart(cleanSymbol, range = "1y", interval = "1d")
            if (fullQuote != null && fullQuote.currentPrice > 0.0) {
                if (historicalPriceDao != null && fullQuote.historicalCloses.isNotEmpty()) {
                    val entities = fullQuote.historicalCloses.map {
                        HistoricalPriceEntity(
                            symbol = cleanSymbol,
                            timestampSeconds = it.timestampSeconds,
                            closePrice = it.closePrice,
                            updatedAtMillis = nowMs
                        )
                    }
                    historicalPriceDao.replaceClosesForSymbol(cleanSymbol, entities)
                }
                return@withContext Result.success(fullQuote)
            }

            Result.failure(Exception("Could not retrieve market quote for $cleanSymbol"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getExchangeRates(baseCurrency: String = "USD"): Map<String, Double> = withContext(Dispatchers.IO) {
        // Rates returned are always 1 USD -> X Currency (to match PortfolioMathEngine expectations)
        try {
            val url = "https://open.er-api.com/v6/latest/USD"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val bodyStr = response.body?.string()
                    if (!bodyStr.isNullOrBlank()) {
                        val root = JSONObject(bodyStr)
                        val ratesObj = root.optJSONObject("rates")
                        if (ratesObj != null) {
                            val map = mutableMapOf<String, Double>()
                            val keys = ratesObj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                val v = ratesObj.optDouble(k, Double.NaN)
                                if (!v.isNaN() && v > 0.0) {
                                    map[k.uppercase(Locale.US)] = v
                                }
                            }
                            if (map.isNotEmpty()) {
                                return@withContext map
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }

        // Secondary fallback via Yahoo Finance FX pairs (USDTWD=X, USDEUR=X, USDJPY=X)
        val rates = mutableMapOf("USD" to 1.0)
        val pairs = mapOf(
            "TWD" to "USDTWD=X",
            "EUR" to "USDEUR=X",
            "JPY" to "USDJPY=X"
        )
        for ((currency, ticker) in pairs) {
            val quote = fetchYahooChart(ticker, range = "1d", interval = "1d")
            if (quote != null && quote.currentPrice > 0.0) {
                rates[currency] = quote.currentPrice
            }
        }

        if (rates.size > 1) {
            return@withContext rates
        }

        // Offline static fallback FX
        mapOf("USD" to 1.0, "TWD" to 32.0, "EUR" to 0.92, "JPY" to 153.0)
    }

    internal fun isCacheConsistentWithPreviousClose(
        cachedCloses: List<DailyClose>,
        livePreviousClose: Double
    ): Boolean {
        if (cachedCloses.size < 2 || livePreviousClose <= 0.0) return false
        val lastClose = cachedCloses.last().closePrice
        val secondLastClose = cachedCloses[cachedCloses.size - 2].closePrice
        val tolerance = livePreviousClose * 0.01 // 1% tolerance for minor settlement adjustments
        return abs(lastClose - livePreviousClose) <= tolerance ||
            abs(secondLastClose - livePreviousClose) <= tolerance
    }

    private fun fetchYahooChart(symbol: String, range: String, interval: String): StockQuote? {
        return try {
            val url = "https://query2.finance.yahoo.com/v8/finance/chart/$symbol?range=$range&interval=$interval"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val jsonStr = response.body?.string() ?: return null

                val root = JSONObject(jsonStr)
                val chart = root.getJSONObject("chart")
                val resultArray = chart.optJSONArray("result") ?: return null
                if (resultArray.length() == 0) return null
                val result = resultArray.getJSONObject(0)
                val meta = result.getJSONObject("meta")

                val currentPrice = meta.optDouble("regularMarketPrice", 0.0)
                if (currentPrice <= 0.0) return null

                val previousClose = meta.optDouble(
                    "previousClose",
                    meta.optDouble("chartPreviousClose", currentPrice)
                )
                val todayPnLPercent = if (previousClose > 0.0) {
                    ((currentPrice - previousClose) / previousClose) * 100.0
                } else 0.0

                val shortName = meta.optString("shortName", meta.optString("longName", symbol))
                val currency = meta.optString("currency", "")
                val marketState = meta.optString("marketState", "CLOSED")
                val isMarketOpen = marketState.equals("REGULAR", ignoreCase = true)

                val closes = if (interval == "1d") parseYahooCloses(result) else emptyList()

                StockQuote(
                    currentPrice = currentPrice,
                    previousClose = previousClose,
                    todayPnLPercent = todayPnLPercent,
                    highPrice = meta.optDouble("regularMarketDayHigh", currentPrice),
                    lowPrice = meta.optDouble("regularMarketDayLow", currentPrice),
                    shortName = shortName,
                    currency = currency,
                    isMarketOpen = isMarketOpen,
                    historicalCloses = closes
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseYahooCloses(resultJson: JSONObject): List<DailyClose> {
        val list = mutableListOf<DailyClose>()
        try {
            val timestamps = resultJson.optJSONArray("timestamp") ?: return emptyList()
            val indicators = resultJson.optJSONObject("indicators") ?: return emptyList()
            val quoteArray = indicators.optJSONArray("quote") ?: return emptyList()
            if (quoteArray.length() == 0) return emptyList()
            val quoteObj = quoteArray.getJSONObject(0)
            val closeArray = quoteObj.optJSONArray("close") ?: return emptyList()

            for (i in 0 until timestamps.length()) {
                val t = timestamps.getLong(i)
                val c = closeArray.optDouble(i, Double.NaN)
                if (!c.isNaN() && c > 0.0) {
                    list.add(DailyClose(t, c))
                }
            }
        } catch (_: Exception) {
        }
        return list
    }
}
