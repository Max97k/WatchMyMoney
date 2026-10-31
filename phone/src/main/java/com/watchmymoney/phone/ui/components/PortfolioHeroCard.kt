package com.watchmymoney.phone.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    val hasHoldings = (snapshot?.items?.isNotEmpty() == true) || totalValue > 0.0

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
    val posColor = if (colorConvention == WearSyncConstants.COLOR_CONVENTION_TW) Color(0xFFDC2626) else Color(0xFF059669)
    val negColor = if (colorConvention == WearSyncConstants.COLOR_CONVENTION_TW) Color(0xFF059669) else Color(0xFFDC2626)
    val gainColor = when {
        !hasHoldings -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.65f)
        isPositive -> posColor
        else -> negColor
    }
    val sign = when {
        !hasHoldings -> ""
        isPositive -> "+"
        else -> "-"
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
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
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                )

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSyncing) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(
                                text = stringResource(R.string.hero_syncing),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        } else if (connectedWatchName != null) {
                            Icon(
                                imageVector = Icons.Default.Watch,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(
                                text = stringResource(R.string.hero_watch_connected, connectedWatchName),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Watch,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(
                                text = stringResource(R.string.hero_watch_ready),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "$baseSym${formatter.format(totalValue)}",
                fontSize = 36.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (hasHoldings) gainColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.4f)
                ) {
                    Text(
                        text = "$sign${percentFmt.format(kotlin.math.abs(pnlPercent))}% ($sign$baseSym${formatter.format(kotlin.math.abs(pnlAmount))})",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = gainColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (totalCost > 0.0) {
                    Text(
                        text = stringResource(R.string.hero_cost_basis, "$baseSym${formatter.format(totalCost)}"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Clean borderless segmented pill selector bar (replaces harsh outlined FilterChips)
            val horizons = listOf(
                WearSyncConstants.HORIZON_TOTAL,
                "1D",
                "5D",
                "1M",
                "6M",
                "1Y"
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    horizons.forEach { horizon ->
                        val isSelected = horizon == selectedHorizon
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else Color.Transparent
                                )
                                .clickable { onSelectHorizon(horizon) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = horizon,
                                maxLines = 1,
                                softWrap = false,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
