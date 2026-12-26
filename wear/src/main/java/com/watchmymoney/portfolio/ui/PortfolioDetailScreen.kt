package com.watchmymoney.portfolio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnScope
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnState
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.TransformationSpec
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.watchmymoney.R
import com.watchmymoney.logic.TimeProvider
import com.watchmymoney.model.HoldingItemSnapshotDto
import com.watchmymoney.model.PortfolioSnapshotDto
import com.watchmymoney.model.WearSyncConstants
import com.watchmymoney.portfolio.data.PortfolioRepository
import java.text.DecimalFormat
import java.util.Locale
import kotlin.math.abs

@Composable
fun PortfolioDetailScreen(
    snapshot: PortfolioSnapshotDto?,
    listState: TransformingLazyColumnState = rememberTransformingLazyColumnState(),
    contentPadding: PaddingValues = PaddingValues(top = 28.dp, bottom = 36.dp, start = 10.dp, end = 10.dp)
) {
    val defaultHorizon = remember(snapshot?.preferredMetric, snapshot?.totalCostBasis) {
        if (snapshot?.preferredMetric == WearSyncConstants.METRIC_TOTAL && (snapshot.totalCostBasis > 0.0)) {
            WearSyncConstants.HORIZON_TOTAL
        } else {
            "1D"
        }
    }
    var selectedHorizon by remember(defaultHorizon) { mutableStateOf(defaultHorizon) }
    val transformationSpec = rememberTransformationSpec()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TransformingLazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = contentPadding,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            portfolioDashboardItems(
                snapshot = snapshot,
                selectedHorizon = selectedHorizon,
                transformationSpec = transformationSpec,
                onCycleHorizon = {
                    val idx = WearSyncConstants.HORIZONS.indexOf(selectedHorizon)
                    val nextIdx = if (idx >= 0) (idx + 1) % WearSyncConstants.HORIZONS.size else 0
                    selectedHorizon = WearSyncConstants.HORIZONS[nextIdx]
                }
            )
        }
    }
}

