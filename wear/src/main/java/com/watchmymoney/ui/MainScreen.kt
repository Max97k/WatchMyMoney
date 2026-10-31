package com.watchmymoney.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.TimeText
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.watchmymoney.data.UserConfig
import com.watchmymoney.model.PortfolioSnapshotDto
import com.watchmymoney.model.WearSyncConstants
import com.watchmymoney.portfolio.data.PortfolioRepository
import com.watchmymoney.portfolio.ui.PortfolioDetailScreen
import com.watchmymoney.portfolio.ui.portfolioDashboardItems
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    initialRoute: String? = null,
    viewModel: SalaryViewModel = viewModel()
) {
    val userConfigState by viewModel.userConfig.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val portfolioRepo = remember { PortfolioRepository.getInstance(context) }
    val snapshot by portfolioRepo.snapshotFlow.collectAsStateWithLifecycle(initialValue = null)
    val navController = rememberSwipeDismissableNavController()

    if (userConfigState == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    val startDestination = remember(initialRoute) {
        if (!initialRoute.isNullOrBlank()) {
            initialRoute
        } else {
            val hasSalary = (userConfigState?.annualSalary ?: 0.0) > 0.0
            if (!hasSalary && snapshot == null) {
                "onboarding"
            } else {
                "ticker"
            }
        }
    }

    AppScaffold(
        timeText = { TimeText() }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            SwipeDismissableNavHost(
                navController = navController,
                startDestination = startDestination
            ) {
            composable("ticker") {
                val currentConfig by viewModel.userConfig.collectAsStateWithLifecycle()
                val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
                val scope = rememberCoroutineScope()

                LaunchedEffect(initialRoute) {
                    if (initialRoute == "portfolio_detail") {
                        // Scroll directly to the portfolio header/hero section in the unified vertical dashboard
                        listState.animateScrollToItem(1)
                    }
                }

                currentConfig?.let { cfg ->
                    ScreenScaffold(
                        scrollState = listState
                    ) {
                        UnifiedDashboardScreen(
                            userConfig = cfg,
                            snapshot = snapshot,
                            listState = listState,
                            onEditSalaryOrSettingsClick = {
                                if (cfg.annualSalary <= 0.0) {
                                    navController.navigate("onboarding")
                                } else {
                                    navController.navigate("settings")
                                }
                            },
                            onScrollToPortfolioClick = {
                                scope.launch {
                                    listState.animateScrollToItem(1)
                                }
                            }
                        )
                    }
                }
            }

            composable("settings") {
                val currentConfig by viewModel.userConfig.collectAsStateWithLifecycle()
                currentConfig?.let { cfg ->
                    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
                    ScreenScaffold(
                        scrollState = listState
                    ) {
                        SettingsScreen(
                            userConfig = cfg,
                            listState = listState,
                            onEditSalaryClick = {
                                navController.navigate("onboarding")
                            },
                            onCurrencyChange = { newSymbol ->
                                viewModel.updateCurrencySymbol(newSymbol)
                            },
                            onResetHourChange = { newHour ->
                                viewModel.updateResetHour(newHour)
                            },
                            onPortfolioClick = {
                                navController.navigate("portfolio_detail")
                            }
                        )
                    }
                }
            }

            composable("onboarding") {
                val currentConfig by viewModel.userConfig.collectAsStateWithLifecycle()
                val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
                ScreenScaffold(
                    scrollState = listState
                ) {
                    OnboardingScreen(
                        initialSalary = currentConfig?.annualSalary ?: 0.0,
                        currencySymbol = currentConfig?.currencySymbol ?: "$",
                        listState = listState,
                        onSalarySet = { newSalary ->
                            viewModel.updateAnnualSalary(newSalary)
                            navController.navigate("ticker") {
                                popUpTo("onboarding") { inclusive = true }
                            }
                        },
                        onCancel = {
                            if (!navController.popBackStack()) {
                                navController.navigate("ticker")
                            }
                        }
                    )
                }
            }

            composable("portfolio_detail") {
                val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
                ScreenScaffold(
                    scrollState = listState
                ) {
                    PortfolioDetailScreen(
                        snapshot = snapshot,
                        listState = listState
                    )
                }
            }
        }

        // Top Vignette Gradient: 32.dp height scrim (Color.Black -> Color.Transparent)
        // Ensures elements smoothly fade out as they scroll behind TimeText
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black, Color.Transparent)
                    )
                )
        )
    }
}
}

@Composable
fun UnifiedDashboardScreen(
    userConfig: UserConfig,
    snapshot: PortfolioSnapshotDto?,
    listState: ScalingLazyListState = rememberScalingLazyListState(initialCenterItemIndex = 0),
    onEditSalaryOrSettingsClick: () -> Unit,
    onScrollToPortfolioClick: () -> Unit
) {
    // Observe whether the salary card (item index 0) is currently visible in the viewport
    val isSalaryCardVisible by remember {
        derivedStateOf {
            val visibleItems = listState.layoutInfo.visibleItemsInfo
            visibleItems.isEmpty() || visibleItems.any { it.index == 0 }
        }
    }

    val defaultHorizon = remember(snapshot?.preferredMetric, snapshot?.totalCostBasis) {
        if (snapshot?.preferredMetric == WearSyncConstants.METRIC_TOTAL && (snapshot.totalCostBasis > 0.0)) {
            WearSyncConstants.HORIZON_TOTAL
        } else {
            "1D"
        }
    }
    var selectedHorizon by remember(defaultHorizon) { mutableStateOf(defaultHorizon) }

    ScalingLazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        autoCentering = null,
        contentPadding = PaddingValues(top = 28.dp, bottom = 36.dp, start = 10.dp, end = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Index 0: Live Salary Ticker Section (Pauses 60fps loop when scrolled off screen)
        item(key = "salary_ticker_section") {
            TickerScreen(
                annualSalary = userConfig.annualSalary,
                currencySymbol = userConfig.currencySymbol,
                resetHour = userConfig.resetHour,
                onEditClick = onEditSalaryOrSettingsClick,
                onPortfolioClick = onScrollToPortfolioClick,
                isActive = isSalaryCardVisible,
                embeddedInList = true
            )
        }

        // Index 1+: Investment Portfolio Summary Hero & Holdings Breakdown
        portfolioDashboardItems(
            snapshot = snapshot,
            selectedHorizon = selectedHorizon,
            onCycleHorizon = {
                val idx = WearSyncConstants.HORIZONS.indexOf(selectedHorizon)
                val nextIdx = if (idx >= 0) (idx + 1) % WearSyncConstants.HORIZONS.size else 0
                selectedHorizon = WearSyncConstants.HORIZONS[nextIdx]
            }
        )
    }
}
