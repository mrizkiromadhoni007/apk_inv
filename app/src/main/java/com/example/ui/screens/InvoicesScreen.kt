package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.example.data.local.InvoiceWithDetails
import com.example.data.preferences.AppPreferences
import com.example.model.FinancialCalculator
import com.example.model.Formatters
import com.example.model.InvoiceStatus
import com.example.model.PdfPaperSize
import com.example.ui.PdfAction
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusBadge
import java.math.BigDecimal

@Composable
fun InvoicesScreen(
    invoices: List<InvoiceWithDetails>,
    preferences: AppPreferences,
    onCreateInvoice: () -> Unit,
    onEditInvoice: (Long) -> Unit,
    onDuplicateInvoice: (Long) -> Unit,
    onDeleteInvoice: (Long) -> Unit,
    onMarkPaid: (Long, String, String, Boolean) -> Unit,
    onRecordPayment: (Long, BigDecimal, String, String, String, Boolean) -> Unit,
    onExportPdf: (InvoiceWithDetails, PdfPaperSize, PdfAction) -> Unit,
    onPrintPdf: (InvoiceWithDetails, PdfPaperSize) -> Unit,
    onSavePdfToDevice: (InvoiceWithDetails, PdfPaperSize) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf<InvoiceStatus?>(null) }
    var dateRangeDays by remember { mutableStateOf<Int?>(null) } // null = All, 7, 30, 90

    var deleteTarget by remember { mutableStateOf<InvoiceWithDetails?>(null) }
    var paymentTarget by remember { mutableStateOf<InvoiceWithDetails?>(null) }
    var pdfTarget by remember { mutableStateOf<InvoiceWithDetails?>(null) }

    val filtered = remember(invoices, searchQuery, selectedStatus, dateRangeDays) {
        val now = System.currentTimeMillis()
        invoices.filter { d ->
            val inv = d.invoice
            val matchesQuery = searchQuery.isBlank() ||
                inv.invoiceNumber.contains(searchQuery, ignoreCase = true) ||
                inv.customerName.contains(searchQuery, ignoreCase = true) ||
                inv.title.contains(searchQuery, ignoreCase = true)
            val matchesStatus = selectedStatus == null || inv.status == selectedStatus?.name
            val matchesDate = dateRangeDays == null ||
                inv.issueDateMillis >= (now - dateRangeDays!! * 86_400_000L)
            matchesQuery && matchesStatus && matchesDate
        }
    }

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateInvoice,
                modifier = Modifier.testTag("fab_create_invoice")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Buat Invoice")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Search & Filter Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari nomor invoice, pelanggan, atau judul...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Bersihkan")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invoice_search_input")
                )

                // Status Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedStatus == null,
                        onClick = { selectedStatus = null },
                        label = { Text("Semua (${invoices.size})") }
                    )
                    InvoiceStatus.entries.forEach { st ->
                        val count = invoices.count { it.invoice.status == st.name }
                        FilterChip(
                            selected = selectedStatus == st,
                            onClick = { selectedStatus = if (selectedStatus == st) null else st },
                            label = { Text("${st.label} ($count)") }
                        )
                    }
                }

                // Date Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(null to "Semua Tanggal", 7 to "7 Hari", 30 to "30 Hari", 90 to "90 Hari").forEach { (days, label) ->
                        FilterChip(
                            selected = dateRangeDays == days,
                            onClick = { dateRangeDays = days },
                            label = { Text(label) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Default.ReceiptLong,
                        title = if (invoices.isEmpty()) "Belum Ada Invoice" else "Tidak Ada Hasil",
                        description = if (invoices.isEmpty()) {
                            "Buat invoice profesional pertama Anda dan kelola status pembayarannya di sini."
                        } else {
                            "Coba ubah kata kunci pencarian atau filter status."
                        },
                        buttonText = "Buat Invoice",
                        onButtonClick = onCreateInvoice
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.invoice.id }) { details ->
                        InvoiceListCard(
                            details = details,
                            preferences = preferences,
                            onEdit = { onEditInvoice(details.invoice.id) },
                            onDuplicate = { onDuplicateInvoice(details.invoice.id) },
                            onMarkPaid = {
                                onMarkPaid(
                                    details.invoice.id,
                                    "Transfer Bank",
                                    details.invoice.signerName,
                                    true
                                )
                            },
                            onRecordPayment = { paymentTarget = details },
                            onPdfMenu = { pdfTarget = details },
                            onDelete = { deleteTarget = details }
                        )
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "Hapus Invoice?",
            message = "Invoice ${target.invoice.invoiceNumber} (${target.invoice.customerName}) akan dihapus permanen.",
            onConfirm = {
                onDeleteInvoice(target.invoice.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }

    paymentTarget?.let { target ->
        RecordPaymentDialog(
            details = target,
            preferences = preferences,
            onConfirm = { amount, method, notes, receiver, makeReceipt ->
                onRecordPayment(target.invoice.id, amount, method, notes, receiver, makeReceipt)
                paymentTarget = null
            },
            onDismiss = { paymentTarget = null }
        )
    }

    pdfTarget?.let { target ->
        PdfExportDialog(
            invoiceNumber = target.invoice.invoiceNumber,
            onPreview = { size ->
                onExportPdf(target, size, PdfAction.PREVIEW)
                pdfTarget = null
            },
            onSaveToDevice = { size ->
                onSavePdfToDevice(target, size)
                pdfTarget = null
            },
            onShareWhatsApp = { size ->
                onExportPdf(target, size, PdfAction.SHARE_WHATSAPP)
                pdfTarget = null
            },
            onShareOther = { size ->
                onExportPdf(target, size, PdfAction.SHARE_GENERAL)
                pdfTarget = null
            },
            onPrint = { size ->
                onPrintPdf(target, size)
                pdfTarget = null
            },
            onDismiss = { pdfTarget = null }
        )
    }
}

@Composable
private fun InvoiceListCard(
    details: InvoiceWithDetails,
    preferences: AppPreferences,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onMarkPaid: () -> Unit,
    onRecordPayment: () -> Unit,
    onPdfMenu: () -> Unit,
    onDelete: () -> Unit
) {
    val inv = details.invoice
    val status = runCatching { InvoiceStatus.valueOf(inv.status) }.getOrDefault(InvoiceStatus.UNPAID)
    val grand = FinancialCalculator.parseDecimal(inv.grandTotal)
    val dp = FinancialCalculator.parseDecimal(inv.downPayment)
    val paid = FinancialCalculator.parseDecimal(inv.paidAmount)
    val remaining = grand.subtract(dp).subtract(paid).max(BigDecimal.ZERO)
    var showMore by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .testTag("invoice_item_${inv.id}"),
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = inv.invoiceNumber,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusBadge(status)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = inv.customerName.ifBlank { "Pelanggan Umum" },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${inv.title} • Jatuh tempo: ${Formatters.formatDate(inv.dueDateMillis, preferences.dateFormatPattern)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Formatters.formatMoney(grand, inv.currencyCode, preferences.numberLocaleMode),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (remaining > BigDecimal.ZERO && status != InvoiceStatus.PAID) {
                        Text(
                            text = "Sisa: ${Formatters.formatMoney(remaining, inv.currencyCode, preferences.numberLocaleMode)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit")
                    }
                    TextButton(onClick = onPdfMenu) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF / Bagikan")
                    }
                }

                Column {
                    TextButton(onClick = { showMore = true }) {
                        Text("Aksi Lain")
                    }
                    DropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }) {
                        if (status != InvoiceStatus.PAID) {
                            DropdownMenuItem(
                                text = { Text("Tandai Lunas + Kwitansi") },
                                leadingIcon = { Icon(Icons.Default.CheckCircle, null) },
                                onClick = {
                                    showMore = false
                                    onMarkPaid()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Catat Pembayaran") },
                                leadingIcon = { Icon(Icons.Default.Payment, null) },
                                onClick = {
                                    showMore = false
                                    onRecordPayment()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Duplikasi Invoice") },
                            leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
                            onClick = {
                                showMore = false
                                onDuplicate()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Hapus Invoice", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                showMore = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RecordPaymentDialog(
    details: InvoiceWithDetails,
    preferences: AppPreferences,
    onConfirm: (BigDecimal, String, String, String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val inv = details.invoice
    val grand = FinancialCalculator.parseDecimal(inv.grandTotal)
    val dp = FinancialCalculator.parseDecimal(inv.downPayment)
    val paid = FinancialCalculator.parseDecimal(inv.paidAmount)
    val remaining = grand.subtract(dp).subtract(paid).max(BigDecimal.ZERO)

    var amountText by remember { mutableStateOf(remaining.toPlainString()) }
    var method by remember { mutableStateOf("Transfer Bank") }
    var notes by remember { mutableStateOf("Pembayaran ${inv.invoiceNumber}") }
    var receiver by remember { mutableStateOf(inv.signerName.ifBlank { inv.companyName }) }
    var createReceipt by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Pembayaran") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Sisa Tagihan: ${Formatters.formatMoney(remaining, inv.currencyCode, preferences.numberLocaleMode)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Nominal Pembayaran (${inv.currencyCode})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = method,
                    onValueChange = { method = it },
                    label = { Text("Metode Pembayaran (Transfer / Tunai / QRIS)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = receiver,
                    onValueChange = { receiver = it },
                    label = { Text("Nama Penerima") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Keterangan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { createReceipt = !createReceipt }
                ) {
                    Checkbox(checked = createReceipt, onCheckedChange = { createReceipt = it })
                    Text("Buat Kwitansi otomatis", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = FinancialCalculator.parseDecimal(amountText)
                    if (amt > BigDecimal.ZERO) {
                        onConfirm(amt, method, notes, receiver, createReceipt)
                    }
                }
            ) {
                Text("Simpan Pembayaran")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun PdfExportDialog(
    invoiceNumber: String,
    onPreview: (PdfPaperSize) -> Unit,
    onSaveToDevice: (PdfPaperSize) -> Unit,
    onShareWhatsApp: (PdfPaperSize) -> Unit,
    onShareOther: (PdfPaperSize) -> Unit,
    onPrint: (PdfPaperSize) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedSize by remember { mutableStateOf(PdfPaperSize.A4) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export & Bagikan PDF\n#$invoiceNumber") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pilih Ukuran Kertas:", style = MaterialTheme.typography.labelLarge)
                PdfPaperSize.entries.forEach { size ->
                    FilterChip(
                        selected = selectedSize == size,
                        onClick = { selectedSize = size },
                        label = { Text(size.label) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = { onPreview(selectedSize) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PictureAsPdf, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Preview PDF")
                }
                OutlinedButton(
                    onClick = { onSaveToDevice(selectedSize) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Download / Simpan PDF")
                }
                OutlinedButton(
                    onClick = { onShareWhatsApp(selectedSize) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Share, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Bagikan ke WhatsApp")
                }
                OutlinedButton(
                    onClick = { onShareOther(selectedSize) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Share, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Bagikan ke Aplikasi Lain")
                }
                OutlinedButton(
                    onClick = { onPrint(selectedSize) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Print, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Print Printer Android")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
