package com.watchmymoney.phone.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Base Valuation Currency (2x3 FilterChip grid instead of raw RadioButtons)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.settings_base_currency),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    currencies.chunked(3).forEach { rowCurrencies ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowCurrencies.forEach { curr ->
                                val isSelected = curr == selectedCurrency
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedCurrency = curr },
                                    label = {
                                        Text(
                                            text = curr,
                                            modifier = Modifier.fillMaxWidth(),
                                            textAlign = TextAlign.Center,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Market Color Convention
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.settings_color_convention),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )

                    SettingOptionCard(
                        label = stringResource(R.string.settings_color_tw),
                        selected = selectedColor == WearSyncConstants.COLOR_CONVENTION_TW,
                        onClick = { selectedColor = WearSyncConstants.COLOR_CONVENTION_TW }
                    )

                    SettingOptionCard(
                        label = stringResource(R.string.settings_color_us),
                        selected = selectedColor == WearSyncConstants.COLOR_CONVENTION_US,
                        onClick = { selectedColor = WearSyncConstants.COLOR_CONVENTION_US }
                    )
                }

                HorizontalDivider()

                // Preferred Metric
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.settings_preferred_metric),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )

                    SettingOptionCard(
                        label = stringResource(R.string.settings_metric_total),
                        selected = selectedMetric == WearSyncConstants.METRIC_TOTAL,
                        onClick = { selectedMetric = WearSyncConstants.METRIC_TOTAL }
                    )

                    SettingOptionCard(
                        label = stringResource(R.string.settings_metric_1d),
                        selected = selectedMetric == WearSyncConstants.METRIC_1D,
                        onClick = { selectedMetric = WearSyncConstants.METRIC_1D }
                    )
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

@Composable
private fun SettingOptionCard(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}
