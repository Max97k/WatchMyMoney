package com.watchmymoney.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScrollIndicator
import androidx.wear.compose.material3.Text
import com.watchmymoney.R
import com.watchmymoney.data.UserConfig
import java.util.Locale

@Composable
fun SettingsScreen(
    userConfig: UserConfig,
    onEditSalaryClick: () -> Unit,
    onCurrencyChange: (String) -> Unit,
    onResetHourChange: (Int) -> Unit,
    onPortfolioClick: (() -> Unit)? = null,
    listState: androidx.wear.compose.foundation.lazy.ScalingLazyListState = rememberScalingLazyListState(initialCenterItemIndex = 0)
) {
    val currencyOptions = listOf("$", "NT$", "€", "£", "¥", "₩")
    val resetHourOptions = listOf(0, 6, 8, 9, 12, 18, 21)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ScalingLazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            autoCentering = null,
            contentPadding = PaddingValues(top = 24.dp, bottom = 32.dp, start = 10.dp, end = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                ListHeader {
                    Text(text = stringResource(R.string.label_settings))
                }
            }

            // 1. 年薪修改
            item {
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onEditSalaryClick,
                    label = { Text(text = stringResource(R.string.label_salary_prompt)) },
                    secondaryLabel = {
                        val formattedSalary = String.format(Locale.US, "%,d", userConfig.annualSalary.toLong())
                        Text(text = "${userConfig.currencySymbol}$formattedSalary")
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.action_edit)
                        )
                    }
                )
            }

            // 2. 貨幣切換
            item {
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val currentIndex = currencyOptions.indexOf(userConfig.currencySymbol)
                        val nextIndex = if (currentIndex >= 0) (currentIndex + 1) % currencyOptions.size else 0
                        onCurrencyChange(currencyOptions[nextIndex])
                    },
                    label = { Text(text = stringResource(R.string.label_currency)) },
                    secondaryLabel = { Text(text = userConfig.currencySymbol) },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.AttachMoney,
                            contentDescription = stringResource(R.string.label_currency)
                        )
                    }
                )
            }

            // 3. 重置時間切換
            item {
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val currentIndex = resetHourOptions.indexOf(userConfig.resetHour)
                        val nextIndex = if (currentIndex >= 0) (currentIndex + 1) % resetHourOptions.size else 0
                        onResetHourChange(resetHourOptions[nextIndex])
                    },
                    label = { Text(text = stringResource(R.string.label_reset_hour)) },
                    secondaryLabel = {
                        val hourStr = stringResource(R.string.format_hour_display, userConfig.resetHour)
                        Text(text = hourStr)
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = stringResource(R.string.label_reset_hour)
                        )
                    }
                )
            }

            // 4. 投資組合
            if (onPortfolioClick != null) {
                item {
                    FilledTonalButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onPortfolioClick,
                        label = { Text(text = stringResource(R.string.title_portfolio)) },
                        secondaryLabel = { Text(text = "View details") },
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                contentDescription = stringResource(R.string.title_portfolio)
                            )
                        }
                    )
                }
            }
        }

        ScrollIndicator(
            state = listState,
            modifier = Modifier.align(Alignment.CenterEnd)
        )
    }
}
