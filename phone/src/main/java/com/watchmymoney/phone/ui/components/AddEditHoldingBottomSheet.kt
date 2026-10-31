package com.watchmymoney.phone.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watchmymoney.phone.R
import com.watchmymoney.phone.data.local.HoldingEntity
import com.watchmymoney.phone.ui.QuotePreviewState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditHoldingBottomSheet(
    editingHolding: HoldingEntity?,
    quotePreview: QuotePreviewState?,
    onVerifySymbol: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (id: Long, symbol: String, name: String, shares: Double, costBasis: Double, currency: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var symbol by remember { mutableStateOf(editingHolding?.symbol.orEmpty()) }
    var name by remember { mutableStateOf(editingHolding?.name.orEmpty()) }
    var sharesStr by remember {
        mutableStateOf(if (editingHolding != null && editingHolding.shares > 0.0) editingHolding.shares.toString() else "")
    }
    var costBasisStr by remember {
        mutableStateOf(if (editingHolding != null && editingHolding.costBasis > 0.0) editingHolding.costBasis.toString() else "")
    }
    var currency by remember { mutableStateOf(editingHolding?.currency ?: "USD") }

    LaunchedEffect(quotePreview) {
        if (quotePreview != null && !quotePreview.isLoading && quotePreview.price > 0.0) {
            if (name.isBlank() && quotePreview.shortName.isNotBlank()) {
                name = quotePreview.shortName
            }
            if (currency.isBlank() || currency == "USD") {
                if (quotePreview.currency.isNotBlank()) {
                    currency = quotePreview.currency
                }
            }
        }
    }

    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = if (editingHolding == null) {
                    stringResource(R.string.action_add_holding)
                } else {
                    stringResource(R.string.action_edit_holding)
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = symbol,
                    onValueChange = { symbol = it },
                    label = { Text(stringResource(R.string.field_symbol_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.weight(1f)
                )

                OutlinedButton(
                    onClick = {
                        focusManager.clearFocus()
                        onVerifySymbol(symbol)
                    },
                    enabled = symbol.isNotBlank() && !(quotePreview?.isLoading == true)
                ) {
                    if (quotePreview?.isLoading == true) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(R.string.action_verify_ticker), fontSize = 12.sp)
                    }
                }
            }

            if (quotePreview != null && !quotePreview.isLoading) {
                if (quotePreview.errorMessage != null) {
                    Text(
                        text = quotePreview.errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else if (quotePreview.price > 0.0) {
                    Text(
                        text = "✓ ${quotePreview.shortName.ifBlank { quotePreview.symbol }}: ${quotePreview.currency} ${quotePreview.price}",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.field_name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = sharesStr,
                onValueChange = { sharesStr = it },
                label = { Text(stringResource(R.string.field_shares_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = costBasisStr,
                onValueChange = { costBasisStr = it },
                label = { Text(stringResource(R.string.field_cost_basis_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = currency,
                onValueChange = { currency = it },
                label = { Text(stringResource(R.string.field_currency_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }

                Button(
                    onClick = {
                        focusManager.clearFocus()
                        val shares = sharesStr.toDoubleOrNull() ?: 0.0
                        val cost = costBasisStr.toDoubleOrNull() ?: 0.0
                        if (symbol.isNotBlank() && shares > 0.0) {
                            onConfirm(
                                editingHolding?.id ?: 0L,
                                symbol,
                                name,
                                shares,
                                cost,
                                currency
                            )
                        }
                    },
                    enabled = symbol.isNotBlank() && (sharesStr.toDoubleOrNull() ?: 0.0) > 0.0
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
