package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CustomerEntity
import com.example.data.local.InvoiceWithDetails
import com.example.data.preferences.AppPreferences
import com.example.model.FinancialCalculator
import com.example.model.Formatters
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import java.math.BigDecimal

@Composable
fun CustomersScreen(
    customers: List<CustomerEntity>,
    invoices: List<InvoiceWithDetails>,
    preferences: AppPreferences,
    openNewDialogInitially: Boolean = false,
    onConsumeInitialDialog: () -> Unit = {},
    onSaveCustomer: (CustomerEntity) -> Unit,
    onDeleteCustomer: (Long) -> Unit,
    onOpenInvoice: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var showForm by remember { mutableStateOf(openNewDialogInitially) }
    var deleteTarget by remember { mutableStateOf<CustomerEntity?>(null) }
    var historyTarget by remember { mutableStateOf<CustomerEntity?>(null) }

    if (openNewDialogInitially) {
        onConsumeInitialDialog()
    }

    val filtered = remember(customers, query) {
        customers.filter { c ->
            query.isBlank() ||
                c.name.contains(query, ignoreCase = true) ||
                c.customerCode.contains(query, ignoreCase = true) ||
                c.phone.contains(query, ignoreCase = true)
        }
    }

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingCustomer = null
                    showForm = true
                },
                modifier = Modifier.testTag("fab_add_customer")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Tambah Pelanggan")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Cari nama, ID pelanggan, atau telepon...") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, "Bersihkan")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )

            if (filtered.isEmpty()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Default.People,
                        title = "Belum Ada Pelanggan",
                        description = "Simpan data pelanggan untuk pengisian invoice otomatis dan pelacakan riwayat transaksi.",
                        buttonText = "Tambah Pelanggan",
                        onButtonClick = {
                            editingCustomer = null
                            showForm = true
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { cust ->
                        val custInvoices = invoices.filter {
                            it.invoice.customerId == cust.id ||
                                it.invoice.customerName.equals(cust.name, ignoreCase = true)
                        }
                        val totalVolume = custInvoices.fold(BigDecimal.ZERO) { acc, d ->
                            val rate = FinancialCalculator.parseDecimal(d.invoice.exchangeRateToBase).let {
                                if (it > BigDecimal.ZERO) it else BigDecimal.ONE
                            }
                            val mult = if (d.invoice.currencyCode.equals(preferences.baseCurrencyCode, ignoreCase = true)) BigDecimal.ONE else rate
                            acc.add(FinancialCalculator.parseDecimal(d.invoice.grandTotal).multiply(mult))
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { historyTarget = cust },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cust.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${cust.customerCode} • ${cust.phone.ifBlank { "-" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (cust.address.isNotBlank()) {
                                            Text(
                                                text = cust.address,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Row {
                                        IconButton(onClick = {
                                            editingCustomer = cust
                                            showForm = true
                                        }) {
                                            Icon(Icons.Default.Edit, "Edit", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { deleteTarget = cust }) {
                                            Icon(Icons.Default.Delete, "Hapus", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${custInvoices.size} Invoice",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Total: ${Formatters.formatMoney(totalVolume, preferences.baseCurrencyCode, preferences.numberLocaleMode)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        CustomerFormDialog(
            initial = editingCustomer,
            onSave = { entity ->
                onSaveCustomer(entity)
                showForm = false
            },
            onDismiss = { showForm = false }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "Hapus Pelanggan?",
            message = "Pelanggan ${target.name} akan dihapus. Invoice yang sudah terbit tetap aman.",
            onConfirm = {
                onDeleteCustomer(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }

    historyTarget?.let { cust ->
        val custInvoices = invoices.filter {
            it.invoice.customerId == cust.id || it.invoice.customerName.equals(cust.name, ignoreCase = true)
        }
        AlertDialog(
            onDismissRequest = { historyTarget = null },
            title = { Text("Riwayat Invoice: ${cust.name}") },
            text = {
                if (custInvoices.isEmpty()) {
                    Text("Belum ada transaksi untuk pelanggan ini.")
                } else {
                    LazyColumn(
                        modifier = Modifier.height(260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(custInvoices, key = { it.invoice.id }) { d ->
                            val inv = d.invoice
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        historyTarget = null
                                        onOpenInvoice(inv.id)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(inv.invoiceNumber, fontWeight = FontWeight.Bold)
                                        Text(Formatters.formatDate(inv.issueDateMillis, preferences.dateFormatPattern), style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(
                                        Formatters.formatMoney(
                                            FinancialCalculator.parseDecimal(inv.grandTotal),
                                            inv.currencyCode,
                                            preferences.numberLocaleMode
                                        ),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { historyTarget = null }) { Text("Tutup") } }
        )
    }
}

@Composable
private fun CustomerFormDialog(
    initial: CustomerEntity?,
    onSave: (CustomerEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var code by remember { mutableStateOf(initial?.customerCode.orEmpty()) }
    var phone by remember { mutableStateOf(initial?.phone.orEmpty()) }
    var email by remember { mutableStateOf(initial?.email.orEmpty()) }
    var address by remember { mutableStateOf(initial?.address.orEmpty()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Pelanggan" else "Edit Pelanggan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Pelanggan / Perusahaan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("ID Pelanggan (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("No. Telepon / WhatsApp") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Alamat") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Tambahan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            CustomerEntity(
                                id = initial?.id ?: 0L,
                                customerCode = code.trim(),
                                name = name.trim(),
                                address = address.trim(),
                                phone = phone.trim(),
                                email = email.trim(),
                                notes = notes.trim(),
                                createdAt = initial?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    }
                }
            ) { Text("Simpan") }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Batal") } }
    )
}
