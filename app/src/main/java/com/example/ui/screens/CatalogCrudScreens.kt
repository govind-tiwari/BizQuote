package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Customer
import com.example.data.Product
import com.example.data.TermCondition
import com.example.data.TermStyleHelper
import com.example.data.UiState
import com.example.ui.components.ActionableErrorCard
import com.example.ui.components.DestructiveConfirmationDialog
import com.example.ui.components.FieldErrorText
import com.example.ui.components.KeyboardSafeFormDialog
import com.example.ui.components.SkeletonCardList
import com.example.ui.components.bizQuoteOutlinedTextFieldColors
import com.example.ui.theme.ContrastUtils
import com.example.ui.theme.Ink950
import com.example.ui.theme.LocalSemanticStatusColors
import com.example.util.FormValidators
import com.example.util.PdfAndWhatsAppHelper

// ============================================================================
// CRUD CUSTOMERS DIRECTORY SCREEN
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomersCrudScreen(
    customersState: UiState<List<Customer>>,
    productsCount: Int = 0,
    isBusy: Boolean = false,
    onSwitchToProducts: (() -> Unit)? = null,
    onCreateQuoteForCustomer: ((Customer) -> Unit)? = null,
    onSaveCustomer: (Customer, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onDeleteCustomer: (String) -> Unit,
    onSeedSampleData: () -> Unit,
    onRetrySync: () -> Unit = {},
    onViewCustomerHistory: ((Customer) -> Unit)? = null,
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var customerEditorSession by remember { mutableStateOf(0) }
    var customerPendingDelete by remember { mutableStateOf<Customer?>(null) }

    val customersList = (customersState as? UiState.Success)?.data ?: emptyList()

    fun callCustomer(phone: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone.trim(), null)))
        } catch (_: ActivityNotFoundException) {
            onShowMessage("No phone app found on this device.")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "Customers",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${customersList.size} saved ${if (customersList.size == 1) "customer" else "customers"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    onClick = { customerEditorSession++; editingCustomer = Customer() },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("add_customer_fab")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "+ Add New",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        "Search name, company, phone, email, GSTIN...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = "Search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("clear_customers_search_button")
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = bizQuoteOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_customers_input")
            )

            Spacer(Modifier.height(12.dp))

            when (customersState) {
                is UiState.Loading -> {
                    SkeletonCardList(
                        count = 4,
                        testTagValue = "customers_loading_skeleton"
                    )
                }
                is UiState.Error -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ActionableErrorCard(
                            errorMessage = customersState.message,
                            onRetry = onRetrySync
                        )
                    }
                }
                is UiState.Success -> {
                    val filtered = remember(customersState.data, searchQuery) {
                        customersState.data.filter {
                            searchQuery.isBlank() ||
                                it.name.contains(searchQuery, ignoreCase = true) ||
                                it.companyName.contains(searchQuery, ignoreCase = true) ||
                                it.phone.contains(searchQuery, ignoreCase = true) ||
                                it.email.contains(searchQuery, ignoreCase = true) ||
                                it.address.contains(searchQuery, ignoreCase = true) ||
                                it.taxId.contains(searchQuery, ignoreCase = true)
                        }
                    }

                    if (filtered.isEmpty()) {
                        if (customersState.data.isNotEmpty() && searchQuery.isNotBlank()) {
                            EmptyCatalogCard(
                                title = "No Matching Customers",
                                subtitle = "No customers matched \"$searchQuery\". Try a different name, company, phone, email, address, or tax ID.",
                                actionText = "Clear Search",
                                actionTestTag = "clear_customers_empty_search_button",
                                onAction = { searchQuery = "" }
                            )
                        } else {
                            EmptyCatalogCard(
                                title = "No Customers Found",
                                subtitle = "Add your first customer to start preparing personalized quotations.",
                                actionText = "Load Sample Customers & Catalog",
                                onAction = onSeedSampleData
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { customer ->
                                Surface(
                                                onClick = { customerEditorSession++; editingCustomer = customer },
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("customer_card_${customer.id}")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Text(
                                                text = customer.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (customer.companyName.isNotBlank()) {
                                                Text(
                                                    text = customer.companyName,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        val contactSummary = listOfNotNull(
                                            customer.phone.takeIf { it.isNotBlank() },
                                            customer.email.takeIf { it.isNotBlank() },
                                            customer.address.takeIf { it.isNotBlank() }
                                        ).joinToString(" · ")

                                        Text(
                                            text = contactSummary.ifBlank { "Contact details optional" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (onCreateQuoteForCustomer != null) {
                                                Surface(
                                                    onClick = { onCreateQuoteForCustomer(customer) },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("create_quote_for_customer_${customer.id}")
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                                    ) {
                                                        Text(
                                                            text = "+ Quote",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onPrimary
                                                        )
                                                    }
                                                }
                                            }

                                            if (customer.phone.isNotBlank()) {
                                                CustomerCardAction(
                                                    text = "Call",
                                                    testTagValue = "call_customer_${customer.id}",
                                                    onClick = { callCustomer(customer.phone) }
                                                )
                                            }

                                            if (onViewCustomerHistory != null) {
                                                CustomerCardAction(
                                                    text = "History",
                                                    testTagValue = "customer_history_${customer.id}",
                                                    onClick = { onViewCustomerHistory(customer) }
                                                )
                                            }

                                            Surface(
                                    onClick = { customerEditorSession++; editingCustomer = customer },
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                                ) {
                                                    Text(
                                                        text = "Edit",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }

                                            Surface(
                                                onClick = { customerPendingDelete = customer },
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.errorContainer,
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("delete_customer_button_${customer.id}")
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                                ) {
                                                    Text(
                                                        text = "Del",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onErrorContainer
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingCustomer?.let { target ->
        val editorSession = customerEditorSession
        var saveError by remember(target) { mutableStateOf<String?>(null) }
        CustomerEditorDialog(
            initial = target,
            isSubmitting = isBusy,
            saveError = saveError,
            onDismiss = { editingCustomer = null },
            onSave = { updated ->
                saveError = null
                onSaveCustomer(
                    updated,
                    // A late result must not close an editor that was opened after this one.
                    // The session counter also covers reopening the same customer instance.
                    { if (customerEditorSession == editorSession) editingCustomer = null },
                    { message -> saveError = message }
                )
            }
        )
    }

    customerPendingDelete?.let { target ->
        DestructiveConfirmationDialog(
            title = "Confirm deletion",
            message = "Are you sure you want to delete this customer from your directory? This action cannot be undone.",
            affectedItemLabel = listOfNotNull(
                target.name,
                target.companyName.takeIf { it.isNotBlank() }
            ).joinToString(" · "),
            confirmButtonText = "Delete",
            isProcessing = isBusy,
            onConfirm = {
                onDeleteCustomer(target.id)
                customerPendingDelete = null
            },
            onDismiss = { customerPendingDelete = null }
        )
    }
}

@Composable
private fun CustomerCardAction(
    text: String,
    testTagValue: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTagValue)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun CustomerEditorDialog(
    initial: Customer,
    isSubmitting: Boolean = false,
    saveError: String? = null,
    onDismiss: () -> Unit,
    onSave: (Customer) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var companyName by remember { mutableStateOf(initial.companyName) }
    var phone by remember { mutableStateOf(initial.phone) }
    var email by remember { mutableStateOf(initial.email) }
    var address by remember { mutableStateOf(initial.address) }
    var taxId by remember { mutableStateOf(initial.taxId) }
    var fieldErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var hasAttemptedSubmit by remember { mutableStateOf(false) }

    fun revalidateIfAttempted() {
        if (hasAttemptedSubmit) {
            fieldErrors = FormValidators.validateCustomerForm(
                name = name,
                companyName = companyName,
                phone = phone,
                email = email,
                address = address,
                taxId = taxId
            )
        }
    }

    val fieldColors = bizQuoteOutlinedTextFieldColors()

    KeyboardSafeFormDialog(
        title = if (initial.id.isBlank()) "Add New Customer" else "Edit Customer",
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        testTagValue = "customer_editor_dialog",
        dismissButton = {
            // Stays enabled while saving: a save without a connection can wait forever
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    if (isSubmitting) "Close" else "Cancel",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FieldErrorText(saveError, testTagValue = "customer_save_error")
                Button(
                    onClick = {
                        if (isSubmitting) return@Button
                        hasAttemptedSubmit = true
                        val errors = FormValidators.validateCustomerForm(
                            name = name,
                            companyName = companyName,
                            phone = phone,
                            email = email,
                            address = address,
                            taxId = taxId
                        )
                        fieldErrors = errors
                        if (errors.isEmpty()) {
                            onSave(
                                initial.copy(
                                    name = name.trim(),
                                    companyName = companyName.trim(),
                                    phone = phone.trim(),
                                    email = email.trim(),
                                    address = address.trim(),
                                    taxId = taxId.trim()
                                )
                            )
                        }
                    },
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("save_customer_button")
                ) {
                    Text(if (isSubmitting) "Saving..." else "Save Customer")
                }
            }
        }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it; revalidateIfAttempted() },
            label = { Text("Customer Name *") },
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
            isError = fieldErrors.containsKey("name"),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("customer_name_input")
        )
        FieldErrorText(fieldErrors["name"], testTagValue = "customer_name_error")

        OutlinedTextField(
            value = companyName,
            onValueChange = { companyName = it; revalidateIfAttempted() },
            label = { Text("Company / Business Name (Optional)") },
            leadingIcon = { Icon(Icons.Default.Business, contentDescription = null) },
            isError = fieldErrors.containsKey("companyName"),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        FieldErrorText(fieldErrors["companyName"])

        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it; revalidateIfAttempted() },
            label = { Text("WhatsApp / Phone Number (Optional)") },
            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
            isError = fieldErrors.containsKey("phone"),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("customer_phone_input")
        )
        FieldErrorText(fieldErrors["phone"], testTagValue = "customer_phone_error")

        OutlinedTextField(
            value = email,
            onValueChange = { email = it; revalidateIfAttempted() },
            label = { Text("Email Address (Optional)") },
            isError = fieldErrors.containsKey("email"),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("customer_email_input")
        )
        FieldErrorText(fieldErrors["email"], testTagValue = "customer_email_error")

        OutlinedTextField(
            value = address,
            onValueChange = { address = it; revalidateIfAttempted() },
            label = { Text("Billing Address (Optional)") },
            isError = fieldErrors.containsKey("address"),
            maxLines = 3,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        FieldErrorText(fieldErrors["address"])

        OutlinedTextField(
            value = taxId,
            onValueChange = { taxId = it; revalidateIfAttempted() },
            label = { Text("Customer GST / Tax ID (Optional)") },
            isError = fieldErrors.containsKey("taxId"),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("customer_tax_id_input")
        )
        FieldErrorText(fieldErrors["taxId"])
        if (!fieldErrors.containsKey("taxId")) {
            FormValidators.gstinWarning(taxId)?.let { warning ->
                Text(
                    text = warning,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("customer_gstin_warning")
                )
            }
        }
    }
}

// ============================================================================
// CRUD PRODUCTS & SERVICES DIRECTORY SCREEN
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductsCrudScreen(
    productsState: UiState<List<Product>>,
    customersCount: Int = 0,
    isBusy: Boolean = false,
    onSwitchToCustomers: (() -> Unit)? = null,
    currencySymbol: String = "₹",
    onSaveProduct: (Product, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onSeedSampleData: () -> Unit,
    onRetrySync: () -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var productEditorSession by remember { mutableStateOf(0) }
    var productPendingDelete by remember { mutableStateOf<Product?>(null) }

    val productsList = (productsState as? UiState.Success)?.data ?: emptyList()
    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("products_screen_root")
    ) {
        val isUltraNarrow = maxWidth < 340.dp || fontScale >= 1.25f
        val isWideLayout = maxWidth >= 600.dp
        val horizontalPad = when {
            maxWidth < 360.dp -> 12.dp
            isWideLayout -> 24.dp
            else -> 16.dp
        }
        val headerPad = when {
            maxWidth < 360.dp -> 14.dp
            isWideLayout -> 24.dp
            else -> 20.dp
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Responsive Header Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val headerModifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 1040.dp)
                        .padding(horizontal = headerPad, vertical = 14.dp)

                    if (isUltraNarrow) {
                        Column(
                            modifier = headerModifier,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Products & Services",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${productsList.size} catalog ${if (productsList.size == 1) "item" else "items"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                onClick = { productEditorSession++; editingProduct = Product(unit = "sq/ft") },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("add_product_fab")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "+ Add New",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = headerModifier,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Products & Services",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${productsList.size} catalog ${if (productsList.size == 1) "item" else "items"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                onClick = { productEditorSession++; editingProduct = Product(unit = "sq/ft") },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("add_product_fab")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "+ Add New",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 1040.dp)
                        .padding(horizontal = horizontalPad)
                ) {
                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = "Search products, unit (sq/ft, kg, hrs), or SKU...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = "Search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("clear_products_search_button")
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Clear search",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = bizQuoteOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_products_input")
                    )

                    Spacer(Modifier.height(12.dp))

                    when (productsState) {
                        is UiState.Loading -> {
                            SkeletonCardList(
                                count = 4,
                                testTagValue = "products_loading_skeleton"
                            )
                        }
                        is UiState.Error -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                ActionableErrorCard(
                                    errorMessage = productsState.message,
                                    onRetry = onRetrySync
                                )
                            }
                        }
                        is UiState.Success -> {
                            val filtered = remember(productsState.data, searchQuery) {
                                productsState.data.filter {
                                    searchQuery.isBlank() ||
                                        it.name.contains(searchQuery, ignoreCase = true) ||
                                        it.description.contains(searchQuery, ignoreCase = true) ||
                                        it.unit.contains(searchQuery, ignoreCase = true) ||
                                        it.sku.contains(searchQuery, ignoreCase = true)
                                }
                            }

                            if (filtered.isEmpty()) {
                                if (productsState.data.isNotEmpty() && searchQuery.isNotBlank()) {
                                    EmptyCatalogCard(
                                        title = "No Matching Products",
                                        subtitle = "No products or services matched \"$searchQuery\".",
                                        actionText = "Clear Search",
                                        actionTestTag = "clear_products_empty_search_button",
                                        onAction = { searchQuery = "" }
                                    )
                                } else {
                                    EmptyCatalogCard(
                                        title = "No Products in Catalog",
                                        subtitle = "Add your products or services (sq/ft, kg, hrs, pcs) with default rates to select them when building quotations.",
                                        actionText = "Load Sample Products",
                                        onAction = onSeedSampleData
                                    )
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(bottom = 96.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("products_catalog_list")
                                ) {
                                    if (isWideLayout) {
                                        val rows = filtered.chunked(2)
                                        items(
                                            items = rows,
                                            key = { pair -> pair.joinToString("_") { it.id } }
                                        ) { rowProducts ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                rowProducts.forEach { product ->
                                                    ProductCatalogCard(
                                                        product = product,
                                                        currencySymbol = currencySymbol,
                                                        compactPriceStack = fontScale >= 1.3f,
                                                        onEdit = { productEditorSession++; editingProduct = product },
                                                        onDelete = { productPendingDelete = product },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                                if (rowProducts.size == 1) {
                                                    Spacer(modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    } else {
                                        items(filtered, key = { it.id }) { product ->
                                            ProductCatalogCard(
                                                product = product,
                                                currencySymbol = currencySymbol,
                                                compactPriceStack = isUltraNarrow,
                                                onEdit = { productEditorSession++; editingProduct = product },
                                                onDelete = { productPendingDelete = product },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingProduct?.let { target ->
        val editorSession = productEditorSession
        var saveError by remember(target) { mutableStateOf<String?>(null) }
        ProductEditorDialog(
            initial = target,
            currencySymbol = currencySymbol,
            isSubmitting = isBusy,
            saveError = saveError,
            onDismiss = { editingProduct = null },
            onSave = { updated ->
                saveError = null
                onSaveProduct(
                    updated,
                    // A late result must not close an editor that was opened after this one.
                    // The session counter also covers reopening the same product instance.
                    { if (productEditorSession == editorSession) editingProduct = null },
                    { message -> saveError = message }
                )
            }
        )
    }

    productPendingDelete?.let { target ->
        DestructiveConfirmationDialog(
            title = "Confirm deletion",
            message = "Are you sure you want to remove this product from your catalog? This action cannot be undone.",
            affectedItemLabel = "${target.name} (${PdfAndWhatsAppHelper.formatCurrency(target.rate, currencySymbol)} / ${target.unit})",
            confirmButtonText = "Delete",
            isProcessing = isBusy,
            onConfirm = {
                onDeleteProduct(target.id)
                productPendingDelete = null
            },
            onDismiss = { productPendingDelete = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductCatalogCard(
    product: Product,
    currencySymbol: String,
    compactPriceStack: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val formattedPrice = PdfAndWhatsAppHelper.formatCurrency(product.rate, currencySymbol)
    val unitLabel = product.unit.ifBlank { "pcs" }
    val gstLabel = "GST ${PdfAndWhatsAppHelper.formatNumber(product.taxPercent)}%"

    Surface(
        onClick = onEdit,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.testTag("product_card_${product.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Block: Title + Price (stacks cleanly on ultra-narrow viewports or large font scales)
            if (compactPriceStack) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("product_title_${product.id}")
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = formattedPrice,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("product_price_${product.id}")
                        )
                        Text(
                            text = "/ $unitLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_title_${product.id}")
                    )
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = formattedPrice,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("product_price_${product.id}")
                        )
                        Text(
                            text = "per $unitLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Metadata Badges (always shows GST + optional SKU, wraps gracefully without clipping)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = gstLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (product.sku.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "SKU: ${product.sku}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Optional Description
            if (product.description.isNotBlank()) {
                Text(
                    text = product.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Action Row: Consistently aligned >= 48dp buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onEdit,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("edit_product_button_${product.id}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Surface(
                    onClick = onDelete,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("delete_product_button_${product.id}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Del",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductEditorDialog(
    initial: Product,
    currencySymbol: String = "₹",
    isSubmitting: Boolean = false,
    saveError: String? = null,
    title: String = if (initial.id.isBlank()) "Add Product / Service" else "Edit Product",
    confirmText: String = "Save Product",
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var description by remember { mutableStateOf(initial.description) }
    var unit by remember { mutableStateOf(initial.unit.ifBlank { "sq/ft" }) }
    var rateText by remember { mutableStateOf(if (initial.rate > 0.0) PdfAndWhatsAppHelper.formatNumber(initial.rate) else "") }
    var taxText by remember { mutableStateOf(PdfAndWhatsAppHelper.formatNumber(initial.taxPercent)) }
    var sku by remember { mutableStateOf(initial.sku) }
    var fieldErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var hasAttemptedSubmit by remember { mutableStateOf(false) }

    val commonUnits = listOf("sq/ft", "kg", "hrs", "pcs", "sq.m", "rft", "mtr", "ltr", "box", "service", "project")

    fun revalidateIfAttempted() {
        if (hasAttemptedSubmit) {
            fieldErrors = FormValidators.validateProductForm(
                name = name,
                unit = unit,
                rateText = rateText,
                taxText = taxText,
                sku = sku,
                description = description
            )
        }
    }

    val fieldColors = bizQuoteOutlinedTextFieldColors()

    KeyboardSafeFormDialog(
        title = title,
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        testTagValue = "product_editor_dialog",
        dismissButton = {
            // Stays enabled while saving: a save without a connection can wait forever
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    if (isSubmitting) "Close" else "Cancel",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FieldErrorText(saveError, testTagValue = "product_save_error")
                Button(
                    onClick = {
                        if (isSubmitting) return@Button
                        hasAttemptedSubmit = true
                        val errors = FormValidators.validateProductForm(
                            name = name,
                            unit = unit,
                            rateText = rateText,
                            taxText = taxText,
                            sku = sku,
                            description = description
                        )
                        fieldErrors = errors
                        if (errors.isEmpty()) {
                            onSave(
                                initial.copy(
                                    name = name.trim(),
                                    description = description.trim(),
                                    unit = unit.trim().ifBlank { "sq/ft" },
                                    rate = rateText.trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                                    taxPercent = (taxText.trim().toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0),
                                    sku = sku.trim()
                                )
                            )
                        }
                    },
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("save_product_button")
                ) {
                    Text(if (isSubmitting) "Saving..." else confirmText)
                }
            }
        }
    ) {
        val dialogFontScale = LocalDensity.current.fontScale

        OutlinedTextField(
            value = name,
            onValueChange = { name = it; revalidateIfAttempted() },
            label = { Text("Product / Service Name *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            isError = fieldErrors.containsKey("name"),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("product_name_input")
        )
        FieldErrorText(fieldErrors["name"], testTagValue = "product_name_error")

        OutlinedTextField(
            value = description,
            onValueChange = { description = it; revalidateIfAttempted() },
            label = { Text("Description / Specifications", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            isError = fieldErrors.containsKey("description"),
            maxLines = 3,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        FieldErrorText(fieldErrors["description"])

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val stackRateTax = maxWidth < 320.dp || dialogFontScale >= 1.2f
            if (stackRateTax) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it; revalidateIfAttempted() },
                        label = { Text("Default Rate ($currencySymbol) *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        isError = fieldErrors.containsKey("rate"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("product_rate_input")
                    )
                    OutlinedTextField(
                        value = taxText,
                        onValueChange = { taxText = it; revalidateIfAttempted() },
                        label = { Text("GST / Tax %", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        isError = fieldErrors.containsKey("taxPercent"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("product_tax_input")
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it; revalidateIfAttempted() },
                        label = { Text("Default Rate ($currencySymbol) *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        isError = fieldErrors.containsKey("rate"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f).testTag("product_rate_input")
                    )
                    OutlinedTextField(
                        value = taxText,
                        onValueChange = { taxText = it; revalidateIfAttempted() },
                        label = { Text("GST / Tax %", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        isError = fieldErrors.containsKey("taxPercent"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier.weight(0.85f).testTag("product_tax_input")
                    )
                }
            }
        }
        FieldErrorText(fieldErrors["rate"], testTagValue = "product_rate_error")
        FieldErrorText(fieldErrors["taxPercent"], testTagValue = "product_tax_error")

        Text(
            text = "Product Type / Unit of Measure (Tap or type custom)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            commonUnits.forEach { presetUnit ->
                FilterChip(
                    selected = unit.equals(presetUnit, ignoreCase = true),
                    onClick = { unit = presetUnit; revalidateIfAttempted() },
                    label = { Text(presetUnit, maxLines = 1, softWrap = false) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        OutlinedTextField(
            value = unit,
            onValueChange = { unit = it; revalidateIfAttempted() },
            label = { Text("Selected / Custom Unit *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            placeholder = { Text("e.g. sq/ft, kg, hrs, pcs", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            isError = fieldErrors.containsKey("unit"),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("product_unit_input")
        )
        FieldErrorText(fieldErrors["unit"], testTagValue = "product_unit_error")

        OutlinedTextField(
            value = sku,
            onValueChange = { sku = it; revalidateIfAttempted() },
            label = { Text("SKU / Item Code (Optional)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            isError = fieldErrors.containsKey("sku"),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        FieldErrorText(fieldErrors["sku"])
    }
}

// ============================================================================
// CRUD TERMS & CONDITIONS SCREEN
// ============================================================================
@Composable
fun TermsCrudScreen(
    termsState: UiState<List<TermCondition>>,
    isBusy: Boolean = false,
    onSaveTerm: (TermCondition) -> Unit,
    onDeleteTerm: (String) -> Unit,
    onSeedSampleData: () -> Unit,
    onRetrySync: () -> Unit = {}
) {
    val semanticColors = LocalSemanticStatusColors.current
    var activeSectionTab by remember { mutableStateOf("QUOTATION") }
    var searchQuery by remember { mutableStateOf("") }
    var studioTerm by remember { mutableStateOf<TermCondition?>(null) }
    var termPendingDelete by remember { mutableStateOf<TermCondition?>(null) }

    val allTerms = (termsState as? UiState.Success)?.data ?: emptyList()
    val filteredTerms = remember(allTerms, searchQuery) {
        allTerms.filter {
            searchQuery.isBlank() ||
                it.title.contains(searchQuery, ignoreCase = true) ||
                it.content.contains(searchQuery, ignoreCase = true)
        }
    }
    val quotationCount = allTerms.count { !it.isInvoiceTerm() }
    val invoiceCount = allTerms.count { it.isInvoiceTerm() }
    val dashedBorderColor = MaterialTheme.colorScheme.outline

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Terms & Conditions",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Reusable clauses for quotations & invoices",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.width(8.dp))

                Surface(
                    onClick = {
                        val defaultType = if (activeSectionTab == "INVOICE") "INVOICE" else "QUOTATION"
                        studioTerm = TermCondition(termType = defaultType)
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("open_inline_term_studio_button")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "+ Add",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            TermsSectionSegmentedBar(
                activeTab = activeSectionTab,
                quotationCount = quotationCount,
                invoiceCount = invoiceCount,
                onSelectTab = { selectedTab -> activeSectionTab = selectedTab }
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "inline_term_studio_panel") {
                AnimatedVisibility(
                    visible = studioTerm != null,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    studioTerm?.let { currentDraft ->
                        InlineTermStudioCard(
                            initial = currentDraft,
                            onCancel = { studioTerm = null },
                            onSave = { updated ->
                                onSaveTerm(updated)
                                activeSectionTab = if (updated.isInvoiceTerm()) "INVOICE" else "QUOTATION"
                                studioTerm = null
                            }
                        )
                    }
                }
            }

            item(key = "terms_search_bar") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = when (activeSectionTab) {
                                "QUOTATION" -> "Search Quotation terms by heading or clause..."
                                "INVOICE" -> "Search Invoice terms by heading or clause..."
                                else -> "Search all Quotation & Invoice terms..."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = "Search Terms",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("clear_terms_search_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = bizQuoteOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_terms_input")
                )
            }

            when (termsState) {
                is UiState.Loading -> {
                    item(key = "terms_loading_skeleton") {
                        SkeletonCardList(
                            count = 4,
                            testTagValue = "terms_loading_skeleton"
                        )
                    }
                }
                is UiState.Error -> {
                    item {
                        ActionableErrorCard(
                            errorMessage = termsState.message,
                            onRetry = onRetrySync
                        )
                    }
                }
                is UiState.Success -> {
                    val terms = filteredTerms
                    val quotationTerms = terms.filter { !it.isInvoiceTerm() }
                    val invoiceTerms = terms.filter { it.isInvoiceTerm() }

                    val visibleCount = when (activeSectionTab) {
                        "QUOTATION" -> quotationTerms.size
                        "INVOICE" -> invoiceTerms.size
                        else -> quotationTerms.size + invoiceTerms.size
                    }

                    if (termsState.data.isEmpty()) {
                        item {
                            EmptyCatalogCard(
                                title = "No Terms & Conditions Saved",
                                subtitle = "Load sample terms or tap '+ Add' to create reusable clauses for Quotations and Invoices.",
                                actionText = "Load Sample Quotation & Invoice Terms",
                                onAction = onSeedSampleData
                            )
                        }
                    } else if (visibleCount == 0 && searchQuery.isNotBlank()) {
                        item {
                            EmptyCatalogCard(
                                title = "No Matching Terms",
                                subtitle = "No clauses matched \"$searchQuery\" in this tab.",
                                actionText = "Clear Search",
                                actionTestTag = "clear_terms_empty_search_button",
                                onAction = { searchQuery = "" }
                            )
                        }
                    } else {
                        if (activeSectionTab == "QUOTATION" || activeSectionTab == "ALL") {
                            if (activeSectionTab == "ALL") {
                                item(key = "header_quotation_terms") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "QUOTATION CLAUSES (${quotationTerms.size})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        TextButton(
                                            onClick = { studioTerm = TermCondition(termType = "QUOTATION") },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("add_quotation_term_button")
                                        ) {
                                            Text(
                                                text = "+ Add Quote Term",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }

                            items(quotationTerms, key = { "quote_term_${it.id}" }) { term ->
                                TermConditionItemCard(
                                    term = term,
                                    isCurrentlyEditing = studioTerm?.id == term.id && term.id.isNotBlank(),
                                    onToggleDefault = {
                                        onSaveTerm(term.copy(defaultSelected = !term.defaultSelected))
                                    },
                                    onEdit = { studioTerm = term },
                                    onDelete = { termPendingDelete = term }
                                )
                            }
                        }

                        if (activeSectionTab == "INVOICE" || activeSectionTab == "ALL") {
                            if (activeSectionTab == "ALL") {
                                item(key = "header_invoice_terms") {
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "INVOICE CLAUSES (${invoiceTerms.size})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = semanticColors.onSuccessContainer
                                        )
                                        TextButton(
                                            onClick = { studioTerm = TermCondition(termType = "INVOICE") },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("add_invoice_term_button")
                                        ) {
                                            Text(
                                                text = "+ Add Invoice Term",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = semanticColors.onSuccessContainer
                                            )
                                        }
                                    }
                                }
                            }

                            items(invoiceTerms, key = { "inv_term_${it.id}" }) { term ->
                                TermConditionItemCard(
                                    term = term,
                                    isCurrentlyEditing = studioTerm?.id == term.id && term.id.isNotBlank(),
                                    onToggleDefault = {
                                        onSaveTerm(term.copy(defaultSelected = !term.defaultSelected))
                                    },
                                    onEdit = { studioTerm = term },
                                    onDelete = { termPendingDelete = term }
                                )
                            }
                        }
                    }

                    // Dashed Inline Quick-Add Card
                    item(key = "artboard_07_dashed_quick_add") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                                .drawBehind {
                                    drawRoundRect(
                                        color = dashedBorderColor,
                                        style = Stroke(
                                            width = 1.2.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                                        ),
                                        cornerRadius = CornerRadius(16.dp.toPx())
                                    )
                                }
                                .clickable {
                                    val defaultType = if (activeSectionTab == "INVOICE") "INVOICE" else "QUOTATION"
                                    studioTerm = TermCondition(termType = defaultType)
                                }
                                .padding(16.dp)
                                .testTag("add_term_fab"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "+ Add Custom Term Clause",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Select multiple clauses while making a quote or invoice",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    termPendingDelete?.let { target ->
        DestructiveConfirmationDialog(
            title = "Confirm deletion",
            message = "Are you sure you want to delete this Terms & Conditions clause? This action cannot be undone.",
            affectedItemLabel = target.title,
            confirmButtonText = "Delete",
            isProcessing = isBusy,
            onConfirm = {
                if (studioTerm?.id == target.id) studioTerm = null
                onDeleteTerm(target.id)
                termPendingDelete = null
            },
            onDismiss = { termPendingDelete = null }
        )
    }
}

@Composable
fun TermsSectionSegmentedBar(
    activeTab: String,
    quotationCount: Int,
    invoiceCount: Int,
    onSelectTab: (String) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val tabs = listOf(
                Triple("QUOTATION", "Quote ($quotationCount)", "filter_terms_quotation"),
                Triple("INVOICE", "Invoice ($invoiceCount)", "filter_terms_invoice"),
                Triple("ALL", "All (${quotationCount + invoiceCount})", "filter_terms_all")
            )
            tabs.forEach { (tabKey, label, testTagName) ->
                val isSelected = activeTab == tabKey
                Surface(
                    onClick = { onSelectTab(tabKey) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shadowElevation = if (isSelected) 1.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                        }
                        .testTag(testTagName)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TermConditionItemCard(
    term: TermCondition,
    isCurrentlyEditing: Boolean,
    onToggleDefault: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semanticColors = LocalSemanticStatusColors.current
    val termColor = resolveTermComposeColor(term.fontColor)
    val isInvoice = term.isInvoiceTerm()
    val hasCustomColor = term.fontColor.isNotBlank() &&
        !term.fontColor.equals("#0F172A", ignoreCase = true) &&
        !term.fontColor.equals("#09090B", ignoreCase = true)

    Surface(
        onClick = onEdit,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isCurrentlyEditing) 1.5.dp else 1.dp,
            color = if (isCurrentlyEditing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("term_card_${term.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = term.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = onToggleDefault,
                            shape = RoundedCornerShape(50),
                            color = if (term.defaultSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics {
                                    role = Role.Switch
                                    selected = term.defaultSelected
                                }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = if (term.defaultSelected) "Default" else "Optional",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = if (term.defaultSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (isInvoice) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = semanticColors.successContainer,
                                border = BorderStroke(1.dp, semanticColors.successBorder)
                            ) {
                                Text(
                                    text = "Invoice",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = semanticColors.onSuccessContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        if (!term.fontStyle.equals("NORMAL", ignoreCase = true) || hasCustomColor) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(termColor)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = TermStyleHelper.styleLabel(term.fontStyle),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onEdit,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Edit",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Surface(
                        onClick = onDelete,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Del",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            // Ensure clause body text always meets contrast on current surface
            val bodyTextColor = if (hasCustomColor && ContrastUtils.calculateContrastRatio(termColor, MaterialTheme.colorScheme.surface) >= 4.5) {
                termColor
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }

            var hasVisualOverflow by remember(term.content) { mutableStateOf(false) }
            var showFullDetailsDialog by remember { mutableStateOf(false) }
            val showViewMore = isTermContentLengthy(term.content, hasVisualOverflow)

            Text(
                text = term.content,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = bodyTextColor,
                fontWeight = resolveTermFontWeight(term.fontStyle),
                fontStyle = resolveTermFontStyle(term.fontStyle),
                fontFamily = resolveTermFontFamily(term.fontStyle),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { result ->
                    if (result.hasVisualOverflow != hasVisualOverflow) {
                        hasVisualOverflow = result.hasVisualOverflow
                    }
                }
            )

            if (showViewMore) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { showFullDetailsDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .testTag("term_view_more_${term.id}")
                    ) {
                        Text(
                            text = "View More",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (showFullDetailsDialog) {
                TermConditionDetailDialog(
                    title = term.title.ifBlank { "Term & Condition Details" },
                    content = term.content,
                    badgeLabel = if (isInvoice) "Invoice Term" else "Quotation Term",
                    isDefault = term.defaultSelected,
                    onDismiss = { showFullDetailsDialog = false }
                )
            }
        }
    }
}

fun resolveTermComposeColor(hexCode: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hexCode.ifBlank { "#09090B" }))
    } catch (_: Exception) {
        Ink950
    }
}

fun resolveTermFontWeight(styleCode: String): FontWeight {
    return when (styleCode.uppercase()) {
        "BOLD", "BOLD_ITALIC" -> FontWeight.Bold
        else -> FontWeight.Normal
    }
}

fun resolveTermFontStyle(styleCode: String): FontStyle {
    return when (styleCode.uppercase()) {
        "ITALIC", "BOLD_ITALIC" -> FontStyle.Italic
        else -> FontStyle.Normal
    }
}

fun resolveTermFontFamily(styleCode: String): FontFamily {
    return when (styleCode.uppercase()) {
        "SERIF" -> FontFamily.Serif
        "MONOSPACE" -> FontFamily.Monospace
        else -> FontFamily.Default
    }
}

/**
 * Reusable Inline T&C Composer & Typography Studio Card.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InlineTermStudioCard(
    initial: TermCondition,
    lockTermType: String? = null,
    onCancel: () -> Unit,
    onSave: (TermCondition) -> Unit
) {
    var title by remember(initial.id, initial.title) { mutableStateOf(initial.title) }
    var content by remember(initial.id, initial.content) { mutableStateOf(initial.content) }
    var defaultSelected by remember(initial.id, initial.defaultSelected) { mutableStateOf(initial.defaultSelected) }
    var termType by remember(initial.id, initial.termType, lockTermType) {
        mutableStateOf(lockTermType ?: if (initial.isInvoiceTerm()) "INVOICE" else "QUOTATION")
    }
    var fontStyle by remember(initial.id, initial.fontStyle) {
        mutableStateOf(initial.fontStyle.ifBlank { "NORMAL" })
    }
    var fontColor by remember(initial.id, initial.fontColor) {
        mutableStateOf(initial.fontColor.ifBlank { "#0F172A" })
    }
    var fieldErrors by remember(initial.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var hasAttemptedSubmit by remember(initial.id) { mutableStateOf(false) }

    val isInvoice = termType == "INVOICE"
    val accentColor = if (isInvoice) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
    val onAccentColor = if (isInvoice) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimary

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, accentColor),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inline_term_studio_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (initial.id.isBlank()) Icons.Default.Add else Icons.Default.Edit,
                            contentDescription = null,
                            tint = onAccentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (initial.id.isBlank()) {
                                "New ${if (isInvoice) "Invoice" else "Quotation"} Clause"
                            } else {
                                "Edit ${if (isInvoice) "Invoice" else "Quotation"} Clause"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Customize wording, font style & PDF colour inline",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Close Composer",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (lockTermType == null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val types = listOf(
                            "QUOTATION" to "Quotation Term",
                            "INVOICE" to "Invoice Term"
                        )
                        types.forEach { (typeKey, label) ->
                            val selected = termType == typeKey
                            Surface(
                                onClick = { termType = typeKey },
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shadowElevation = if (selected) 1.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag(
                                        if (typeKey == "QUOTATION") "term_type_quotation_chip"
                                        else "term_type_invoice_chip"
                                    )
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (hasAttemptedSubmit) fieldErrors = FormValidators.validateTermForm(it, content)
                },
                label = {
                    Text(
                        if (isInvoice) "Invoice Clause Title * (e.g. Payment Due)"
                        else "Quotation Clause Title * (e.g. Payment Schedule)"
                    )
                },
                isError = fieldErrors.containsKey("title"),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("term_title_input")
            )
            FieldErrorText(fieldErrors["title"], testTagValue = "term_title_error")

            OutlinedTextField(
                value = content,
                onValueChange = {
                    content = it
                    if (hasAttemptedSubmit) fieldErrors = FormValidators.validateTermForm(title, it)
                },
                label = { Text("Clause Wording *") },
                placeholder = {
                    Text(
                        if (isInvoice) "e.g. 100% payment due within 7 days of invoice generation."
                        else "e.g. 50% advance payment is required to initiate the project."
                    )
                },
                isError = fieldErrors.containsKey("content"),
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("term_content_input")
            )
            FieldErrorText(fieldErrors["content"], testTagValue = "term_content_error")

            // Typography & PDF Font Colour Bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Font Style",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TermStyleHelper.fontStyles.forEach { (styleCode, label) ->
                            val isSelected = fontStyle.equals(styleCode, ignoreCase = true)
                            FilterChip(
                                selected = isSelected,
                                onClick = { fontStyle = styleCode },
                                label = {
                                    Text(
                                        text = label,
                                        fontWeight = resolveTermFontWeight(styleCode),
                                        fontStyle = resolveTermFontStyle(styleCode),
                                        fontFamily = resolveTermFontFamily(styleCode)
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("term_font_style_${styleCode.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PDF Ink Colour",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = TermStyleHelper.colorLabel(fontColor),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TermStyleHelper.fontColors.forEach { (hexCode, colorName) ->
                            val chipColor = resolveTermComposeColor(hexCode)
                            val isSelected = fontColor.equals(hexCode, ignoreCase = true)
                            Surface(
                                onClick = { fontColor = hexCode },
                                shape = RoundedCornerShape(50),
                                color = if (isSelected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.background,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("term_font_color_${colorName.lowercase().replace(" ", "_")}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(chipColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                tint = ContrastUtils.bestForegroundFor(chipColor),
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = colorName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Mark as Default Clause",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isInvoice) "Auto-selected when converting to invoice"
                        else "Auto-selected when creating a new quotation",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = defaultSelected,
                    onCheckedChange = { defaultSelected = it }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurface)
                }
                Button(
                    onClick = {
                        hasAttemptedSubmit = true
                        val errors = FormValidators.validateTermForm(title, content)
                        fieldErrors = errors
                        if (errors.isEmpty()) {
                            onSave(
                                initial.copy(
                                    title = title.trim(),
                                    content = content.trim(),
                                    defaultSelected = defaultSelected,
                                    termType = termType,
                                    fontStyle = fontStyle.trim().ifBlank { "NORMAL" },
                                    fontColor = fontColor.trim().ifBlank { "#0F172A" }
                                )
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = onAccentColor
                    ),
                    modifier = Modifier
                        .weight(1.35f)
                        .heightIn(min = 48.dp)
                        .testTag("save_term_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isInvoice) "Save Invoice Term" else "Save Quote Term")
                }
            }
        }
    }
}

@Composable
fun EmptyCatalogCard(
    title: String,
    subtitle: String,
    actionText: String,
    actionTestTag: String? = null,
    onAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .then(if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier)
            ) {
                Text(actionText)
            }
        }
    }
}

/**
 * Selectable Term Clause Card used inside Quotation Builder and Convert-to-Invoice Workspace.
 */
@Composable
fun SelectableTermClauseCard(
    term: TermCondition,
    isChecked: Boolean,
    isEditingInline: Boolean = false,
    onToggleChecked: (Boolean) -> Unit,
    onEditInline: () -> Unit
) {
    val semanticColors = LocalSemanticStatusColors.current
    val termColor = resolveTermComposeColor(term.fontColor)
    val isCustomColored = term.fontColor.isNotBlank() &&
        !term.fontColor.equals("#0F172A", ignoreCase = true) &&
        !term.fontColor.equals("#09090B", ignoreCase = true)

    val cardContainerColor = when {
        isEditingInline -> semanticColors.successContainer
        isChecked -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.surface
    }

    val textColor = if (isCustomColored && ContrastUtils.calculateContrastRatio(termColor, cardContainerColor) >= 4.5) {
        termColor
    } else if (isEditingInline) {
        semanticColors.onSuccessContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = { onToggleChecked(!isChecked) },
        shape = RoundedCornerShape(12.dp),
        color = cardContainerColor,
        border = BorderStroke(
            width = if (isChecked || isEditingInline) 1.5.dp else 1.dp,
            color = when {
                isEditingInline -> semanticColors.successBorder
                isChecked -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outline
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                    .border(
                        width = 1.5.dp,
                        color = if (isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(5.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isChecked) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                val combinedText = if (term.title.isNotBlank()) "${term.title}: ${term.content}" else term.content
                var hasVisualOverflow by remember(combinedText) { mutableStateOf(false) }
                var showFullDetailsDialog by remember { mutableStateOf(false) }
                val showViewMore = isTermContentLengthy(combinedText, hasVisualOverflow)

                Text(
                    text = combinedText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (term.fontStyle.equals("NORMAL", ignoreCase = true)) {
                            FontWeight.Medium
                        } else {
                            resolveTermFontWeight(term.fontStyle)
                        }
                    ),
                    color = textColor,
                    fontStyle = resolveTermFontStyle(term.fontStyle),
                    fontFamily = resolveTermFontFamily(term.fontStyle),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { result ->
                        if (result.hasVisualOverflow != hasVisualOverflow) {
                            hasVisualOverflow = result.hasVisualOverflow
                        }
                    }
                )

                if (showViewMore) {
                    Text(
                        text = "View More",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showFullDetailsDialog = true }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("selectable_term_view_more_${term.id}")
                    )
                }

                if (showFullDetailsDialog) {
                    TermConditionDetailDialog(
                        title = term.title.ifBlank { "Term & Condition Details" },
                        content = term.content,
                        badgeLabel = if (term.isInvoiceTerm()) "Invoice Term" else "Quotation Term",
                        isDefault = term.defaultSelected,
                        onDismiss = { showFullDetailsDialog = false }
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Surface(
                onClick = onEditInline,
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Edit",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

fun isTermContentLengthy(content: String, hasVisualOverflow: Boolean = false): Boolean {
    val trimmed = content.trim()
    return hasVisualOverflow || trimmed.length > 80 || trimmed.contains('\n')
}

@Composable
fun TermConditionDetailDialog(
    title: String,
    content: String,
    badgeLabel: String? = null,
    isDefault: Boolean? = null,
    onDismiss: () -> Unit
) {
    val semanticColors = LocalSemanticStatusColors.current
    KeyboardSafeFormDialog(
        title = title.ifBlank { "Term & Condition Details" },
        onDismissRequest = onDismiss,
        testTagValue = "term_detail_popup_dialog",
        dismissButton = {},
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("term_detail_popup_close")
            ) {
                Text("Close", fontWeight = FontWeight.SemiBold)
            }
        }
    ) {
        if (!badgeLabel.isNullOrBlank() || isDefault != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!badgeLabel.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = semanticColors.infoContainer,
                        border = BorderStroke(1.dp, semanticColors.infoBorder)
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = semanticColors.onInfoContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                if (isDefault == true) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = semanticColors.successContainer,
                        border = BorderStroke(1.dp, semanticColors.successBorder)
                    ) {
                        Text(
                            text = "Default Selected",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = semanticColors.onSuccessContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = content,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .testTag("term_detail_popup_content")
            )
        }
    }
}

/**
 * Product-picker-style Popup Dialog for selecting Terms & Conditions with checkboxes,
 * search filtering, and "View More" full details popup for lengthy clauses.
 */
@Composable
fun TermsAndConditionsPickerDialog(
    title: String,
    dialogTestTag: String,
    terms: List<TermCondition>,
    selectedCount: Int,
    isTermChecked: (TermCondition) -> Boolean,
    onToggleTerm: (TermCondition, Boolean) -> Unit,
    onEditTermInline: ((TermCondition) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val matchingTerms = remember(terms, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) terms
        else terms.filter {
            it.title.lowercase().contains(q) || it.content.lowercase().contains(q)
        }
    }

    KeyboardSafeFormDialog(
        title = title,
        onDismissRequest = onDismiss,
        testTagValue = dialogTestTag,
        dismissButton = {},
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${dialogTestTag}_done_button")
            ) {
                Text(
                    text = if (selectedCount > 0) "Done ($selectedCount Selected)" else "Done",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search terms & conditions...") },
            singleLine = true,
            colors = bizQuoteOutlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${dialogTestTag}_search_input")
        )

        if (matchingTerms.isEmpty()) {
            Text(
                text = "No matching terms & conditions found.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            matchingTerms.forEach { term ->
                val checked = isTermChecked(term)
                var hasVisualOverflow by remember(term.content) { mutableStateOf(false) }
                var showDetailDialog by remember { mutableStateOf(false) }
                val combinedText = if (term.title.isNotBlank()) "${term.title}: ${term.content}" else term.content
                val showViewMore = isTermContentLengthy(combinedText, hasVisualOverflow)

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (checked) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        width = if (checked) 1.5.dp else 1.dp,
                        color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onToggleTerm(term, !checked) }
                        .testTag("picker_select_term_${term.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isNowChecked ->
                                onToggleTerm(term, isNowChecked)
                            },
                            modifier = Modifier.testTag("picker_checkbox_term_${term.id}")
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(top = 6.dp)
                        ) {
                            if (term.title.isNotBlank()) {
                                Text(
                                    text = term.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(2.dp))
                            }
                            Text(
                                text = term.content,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                onTextLayout = { result ->
                                    if (result.hasVisualOverflow != hasVisualOverflow) {
                                        hasVisualOverflow = result.hasVisualOverflow
                                    }
                                }
                            )
                            if (showViewMore) {
                                Text(
                                    text = "View More",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { showDetailDialog = true }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                        .testTag("picker_term_view_more_${term.id}")
                                )
                            }
                        }

                        if (onEditTermInline != null) {
                            Spacer(Modifier.width(6.dp))
                            TextButton(
                                onClick = {
                                    onDismiss()
                                    onEditTermInline(term)
                                },
                                modifier = Modifier.heightIn(min = 40.dp)
                            ) {
                                Text("Edit", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                if (showDetailDialog) {
                    TermConditionDetailDialog(
                        title = term.title.ifBlank { "Term & Condition Details" },
                        content = term.content,
                        badgeLabel = if (term.isInvoiceTerm()) "Invoice Term" else "Quotation Term",
                        isDefault = term.defaultSelected,
                        onDismiss = { showDetailDialog = false }
                    )
                }
            }
        }
    }
}


