package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.unit.dp
import com.example.data.local.CompanyProfileEntity
import com.example.data.local.InvoiceWithDetails
import com.example.data.local.ReceiptEntity
import com.example.data.local.SignatureEntity
import com.example.data.preferences.AppPreferences
import com.example.model.FinancialCalculator
import com.example.model.Formatters
import com.example.model.SupportedCurrencies
import com.example.model.TerbilangHelper
import com.example.ui.PdfAction
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptsScreen(
    receipts: List<ReceiptEntity>,
    invoices: List<InvoiceWithDetails>,
    companyProfile: CompanyProfileEntity,
    signatures: List<SignatureEntity>,
    preferences: AppPreferences,
    openCreatorInitially: Boolean = false,
    onConsumeInitialDialog: () -> Unit = {},
    onSaveReceipt: (ReceiptEntity) -> Unit,
    onDeleteReceipt: (Long) -> Unit,
    onActionPdf: (ReceiptEntity, PdfAction) -> Unit,
    onPrintReceipt: (ReceiptEntity) -> Unit,
    onBack: () -> Unit
) {
    var showCreate by remember { mutableStateOf(openCreatorInitially) }
    var deleteTarget by remember { mutableStateOf<ReceiptEntity?>(null) }

    if (openCreatorInitially) {
        onConsumeInitialDialog()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Kwitansi Pembayaran") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                modifier = Modifier.testTag("fab_create_receipt")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Buat Kwitansi")
            }
        }
    ) { innerPadding ->
        if (receipts.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp)
            ) {
                EmptyStateCard(
                    icon = Icons.Default.Receipt,
                    title = "Belum Ada Kwitansi",
                    description = "Buat kwitansi resmi dengan terbilang otomatis, stempel, dan tanda tangan perusahaan.",
                    buttonText = "Buat Kwitansi",
                    onButtonClick = { showCreate = true }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(receipts, key = { it.id }) { receipt ->
                    val amt = FinancialCalculator.parseDecimal(receipt.amount)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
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
                                        receipt.receiptNumber,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "Dari: ${receipt.payerName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        receipt.paymentFor,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "${receipt.paymentMethod} • ${Formatters.formatDate(receipt.paymentDateMillis, preferences.dateFormatPattern)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    Formatters.formatMoney(amt, receipt.currencyCode, preferences.numberLocaleMode),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Terbilang: ${receipt.terbilangText}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row {
                                    TextButton(onClick = { onActionPdf(receipt, PdfAction.PREVIEW) }) {
                                        Icon(Icons.Default.PictureAsPdf, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("PDF")
                                    }
                                    TextButton(onClick = { onActionPdf(receipt, PdfAction.SHARE_WHATSAPP) }) {
                                        Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("WA")
                                    }
                                    TextButton(onClick = { onPrintReceipt(receipt) }) {
                                        Icon(Icons.Default.Print, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Print")
                                    }
                                }
                                IconButton(onClick = { deleteTarget = receipt }) {
                                    Icon(Icons.Default.Delete, "Hapus", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        CreateReceiptDialog(
            invoices = invoices,
            companyProfile = companyProfile,
            signatures = signatures,
            preferences = preferences,
            onSave = { entity ->
                onSaveReceipt(entity)
                showCreate = false
            },
            onDismiss = { showCreate = false }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "Hapus Kwitansi?",
            message = "Kwitansi ${target.receiptNumber} akan dihapus permanen.",
            onConfirm = {
                onDeleteReceipt(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun CreateReceiptDialog(
    invoices: List<InvoiceWithDetails>,
    companyProfile: CompanyProfileEntity,
    signatures: List<SignatureEntity>,
    preferences: AppPreferences,
    onSave: (ReceiptEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var payerName by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("0") }
    var currencyCode by remember { mutableStateOf(preferences.defaultCurrencyCode) }
    var paymentFor by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("Transfer Bank") }
    var receiverName by remember { mutableStateOf(companyProfile.signerName) }
    var selectedInvoiceId by remember { mutableStateOf<Long?>(null) }

    val activeSig = signatures.firstOrNull { it.id == companyProfile.activeSignatureId }
    val amountDecimal = FinancialCalculator.parseDecimal(amountText)
    val terbilang = remember(amountDecimal, currencyCode) {
        TerbilangHelper.toTerbilang(amountDecimal, currencyCode)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat Kwitansi Pembayaran") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (invoices.isNotEmpty()) {
                    Text("Ambil dari Invoice (Opsional):", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        invoices.take(8).forEach { d ->
                            val inv = d.invoice
                            FilterChip(
                                selected = selectedInvoiceId == inv.id,
                                onClick = {
                                    selectedInvoiceId = inv.id
                                    payerName = inv.customerName
                                    amountText = inv.grandTotal
                                    currencyCode = inv.currencyCode
                                    paymentFor = "Pembayaran ${inv.title} (${inv.invoiceNumber})"
                                },
                                label = { Text(inv.invoiceNumber) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = payerName,
                    onValueChange = { payerName = it },
                    label = { Text("Telah Diterima Dari") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Nominal") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(2f)
                    )
                    OutlinedTextField(
                        value = currencyCode,
                        onValueChange = { currencyCode = it.uppercase().take(5) },
                        label = { Text("Kurs") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SupportedCurrencies.presets.take(6).forEach { c ->
                        FilterChip(
                            selected = currencyCode.equals(c.code, ignoreCase = true),
                            onClick = { currencyCode = c.code },
                            label = { Text(c.code) }
                        )
                    }
                }

                Text(
                    text = "Terbilang: $terbilang",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )

                OutlinedTextField(
                    value = paymentFor,
                    onValueChange = { paymentFor = it },
                    label = { Text("Untuk Pembayaran") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = method,
                    onValueChange = { method = it },
                    label = { Text("Metode Pembayaran") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = receiverName,
                    onValueChange = { receiverName = it },
                    label = { Text("Nama Penerima") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (payerName.isNotBlank() && amountDecimal > java.math.BigDecimal.ZERO) {
                        onSave(
                            ReceiptEntity(
                                receiptNumber = "",
                                invoiceId = selectedInvoiceId,
                                payerName = payerName.trim(),
                                amount = amountDecimal.toPlainString(),
                                currencyCode = currencyCode,
                                terbilangText = terbilang,
                                paymentFor = paymentFor.ifBlank { "Pembayaran transaksi" },
                                paymentDateMillis = System.currentTimeMillis(),
                                paymentMethod = method.ifBlank { "Transfer Bank" },
                                receiverName = receiverName.ifBlank { companyProfile.signerName },
                                signerName = companyProfile.signerName,
                                signerTitle = companyProfile.signerTitle,
                                signaturePath = activeSig?.imagePath,
                                stampPath = companyProfile.stampPath,
                                companyName = companyProfile.companyName,
                                companyAddress = companyProfile.address,
                                companyPhone = companyProfile.phone,
                                logoPath = companyProfile.logoPath
                            )
                        )
                    }
                }
            ) { Text("Simpan Kwitansi") }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Batal") } }
    )
}
