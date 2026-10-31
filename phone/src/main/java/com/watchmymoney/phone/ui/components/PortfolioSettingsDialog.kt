package com.watchmymoney.phone.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watchmymoney.model.WearSyncConstants
import com.watchmymoney.phone.R
import com.watchmymoney.phone.data.repository.PortfolioSettings

@Composable
fun PortfolioSettingsDialog(
    currentSettings: PortfolioSettings,
    onDismiss: () -> Unit,
    onSave: (baseCurrency: String, colorConvention: String, preferredMetric: String) -> Unit
) {
    var selectedCurrency by remember { mutableStateOf(currentSettings.baseCurrency) }
    var selectedColor by remember { mutableStateOf(currentSettings.colorConvention) }
    var selectedMetric by remember { mutableStateOf(currentSettings.preferredMetric) }

    val currencies = listOf("USD", "TWD", "EUR", "JPY", "GBP", "CAD")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Base Valuation Currency
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.settings_base_currency),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    currencies.chunked(3).forEach { rowCurrencies ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowCurrencies.forEach { curr ->
                                val isSelected = curr == selectedCurrency
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { selectedCurrency = curr }
                                        .padding(vertical = 4.dp)
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = { selectedCurrency = curr }
                                    )
                                    Text(text = curr, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }

                // Market Color Convention
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.settings_color_convention),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedColor = WearSyncConstants.COLOR_CONVENTION_TW }
                    ) {
                        RadioButton(
                            selected = selectedColor == WearSyncConstants.COLOR_CONVENTION_TW,
                            onClick = { selectedColor = WearSyncConstants.COLOR_CONVENTION_TW }
                        )
                        Text(
                            text = stringResource(R.string.settings_color_tw),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedColor = WearSyncConstants.COLOR_CONVENTION_US }
                    ) {
                        RadioButton(
                            selected = selectedColor == WearSyncConstants.COLOR_CONVENTION_US,
                            onClick = { selectedColor = WearSyncConstants.COLOR_CONVENTION_US }
                        )
                        Text(
                            text = stringResource(R.string.settings_color_us),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                // Preferred Metric
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.settings_preferred_metric),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedMetric = WearSyncConstants.METRIC_TOTAL }
                    ) {
                        RadioButton(
                            selected = selectedMetric == WearSyncConstants.METRIC_TOTAL,
                            onClick = { selectedMetric = WearSyncConstants.METRIC_TOTAL }
                        )
                        Text(
                            text = stringResource(R.string.settings_metric_total),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedMetric = WearSyncConstants.METRIC_1D }
                    ) {
                        RadioButton(
                            selected = selectedMetric == WearSyncConstants.METRIC_1D,
                            onClick = { selectedMetric = WearSyncConstants.METRIC_1D }
                        )
                        Text(
                            text = stringResource(R.string.settings_metric_1d),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(selectedCurrency, selectedColor, selectedMetric)
                }
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
