package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CurrencyConfig
import com.example.data.Quotation
import com.example.util.FormValidators
import com.example.util.PdfAndWhatsAppHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun RecordPaymentDialog(
    quotation: Quotation,
    currencySymbol: String,
    isBusy: Boolean,
    errorMessage: String?,
    onSave: (amountReceived: Double, dueDate: String) -> Unit,
    onDismiss: () -> Unit
) {
    var amountText by remember(quotation.id) {
        mutableStateOf(
            quotation.amountReceived.takeIf { it > 0.0 }?.let { PdfAndWhatsAppHelper.formatNumber(it) }.orEmpty()
        )
    }
    var dueDate by remember(quotation.id) { mutableStateOf(quotation.dueDate) }
    var amountError by remember(quotation.id) { mutableStateOf<String?>(null) }

    val cleanAmountText = amountText.replace(",", "").trim()
    val enteredAmount = CurrencyConfig.roundAmount(cleanAmountText.toDoubleOrNull() ?: 0.0)
    val balance = quotation.grandTotal - enteredAmount

    KeyboardSafeFormDialog(
        title = "Record Payment",
        subtitle = "${quotation.invoiceNumber.ifBlank { quotation.quoteNumber }} · ${quotation.customerName}",
        onDismissRequest = onDismiss,
        testTagValue = "record_payment_dialog",
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = {
                    val error = FormValidators.validateNonNegativeNumber(
                        cleanAmountText,
                        "Amount received",
                        required = false,
                        example = "5000"
                    ).errorMessage
                    amountError = error
                    if (error == null) onSave(enteredAmount, dueDate)
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("record_payment_save_button")
            ) {
                Text(if (isBusy) "Saving..." else "Save Payment")
            }
        }
    ) {
        ValidationErrorBanner(errorMessage, testTagValue = "record_payment_error")
        Text(
            text = "Invoice total: ${PdfAndWhatsAppHelper.formatCurrency(quotation.grandTotal, currencySymbol)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
        Column {
            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    amountError = null
                },
                label = { Text("Total received so far") },
                isError = amountError != null,
                singleLine = true,
                keyboardOptions = doneFieldKeyboardOptions(KeyboardType.Decimal),
                keyboardActions = doneFieldKeyboardActions(focusManager),
                shape = RoundedCornerShape(12.dp),
                colors = bizQuoteOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("record_payment_amount_input")
            )
            FieldErrorText(amountError, testTagValue = "record_payment_amount_error")
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (balance < 0.0) {
                    "${PdfAndWhatsAppHelper.formatCurrency(-balance, currencySymbol)} more than the invoice total"
                } else {
                    "Balance due: ${PdfAndWhatsAppHelper.formatCurrency(balance, currencySymbol)}"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (balance < 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .testTag("record_payment_balance")
            )
            TextButton(
                onClick = {
                    amountText = PdfAndWhatsAppHelper.formatNumber(quotation.grandTotal)
                    amountError = null
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("record_payment_full_button")
            ) {
                Text("Paid in full")
            }
        }
        DueDatePickerField(dueDate = dueDate, onDueDateChange = { dueDate = it })
        Text(
            text = "Enter the total of all payments, not only the latest one. " +
                "BizQuote keeps this total only. It does not keep a payment history.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Optional due date. [dueDate] is yyyy-MM-dd or blank. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DueDatePickerField(
    dueDate: String,
    onDueDateChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showPicker by remember { mutableStateOf(false) }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = { showPicker = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("due_date_picker_button")
        ) {
            Text(
                if (dueDate.isBlank()) {
                    "Set due date (optional)"
                } else {
                    "Due date: ${FormValidators.formatDisplayDate(dueDate)}"
                }
            )
        }
        if (dueDate.isNotBlank()) {
            TextButton(
                onClick = { onDueDateChange("") },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("due_date_clear_button")
            ) {
                Text("Clear")
            }
        }
    }

    if (showPicker) {
        // The Material picker works with midnight UTC, so the local day moves to UTC and back.
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = isoDateFormat(TimeZone.getTimeZone("UTC")).parse(
                isoDateFormat(TimeZone.getDefault()).format(
                    Date(FormValidators.parseFlexibleDateMillis(dueDate) ?: System.currentTimeMillis())
                )
            )?.time
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            onDueDateChange(isoDateFormat(TimeZone.getTimeZone("UTC")).format(Date(it)))
                        }
                        showPicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private fun isoDateFormat(zone: TimeZone) =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = zone }
