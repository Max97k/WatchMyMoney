package com.watchmymoney.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.FilledTonalIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.LinearProgressIndicator
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ProgressIndicatorDefaults
import androidx.wear.compose.material3.Text
import com.watchmymoney.R
import com.watchmymoney.logic.SalaryCalculator
import com.watchmymoney.logic.TimeProvider

@Composable
fun TickerScreen(
    annualSalary: Double,
    currencySymbol: String,
    resetHour: Int,
    onEditClick: () -> Unit,
    onPortfolioClick: (() -> Unit)? = null,
    isActive: Boolean = true,
    embeddedInList: Boolean = false
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val isResumed = lifecycleState.isAtLeast(Lifecycle.State.STARTED)

    var earnedAmount by remember { mutableDoubleStateOf(0.0) }
    var dailyProgress by remember { mutableFloatStateOf(0f) }

    // Dual-gated 60Hz loop: only ticks when visible in viewport AND lifecycle is active
    LaunchedEffect(annualSalary, resetHour, isActive, isResumed) {
        if (annualSalary <= 0.0) {
            earnedAmount = 0.0
            dailyProgress = 0f
            return@LaunchedEffect
        }

        var cachedDay = SalaryCalculator.calculateLogicalDay(TimeProvider.currentTimeMillis(), resetHour)
        var startMs = cachedDay.startOfLogicalDay.toEpochMilli()
        var durationMs = cachedDay.logicalDayMs
        var endMs = startMs + durationMs
        val dailySalary = annualSalary / SalaryCalculator.DAYS_PER_YEAR

        // Compute at least one immediate snapshot even if paused
        val initialNow = TimeProvider.currentTimeMillis()
        val initialElapsed = (initialNow - startMs).coerceIn(0L, durationMs)
        val initialFraction = if (durationMs > 0L) initialElapsed.toDouble() / durationMs else 0.0
        earnedAmount = dailySalary * initialFraction
        dailyProgress = initialFraction.toFloat().coerceIn(0f, 1f)

        while (isActive && isResumed) {
            withFrameMillis {
                val now = TimeProvider.currentTimeMillis()
                if (now >= endMs || now < startMs) {
                    cachedDay = SalaryCalculator.calculateLogicalDay(now, resetHour)
                    startMs = cachedDay.startOfLogicalDay.toEpochMilli()
                    durationMs = cachedDay.logicalDayMs
                    endMs = startMs + durationMs
                }

                val elapsed = (now - startMs).coerceIn(0L, durationMs)
                val fraction = if (durationMs > 0L) elapsed.toDouble() / durationMs else 0.0
                earnedAmount = dailySalary * fraction
                dailyProgress = fraction.toFloat().coerceIn(0f, 1f)
            }
        }
    }

    if (embeddedInList) {
        SalaryDashboardCard(
            annualSalary = annualSalary,
            earnedAmount = earnedAmount,
            dailyProgress = dailyProgress,
            currencySymbol = currencySymbol,
            onEditClick = onEditClick,
            onPortfolioClick = onPortfolioClick
        )
    } else {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                progress = { dailyProgress },
                modifier = Modifier.fillMaxSize().padding(4.dp),
                strokeWidth = 3.5.dp,
                colors = ProgressIndicatorDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )

            TickerContentColumn(
                earnedAmount = earnedAmount,
                currencySymbol = currencySymbol,
                onEditClick = onEditClick,
                onPortfolioClick = onPortfolioClick
            )
        }
    }
}

@Composable
private fun SalaryDashboardCard(
    annualSalary: Double,
    earnedAmount: Double,
    dailyProgress: Float,
    currencySymbol: String,
    onEditClick: () -> Unit,
    onPortfolioClick: (() -> Unit)?
) {
    if (annualSalary <= 0.0) {
        FilledTonalButton(
            onClick = onEditClick,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(text = stringResource(R.string.action_setup_salary)) },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.action_edit)
                )
            }
        )
        return
    }

    Card(
        onClick = onEditClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TickerContentColumn(
                earnedAmount = earnedAmount,
                currencySymbol = currencySymbol,
                onEditClick = onEditClick,
                onPortfolioClick = onPortfolioClick
            )
            LinearProgressIndicator(
                progress = { dailyProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun TickerContentColumn(
    earnedAmount: Double,
    currencySymbol: String,
    onEditClick: () -> Unit,
    onPortfolioClick: (() -> Unit)?
) {
    Column(
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.label_you_earned),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary
        )

        val intPart = earnedAmount.toLong()
        val fraction = kotlin.math.abs(earnedAmount - intPart)
        var fractionalInt = kotlin.math.round(fraction * 1_000_000).toLong()
        var finalIntPart = intPart
        if (fractionalInt >= 1_000_000L) {
            fractionalInt -= 1_000_000L
            finalIntPart += if (earnedAmount >= 0) 1L else -1L
        }
        val decimalPart = fractionalInt.toString().padStart(6, '0')
        val integerPart = if (earnedAmount < 0 && finalIntPart == 0L) "-0" else finalIntPart.toString()

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = "$currencySymbol$integerPart"
            }
        ) {
            Text(
                text = "$currencySymbol$integerPart",
                style = MaterialTheme.typography.numeralLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 34.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
            Text(
                text = ".$decimalPart",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = MaterialTheme.colorScheme.tertiary,
                    fontFeatureSettings = "tnum"
                ),
                modifier = Modifier.clearAndSetSemantics {}
            )
        }

        Row(
            modifier = Modifier.padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalIconButton(
                onClick = onEditClick,
                modifier = Modifier.size(48.dp),
                shapes = IconButtonDefaults.animatedShapes()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.action_edit),
                    modifier = Modifier.size(20.dp)
                )
            }
            if (onPortfolioClick != null) {
                FilledTonalIconButton(
                    onClick = onPortfolioClick,
                    modifier = Modifier.size(48.dp),
                    shapes = IconButtonDefaults.animatedShapes()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                        contentDescription = stringResource(R.string.title_portfolio),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
