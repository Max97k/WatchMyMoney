package com.watchmymoney.phone.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watchmymoney.model.PortfolioSnapshotDto
import com.watchmymoney.model.WearSyncConstants
import com.watchmymoney.phone.R
import java.text.DecimalFormat

@Composable
fun PortfolioHeroCard(
    snapshot: PortfolioSnapshotDto?,
    baseCurrency: String,
    colorConvention: String,
    selectedHorizon: String,
    isSyncing: Boolean,
    connectedWatchName: String?,
    onSelectHorizon: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val formatter = DecimalFormat("#,##0.00")
    val percentFmt = DecimalFormat("0.00")
    val baseSym = WearSyncConstants.currencySymbolFor(baseCurrency)

    val totalValue = snapshot?.totalValue ?: 0.0
    val totalCost = snapshot?.totalCostBasis ?: 0.0

    val (pnlAmount, pnlPercent) = when (selectedHorizon) {
        WearSyncConstants.HORIZON_TOTAL -> Pair(
            snapshot?.totalReturnAmount ?: 0.0,
            snapshot?.totalReturnRate ?: 0.0
        )
        "1D" -> Pair(
            snapshot?.todayPnLAmount ?: 0.0,
            snapshot?.todayPnLPercent ?: 0.0
        )
        else -> {
            val h = snapshot?.portfolioHorizons?.get(selectedHorizon)
            Pair(h?.returnAmount ?: 0.0, h?.returnPercent ?: 0.0)
        }
    }

    val isPositive = pnlAmount >= 0.0
    val posColor = if (colorConvention == WearSyncConstants.COLOR_CONVENTION_TW) Color(0xFFEF4444) else Color(0xFF10B981)
    val negColor = if (colorConvention == WearSyncConstants.COLOR_CONVENTION_TW) Color(0xFF10B981) else Color(0xFFEF4444)
    val gainColor = if (isPositive) posColor else negColor
    val sign = if (isPositive) "+" else "-"

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.hero_net_worth),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isSyncing) {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(
                            text = stringResource(R.string.hero_syncing),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    } else if (connectedWatchName != null) {
                        Icon(
                            imageVector = Icons.Default.Watch,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(
                            text = stringResource(R.string.hero_watch_connected, connectedWatchName),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    } else {
                        Text(
                            text = "Standalone Mode",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "$baseSym${formatter.format(totalValue)}",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "$sign${percentFmt.format(kotlin.math.abs(pnlPercent))}% ($sign$baseSym${formatter.format(kotlin.math.abs(pnlAmount))})",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = gainColor
                )

                if (totalCost > 0.0) {
                    Text(
                        text = "•",
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.5f)
                    )
                    Text(
                        text = stringResource(R.string.hero_cost_basis, "$baseSym${formatter.format(totalCost)}"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val horizons = listOf(
                WearSyncConstants.HORIZON_TOTAL,
                "1D",
                "5D",
                "1M",
                "6M",
                "1Y"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                horizons.forEach { horizon ->
                    val isSelected = horizon == selectedHorizon
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectHorizon(horizon) },
                        label = {
                            Text(
                                text = horizon,
                                maxLines = 1,
                                softWrap = false,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }
        }
    }
}
