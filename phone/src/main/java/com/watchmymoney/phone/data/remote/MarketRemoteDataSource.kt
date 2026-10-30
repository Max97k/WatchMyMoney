package com.watchmymoney.phone.data.remote

import com.watchmymoney.phone.data.remote.dto.ExchangeRateResponse
import com.watchmymoney.phone.data.remote.dto.FinnhubQuoteResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class StockQuote(
    val currentPrice: Double,
    val previousClose: Double,
    val todayPnLPercent: Double,
    val highPrice: Double = 0.0,
    val lowPrice: Double = 0.0,
    val historicalCloses: List<DailyClose> = emptyList()
)

data class DailyClose(
    val timestampSeconds: Long,
    val closePrice: Double
)

class MarketRemoteDataSource(
    private val proxyBaseUrl: String = System.getenv("CLOUDFLARE_PROXY_URL") ?: "https://wealth-proxy.b-wang.workers.dev/",
    private val proxySecret: String = System.getenv("CLOUDFLARE_PROXY_SECRET") ?: "wealth-manager-secret-key-2024",
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build(),
    private val json: Json = Json { ignoreUnknownKeys = true }
) {

    suspend fun getQuote(symbol: String): Result<StockQuote> = withContext(Dispatchers.IO) {
        try {
            // Taiwan equities (.TW / .TWO) or fallback to Yahoo Finance
            if (symbol.endsWith(".TW", ignoreCase = true) || symbol.endsWith(".TWO", ignoreCase = true)) {
                val yahooQuote = fetchYahooFinanceQuote(symbol)
                if (yahooQuote != null && yahooQuote.currentPrice > 0.0) {
                    return@withContext Result.success(yahooQuote)
                }
            }

            // Try Cloudflare Proxy with Finnhub
            val finnhubQuote = fetchFinnhubQuote(symbol)
            if (finnhubQuote != null && finnhubQuote.currentPrice > 0.0) {
                val historical = fetchYahooHistoricalCloses(symbol)
                val quote = StockQuote(
                    currentPrice = finnhubQuote.currentPrice,
                    previousClose = if (finnhubQuote.previousClosePrice > 0.0) finnhubQuote.previousClosePrice else finnhubQuote.currentPrice,
                    todayPnLPercent = finnhubQuote.changePercent,
                    highPrice = finnhubQuote.highPrice,
                    lowPrice = finnhubQuote.lowPrice,
                    historicalCloses = historical
                )
                return@withContext Result.success(quote)
            }

            // Direct fallback to Yahoo Finance
            val fallback = fetchYahooFinanceQuote(symbol)
            if (fallback != null && fallback.currentPrice > 0.0) {
                return@withContext Result.success(fallback)
            }

            Result.failure(Exception("Could not retrieve market quote for $symbol"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getExchangeRates(baseCurrency: String = "USD"): Map<String, Double> = withContext(Dispatchers.IO) {
        try {
            val url = "${proxyBaseUrl.trimEnd('/')}/exchangerate/latest/$baseCurrency"
            val request = Request.Builder()
                .url(url)
                .header("x-proxy-secret", proxySecret)
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val bodyStr = response.body?.string() ?: return@withContext emptyMap()
                    val parsed = json.decodeFromString<ExchangeRateResponse>(bodyStr)
                    return@withContext parsed.conversion_rates
                }
            }
        } catch (_: Exception) {
        }
        // Fallback default FX
        mapOf("USD" to 1.0, "TWD" to 32.0, "EUR" to 0.92, "JPY" to 153.0)
    }

    private fun fetchFinnhubQuote(symbol: String): FinnhubQuoteResponse? {
        return try {
            val url = "${proxyBaseUrl.trimEnd('/')}/finnhub/quote?symbol=$symbol"
            val request = Request.Builder()
                .url(url)
                .header("x-proxy-secret", proxySecret)
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: return null
                    json.decodeFromString<FinnhubQuoteResponse>(body)
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchYahooFinanceQuote(symbol: String): StockQuote? {
        return try {
            val url = "https://query2.finance.yahoo.com/v8/finance/chart/$symbol?range=1y&interval=1d"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val jsonStr = response.body?.string() ?: return null

                val root = JSONObject(jsonStr)
                val chart = root.getJSONObject("chart")
                val result = chart.getJSONArray("result").getJSONObject(0)
                val meta = result.getJSONObject("meta")
                val currentPrice = meta.getDouble("regularMarketPrice")
                val previousClose = meta.optDouble("chartPreviousClose", currentPrice)
                val todayPnLPercent = if (previousClose > 0.0) ((currentPrice - previousClose) / previousClose) * 100 else 0.0

                val closes = parseYahooCloses(result)
                StockQuote(
                    currentPrice = currentPrice,
                    previousClose = previousClose,
                    todayPnLPercent = todayPnLPercent,
                    highPrice = meta.optDouble("regularMarketDayHigh", currentPrice),
                    lowPrice = meta.optDouble("regularMarketDayLow", currentPrice),
                    historicalCloses = closes
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchYahooHistoricalCloses(symbol: String): List<DailyClose> {
        return try {
            val url = "https://query2.finance.yahoo.com/v8/finance/chart/$symbol?range=1y&interval=1d"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val jsonStr = response.body?.string() ?: return emptyList()
                val root = JSONObject(jsonStr)
                val result = root.getJSONObject("chart").getJSONArray("result").getJSONObject(0)
                parseYahooCloses(result)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseYahooCloses(resultJson: JSONObject): List<DailyClose> {
        val list = mutableListOf<DailyClose>()
        try {
            val timestamps = resultJson.getJSONArray("timestamp")
            val indicators = resultJson.getJSONObject("indicators")
            val quoteObj = indicators.getJSONArray("quote").getJSONObject(0)
            val closeArray = quoteObj.getJSONArray("close")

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
