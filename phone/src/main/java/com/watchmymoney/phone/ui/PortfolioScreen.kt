package com.watchmymoney.phone.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.watchmymoney.model.WearSyncConstants
import com.watchmymoney.phone.R
import com.watchmymoney.phone.data.local.HoldingEntity
import com.watchmymoney.phone.ui.components.AddEditHoldingBottomSheet
import com.watchmymoney.phone.ui.components.PortfolioHeroCard
import com.watchmymoney.phone.ui.components.PortfolioSettingsDialog
import java.text.DecimalFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortfolioScreen(
    viewModel: PortfolioViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showHoldingSheet by remember { mutableStateOf(false) }
    var editingHolding by remember { mutableStateOf<HoldingEntity?>(null) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.title_portfolio_companion),
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                actions = {
                    IconButton(onClick = { viewModel.syncNow() }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.action_sync_now)
                        )
                    }
                    IconButton(onClick = { showSettingsDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.action_settings)
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingHolding = null
                    viewModel.clearQuotePreview()
                    showHoldingSheet = true
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.action_add_holding)) }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    PortfolioHeroCard(
                        snapshot = uiState.snapshot,
                        baseCurrency = uiState.settings.baseCurrency,
                        colorConvention = uiState.settings.colorConvention,
                        selectedHorizon = uiState.selectedHorizon,
                        isSyncing = uiState.isSyncing,
                        connectedWatchName = uiState.connectedWatchName,
                        onSelectHorizon = { viewModel.selectHorizon(it) }
                    )
                }

                if (uiState.holdings.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp, horizontal = 24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.empty_holdings_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.empty_holdings_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.outline,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    items(uiState.holdings, key = { it.entity.id }) { uiItem ->
                        HoldingCard(
                            holding = uiItem.entity,
                            snapshotItem = uiItem.snapshotItem,
                            selectedHorizon = uiState.selectedHorizon,
                            baseCurrency = uiState.settings.baseCurrency,
                            colorConvention = uiState.settings.colorConvention,
                            onEdit = {
                                editingHolding = uiItem.entity
                                viewModel.clearQuotePreview()
                                showHoldingSheet = true
                            },
                            onDelete = {
                                viewModel.deleteHolding(uiItem.entity)
                            }
                        )
                    }
                }
            }

            if (showHoldingSheet) {
                AddEditHoldingBottomSheet(
                    editingHolding = editingHolding,
                    quotePreview = uiState.quotePreview,
                    onVerifySymbol = { viewModel.verifyTickerQuote(it) },
                    onDismiss = {
                        showHoldingSheet = false
                        editingHolding = null
                    },
                    onDelete = editingHolding?.let { target ->
                        {
                            viewModel.deleteHolding(target)
                            showHoldingSheet = false
                            editingHolding = null
                        }
                    },
                    onConfirm = { id, symbol, name, shares, costBasis, currency ->
                        viewModel.saveHolding(
                            id = id,
                            symbol = symbol,
                            name = name,
                            shares = shares,
                            costBasis = costBasis,
                            currency = currency
                        )
                        showHoldingSheet = false
                        editingHolding = null
                    }
                )
            }

            if (showSettingsDialog) {
                PortfolioSettingsDialog(
                    currentSettings = uiState.settings,
                    onDismiss = { showSettingsDialog = false },
                    onSave = { baseCurr, colorConv, metric ->
                        viewModel.updateSettings(
                            baseCurrency = baseCurr,
                            colorConvention = colorConv,
                            preferredMetric = metric
                        )
                        showSettingsDialog = false
                    }
                )
            }
        }
    }
}

@Composable
fun HoldingCard(
    holding: HoldingEntity,
    snapshotItem: com.watchmymoney.model.HoldingItemSnapshotDto? = null,
    selectedHorizon: String = WearSyncConstants.HORIZON_TOTAL,
    baseCurrency: String = "USD",
    colorConvention: String = WearSyncConstants.COLOR_CONVENTION_TW,
    onEdit: () -> Unit = {},
    onDelete: () -> Unit = {}
) {
    val formatter = DecimalFormat("#,##0.00")
    val percentFmt = DecimalFormat("0.00")
    val sharesText = WearSyncConstants.formatShares(holding.shares)
    val baseSym = WearSyncConstants.currencySymbolFor(baseCurrency)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Row 1: Symbol + Currency pill on left | Total Market Valuation right-aligned
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = holding.symbol,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = holding.currency,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                if (snapshotItem != null) {
                    Text(
                        text = "$baseSym${formatter.format(snapshotItem.holdingValueBaseCurrency)}",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Row 2: Full Company Name on left | Semantic P&L Pill right-aligned
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = holding.name,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                )

                if (snapshotItem != null) {
                    val (retPercent, retAmount) = when (selectedHorizon) {
                        WearSyncConstants.HORIZON_TOTAL -> Pair(
                            snapshotItem.unrealizedPnLPercent,
                            snapshotItem.unrealizedPnLAmountBaseCurrency
                        )
                        "1D" -> Pair(
                            snapshotItem.todayPnLPercent,
                            snapshotItem.todayPnLAmountBaseCurrency
                        )
                        else -> {
                            val h = snapshotItem.horizons[selectedHorizon]
                            Pair(h?.returnPercent ?: 0.0, h?.returnAmount ?: 0.0)
                        }
                    }
                    val isPos = retAmount >= 0.0
                    val posColor = if (colorConvention == WearSyncConstants.COLOR_CONVENTION_TW) {
                        Color(0xFFDC2626)
                    } else {
                        Color(0xFF059669)
                    }
                    val negColor = if (colorConvention == WearSyncConstants.COLOR_CONVENTION_TW) {
                        Color(0xFF059669)
                    } else {
                        Color(0xFFDC2626)
                    }
                    val semanticColor = if (isPos) posColor else negColor
                    val sign = if (isPos) "+" else "-"

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(semanticColor.copy(alpha = 0.12f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "$sign${percentFmt.format(kotlin.math.abs(retPercent))}% ($sign$baseSym${formatter.format(kotlin.math.abs(retAmount))})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = semanticColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Row 3: Shares & Avg Cost on left | Live Market Price right-aligned
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$sharesText sh @ ${holding.currency} ${formatter.format(holding.costBasis)}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.outline
                )

                if (snapshotItem != null) {
                    Text(
                        text = "Now ${holding.currency} ${formatter.format(snapshotItem.nativeCurrentPrice)}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun AddHoldingDialog(
    onDismiss: () -> Unit,
    onConfirm: (symbol: String, name: String, shares: Double, costBasis: Double, currency: String) -> Unit
) {
    var symbol by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var sharesStr by remember { mutableStateOf("") }
    var costBasisStr by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("USD") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Holding") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = symbol,
                    onValueChange = { symbol = it },
                    label = { Text("Symbol (e.g. NVDA, 2330.TW)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters)
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name (Optional)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = sharesStr,
                    onValueChange = { sharesStr = it },
                    label = { Text("Shares (e.g. 10.5)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                OutlinedTextField(
                    value = costBasisStr,
                    onValueChange = { costBasisStr = it },
                    label = { Text("Cost Basis Per Share") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                OutlinedTextField(
                    value = currency,
                    onValueChange = { currency = it },
                    label = { Text("Currency (USD, TWD, EUR)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val shares = sharesStr.toDoubleOrNull() ?: 0.0
                    val cost = costBasisStr.toDoubleOrNull() ?: 0.0
                    if (symbol.isNotBlank() && shares > 0.0) {
                        onConfirm(symbol, name, shares, cost, currency.ifBlank { "USD" })
                    }
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