fun TransformingLazyColumnScope.portfolioDashboardItems(
    snapshot: PortfolioSnapshotDto?,
    selectedHorizon: String,
    transformationSpec: TransformationSpec? = null,
    onCycleHorizon: () -> Unit
) {
    item(key = "portfolio_header") {
        val headerModifier = if (transformationSpec != null) {
            Modifier.transformedHeight(this, transformationSpec)
        } else {
            Modifier
        }
        ListHeader(
            modifier = headerModifier,
            transformation = transformationSpec?.let { SurfaceTransformation(it) }
        ) {
            Text(
                text = stringResource(R.string.title_portfolio),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }

    if (snapshot == null || (snapshot.items.isEmpty() && snapshot.totalValue <= 0.0)) {
        item(key = "portfolio_empty") {
            val cardModifier = Modifier
                .fillMaxWidth()
                .let { if (transformationSpec != null) it.transformedHeight(this, transformationSpec) else it }
            Card(
                onClick = {},
                modifier = cardModifier,
                transformation = transformationSpec?.let { SurfaceTransformation(it) },
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.portfolio_empty_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.portfolio_empty_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        return
    }

    // Portfolio Hero Card
    item(key = "portfolio_hero") {
        val cardModifier = Modifier
            .fillMaxWidth()
            .let { if (transformationSpec != null) it.transformedHeight(this, transformationSpec) else it }
        PortfolioWatchHeroCard(
            snapshot = snapshot,
            selectedHorizon = selectedHorizon,
            modifier = cardModifier,
            transformation = transformationSpec?.let { SurfaceTransformation(it) },
            onClick = onCycleHorizon
        )
    }

    // 48dp Accessible Horizon Cycle Button
    item(key = "portfolio_horizon_button") {
        val btnModifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .let { if (transformationSpec != null) it.transformedHeight(this, transformationSpec) else it }
        FilledTonalButton(
            onClick = onCycleHorizon,
            modifier = btnModifier,
            transformation = transformationSpec?.let { SurfaceTransformation(it) },
            label = {
                Text(
                    text = stringResource(R.string.portfolio_cycle_horizon, selectedHorizon),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = null
                )
            }
        )
    }

    // Holdings Header
    item(key = "portfolio_holdings_header") {
        Text(
            text = stringResource(R.string.portfolio_holdings_header, snapshot.items.size),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
        )
    }

    // Individual Holding Cards
    items(snapshot.items, key = { "holding_${it.symbol}" }) { item ->
        val cardModifier = Modifier
            .fillMaxWidth()
            .let { if (transformationSpec != null) it.transformedHeight(this, transformationSpec) else it }
        HoldingCardItem(
            item = item,
            selectedHorizon = selectedHorizon,
            baseCurrency = snapshot.baseCurrency,
            colorConvention = snapshot.colorConvention,
            modifier = cardModifier,
            transformation = transformationSpec?.let { SurfaceTransformation(it) },
            onClick = onCycleHorizon
        )
    }
}

@Composable
fun PortfolioWatchHeroCard(
    snapshot: PortfolioSnapshotDto,
    selectedHorizon: String,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null,
    onClick: () -> Unit
) {
    val currSymbol = WearSyncConstants.currencySymbolFor(snapshot.baseCurrency)
    val totalStr = "$currSymbol${String.format(Locale.US, "%,.0f", snapshot.totalValue)}"
    val ageText = PortfolioRepository.formatRelativeTime(snapshot.timestampMillis, TimeProvider.currentTimeMillis())

    val (pnlPercent, pnlAmount) = when (selectedHorizon) {
        WearSyncConstants.HORIZON_TOTAL -> {
            if (snapshot.totalCostBasis > 0.0) {
                Pair(snapshot.totalReturnRate, snapshot.totalReturnAmount)
            } else {
                Pair(snapshot.todayPnLPercent, snapshot.todayPnLAmount)
            }
        }
        "1D" -> Pair(snapshot.todayPnLPercent, snapshot.todayPnLAmount)
        else -> {
            val h = snapshot.portfolioHorizons[selectedHorizon]
            Pair(h?.returnPercent ?: 0.0, h?.returnAmount ?: 0.0)
        }
    }

    val sign = if (pnlAmount >= 0) "+" else "-"
    val isTw = snapshot.colorConvention == WearSyncConstants.COLOR_CONVENTION_TW
    val positiveColor = if (isTw) Color(0xFFEF5350) else Color(0xFF4CAF50)
    val negativeColor = if (isTw) Color(0xFF4CAF50) else Color(0xFFEF5350)
    val pnlColor = if (pnlAmount >= 0) positiveColor else negativeColor
    val pnlStr = String.format(Locale.US, "%s%s%,.0f (%s%.1f%%)", sign, currSymbol, abs(pnlAmount), sign, abs(pnlPercent))

    Card(
        onClick = onClick,
        modifier = modifier,
        transformation = transformation,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "🕒 $ageText",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
            Text(
                text = totalStr,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = "$selectedHorizon: $pnlStr",
                style = MaterialTheme.typography.bodySmall,
                color = pnlColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (snapshot.totalCostBasis > 0.0) {
                val costStr = "$currSymbol${String.format(Locale.US, "%,.0f", snapshot.totalCostBasis)}"
                Text(
                    text = stringResource(R.string.portfolio_cost_basis_label, costStr),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun HoldingCardItem(
    item: HoldingItemSnapshotDto,
    selectedHorizon: String,
    baseCurrency: String,
    colorConvention: String,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null,
    onClick: () -> Unit
) {
    val horizonStats = when (selectedHorizon) {
        WearSyncConstants.HORIZON_TOTAL -> {
            if (item.costBasisValueBaseCurrency > 0.0 || item.nativeCostBasis > 0.0) {
                Pair(item.unrealizedPnLPercent, item.unrealizedPnLAmountBaseCurrency)
            } else {
                Pair(item.todayPnLPercent, item.todayPnLAmountBaseCurrency)
            }
        }
        "1D" -> Pair(item.todayPnLPercent, item.todayPnLAmountBaseCurrency)
        else -> {
            val h = item.horizons[selectedHorizon]
            Pair(h?.returnPercent ?: 0.0, h?.returnAmount ?: 0.0)
        }
    }
    val returnPercent = horizonStats.first
    val returnAmount = horizonStats.second
    val sign = if (returnAmount >= 0) "+" else "-"

    val isTw = colorConvention == WearSyncConstants.COLOR_CONVENTION_TW
    val positiveColor = if (isTw) Color(0xFFEF5350) else Color(0xFF4CAF50)
    val negativeColor = if (isTw) Color(0xFF4CAF50) else Color(0xFFEF5350)
    val returnColor = if (returnAmount >= 0) positiveColor else negativeColor

    val sharesStr = WearSyncConstants.formatShares(item.shares)
    val priceFmt = DecimalFormat("#,##0.##")
    val baseSymbol = WearSyncConstants.currencySymbolFor(baseCurrency)

    Card(
        onClick = onClick,
        modifier = modifier,
        transformation = transformation,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Row 1: Symbol on left, Total Holding Valuation on right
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
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "$baseSymbol${String.format(Locale.US, "%,.0f", item.holdingValueBaseCurrency)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            // Row 2: Shares & Price on left, Single-line Return Pill on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$sharesStr sh @ ${priceFmt.format(item.nativeCurrentPrice)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(returnColor.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "%s%.1f%%", sign, abs(returnPercent)),
                        style = MaterialTheme.typography.labelSmall,
                        color = returnColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
