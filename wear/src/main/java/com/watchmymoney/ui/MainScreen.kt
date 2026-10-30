package com.watchmymoney.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.watchmymoney.portfolio.data.PortfolioRepository
import com.watchmymoney.portfolio.ui.PortfolioDetailScreen

@Composable
fun MainScreen(
    initialRoute: String? = null,
    viewModel: SalaryViewModel = viewModel()
) {
    val userConfigState by viewModel.userConfig.collectAsStateWithLifecycle()
    val navController = rememberSwipeDismissableNavController()

    LaunchedEffect(initialRoute) {
        if (!initialRoute.isNullOrBlank() && navController.currentDestination?.route != initialRoute) {
            navController.navigate(initialRoute)
        }
    }

    if (userConfigState == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    val startDestination = remember {
        if ((userConfigState?.annualSalary ?: 0.0) <= 0.0) "onboarding" else "ticker"
    }

    AppScaffold {
        SwipeDismissableNavHost(
            navController = navController,
            startDestination = startDestination
        ) {
            composable("ticker") {
                val currentConfig by viewModel.userConfig.collectAsStateWithLifecycle()
                currentConfig?.let { cfg ->
                    ScreenScaffold {
                        TickerScreen(
                            annualSalary = cfg.annualSalary,
                            currencySymbol = cfg.currencySymbol,
                            resetHour = cfg.resetHour,
                            onEditClick = {
                                navController.navigate("settings")
                            },
                            onPortfolioClick = {
                                navController.navigate("portfolio_detail")
                            }
                        )
                    }
                }
            }

            composable("settings") {
                val currentConfig by viewModel.userConfig.collectAsStateWithLifecycle()
                currentConfig?.let { cfg ->
                    val listState = rememberScalingLazyListState()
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
                val listState = rememberScalingLazyListState()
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
                        onCancel = if ((currentConfig?.annualSalary ?: 0.0) > 0.0) {
                            { navController.popBackStack() }
                        } else null
                    )
                }
            }

            composable("portfolio_detail") {
                val context = LocalContext.current
                val repo = remember { PortfolioRepository.getInstance(context) }
                val snapshot by repo.snapshotFlow.collectAsStateWithLifecycle(initialValue = null)
                val listState = rememberScalingLazyListState()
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
    }
}
