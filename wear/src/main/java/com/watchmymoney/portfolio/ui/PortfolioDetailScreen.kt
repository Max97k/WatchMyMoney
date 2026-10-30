package com.watchmymoney.portfolio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScrollIndicator
import androidx.wear.compose.material3.Text
import com.watchmymoney.logic.TimeProvider
import com.watchmymoney.model.HoldingItemSnapshotDto
import com.watchmymoney.model.PortfolioSnapshotDto
import com.watchmymoney.model.WearSyncConstants
import com.watchmymoney.portfolio.data.PortfolioRepository
import java.util.Locale

@Composable
fun PortfolioDetailScreen(
    snapshot: PortfolioSnapshotDto?,
    listState: ScalingLazyListState = rememberScalingLazyListState()
) {
    var selectedHorizon by remember { mutableStateOf("1D") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (snapshot == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "No Portfolio Data",
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Sync from phone app",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            return
        }

        ScalingLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                ListHeader {
                    Text(
                        text = "PORTFOLIO",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Freshness skew badge
            item {
                val ageText = PortfolioRepository.formatRelativeTime(snapshot.timestampMillis, TimeProvider.currentTimeMillis())
                Text(
                    text = "🕒 $ageText",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            // Total Value & Selected Horizon P&L
            item {
                val currSymbol = when (snapshot.baseCurrency.uppercase(Locale.US)) {
                    "USD" -> "$"
                    "TWD" -> "NT$"
                    "EUR" -> "€"
                    "GBP" -> "£"
                    "JPY" -> "¥"
                    else -> "$"
                }
                val totalStr = "$currSymbol${String.format(Locale.US, "%,.0f", snapshot.totalValue)}"

                val horizonStats = if (selectedHorizon == "1D") {
                    Pair(snapshot.todayPnLPercent, snapshot.todayPnLAmount)
                } else {
                    val h = snapshot.portfolioHorizons[selectedHorizon]
                    Pair(h?.returnPercent ?: 0.0, h?.returnAmount ?: 0.0)
                }

                val pnlPercent = horizonStats.first
                val pnlAmount = horizonStats.second
                val sign = if (pnlAmount >= 0) "+" else ""
                val pnlColor = if (pnlAmount >= 0) Color(0xFF4CAF50) else Color(0xFFF44336)
                val pnlStr = String.format(Locale.US, "%s%,.0f (%s%.1f%%)", sign, pnlAmount, sign, pnlPercent)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = totalStr,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$selectedHorizon: $pnlStr",
                        style = MaterialTheme.typography.bodyMedium,
                        color = pnlColor,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Horizon Selector Buttons (Row 1: 1D, 3D, 5D | Row 2: 1M, 3M, 6M, 1Y)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        listOf("1D", "3D", "5D").forEach { horizon ->
                            HorizonChip(
                                label = horizon,
                                isSelected = selectedHorizon == horizon,
                                onClick = { selectedHorizon = horizon }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        listOf("1M", "3M", "6M", "1Y").forEach { horizon ->
                            HorizonChip(
                                label = horizon,
                                isSelected = selectedHorizon == horizon,
                                onClick = { selectedHorizon = horizon }
                            )
                        }
                    }
                }
            }

            // Holdings List Header
            item {
                Text(
                    text = "HOLDINGS (${snapshot.items.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                )
            }

            // Individual Holdings
            items(snapshot.items) { item ->
                HoldingCardItem(
                    item = item,
                    selectedHorizon = selectedHorizon,
                    baseCurrency = snapshot.baseCurrency
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        ScrollIndicator(
            state = listState,
            modifier = Modifier.align(Alignment.CenterEnd)
        )
    }
}

@Composable
private fun HorizonChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val bg = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer
    val contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface

    Box(
        modifier = Modifier
            .background(bg, shape = RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = contentColor
        )
    }
}

@Composable
private fun HoldingCardItem(
    item: HoldingItemSnapshotDto,
    selectedHorizon: String,
    baseCurrency: String
) {
    val horizonStats = if (selectedHorizon == "1D") {
        Pair(item.todayPnLPercent, item.todayPnLAmountBaseCurrency)
    } else {
        val h = item.horizons[selectedHorizon]
        Pair(h?.returnPercent ?: 0.0, h?.returnAmount ?: 0.0)
    }
    val returnPercent = horizonStats.first
    val returnAmount = horizonStats.second
    val sign = if (returnAmount >= 0) "+" else ""
    val returnColor = if (returnAmount >= 0) Color(0xFF4CAF50) else Color(0xFFF44336)

    Card(
        onClick = {},
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.symbol,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = String.format(Locale.US, "%,.0f %s", item.holdingValueBaseCurrency, baseCurrency),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = String.format(Locale.US, "%.0f sh @ %.1f", item.shares, item.nativeCurrentPrice),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = String.format(Locale.US, "%s%.1f%% (%s%,.0f)", sign, returnPercent, sign, returnAmount),
                    style = MaterialTheme.typography.labelSmall,
                    color = returnColor,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
