package com.watchmymoney

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.dynamicColorScheme
import com.watchmymoney.data.SalaryRepository
import com.watchmymoney.data.dataStore
import com.watchmymoney.model.HoldingItemSnapshotDto
import com.watchmymoney.model.HorizonStatsDto
import com.watchmymoney.model.PortfolioSnapshotDto
import com.watchmymoney.model.WearSyncConstants
import com.watchmymoney.portfolio.data.PortfolioRepository
import com.watchmymoney.ui.MainScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val deepLinkRoute = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).let { controller ->
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        handleIntent(intent)

        setContent {
            val dynamicColors = dynamicColorScheme(LocalContext.current)
            val currentConfig = LocalConfiguration.current
            val roundConfig = Configuration(currentConfig).apply {
                screenLayout = (screenLayout and Configuration.SCREENLAYOUT_ROUND_MASK.inv()) or Configuration.SCREENLAYOUT_ROUND_YES
            }
            CompositionLocalProvider(LocalConfiguration provides roundConfig) {
                MaterialTheme(
                    colorScheme = dynamicColors ?: ColorScheme()
                ) {
                    MainScreen(initialRoute = deepLinkRoute.value)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val route = intent?.getStringExtra("route")
        if (route != null) {
            deepLinkRoute.value = route
        }

        if (intent?.getBooleanExtra("mock_sample_portfolio", false) == true) {
            lifecycleScope.launch {
                val repo = PortfolioRepository.getInstance(applicationContext)
                repo.saveSnapshot(createSampleSnapshot())
                val salaryRepo = SalaryRepository(applicationContext.dataStore)
                salaryRepo.updateConfig(annualSalary = 1200000.0)
            }
        }

        val mockJson = intent?.getStringExtra("mock_snapshot_json")
        if (!mockJson.isNullOrBlank()) {
            lifecycleScope.launch {
                val repo = PortfolioRepository.getInstance(applicationContext)
                repo.saveSnapshotJson(mockJson)
            }
        }
    }

    private fun createSampleSnapshot(): PortfolioSnapshotDto {
        val nvda = HoldingItemSnapshotDto(
            symbol = "NVDA",
            name = "NVIDIA Corp",
            shares = 10.0,
            nativeCurrency = "USD",
            nativeCurrentPrice = 204.64,
            nativeCostBasis = 120.0,
            holdingValueBaseCurrency = 2046.40,
            costBasisValueBaseCurrency = 1200.0,
            unrealizedPnLAmountBaseCurrency = 846.40,
            unrealizedPnLPercent = 70.53,
            todayPnLAmountBaseCurrency = -90.20,
            todayPnLPercent = -4.22,
            horizons = mapOf(
                "1D" to HorizonStatsDto(returnPercent = -4.22, returnAmount = -90.20),
                "Total" to HorizonStatsDto(returnPercent = 70.53, returnAmount = 846.40)
            )
        )
        val tsmc = HoldingItemSnapshotDto(
            symbol = "2330.TW",
            name = "TAIWAN SEMICONDUCTOR",
            shares = 100.0,
            nativeCurrency = "TWD",
            nativeCurrentPrice = 2370.0,
            nativeCostBasis = 900.0,
            holdingValueBaseCurrency = 7265.76,
            costBasisValueBaseCurrency = 2759.15,
            unrealizedPnLAmountBaseCurrency = 4506.61,
            unrealizedPnLPercent = 163.33,
            todayPnLAmountBaseCurrency = -137.96,
            todayPnLPercent = -1.86,
            horizons = mapOf(
                "1D" to HorizonStatsDto(returnPercent = -1.86, returnAmount = -137.96),
                "Total" to HorizonStatsDto(returnPercent = 163.33, returnAmount = 4506.61)
            )
        )
        return PortfolioSnapshotDto(
            timestampMillis = System.currentTimeMillis() - 120_000L,
            baseCurrency = "USD",
            totalValue = 9312.16,
            todayPnLAmount = -228.16,
            todayPnLPercent = -2.39,
            totalCostBasis = 3959.15,
            totalReturnAmount = 5353.01,
            totalReturnRate = 135.21,
            colorConvention = WearSyncConstants.COLOR_CONVENTION_TW,
            preferredMetric = WearSyncConstants.METRIC_TOTAL,
            isMarketOpen = true,
            portfolioHorizons = mapOf(
                "1D" to HorizonStatsDto(returnPercent = -2.39, returnAmount = -228.16),
                "Total" to HorizonStatsDto(returnPercent = 135.21, returnAmount = 5353.01)
            ),
            items = listOf(nvda, tsmc)
        )
    }
}
