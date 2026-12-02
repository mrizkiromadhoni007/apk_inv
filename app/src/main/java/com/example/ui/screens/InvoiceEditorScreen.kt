package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CompanyProfileEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceItemEntity
import com.example.data.local.InvoiceWithDetails
import com.example.data.local.SignatureEntity
import com.example.data.preferences.AppPreferences
import com.example.model.AdjustmentType
import com.example.model.DocumentType
import com.example.model.ElementAlignment
import com.example.model.ExchangeRateMode
import com.example.model.FinancialCalculator
import com.example.model.Formatters
import com.example.model.InvoiceFontOption
import com.example.model.InvoiceLineInput
import com.example.model.InvoiceStatus
import com.example.model.PdfPaperSize
import com.example.model.SupportedCurrencies
import com.example.model.TemplateStyle
import com.example.model.parseHexColor
import com.example.ui.PdfAction
import com.example.ui.components.InvoiceLivePreviewCard
import kotlinx.coroutines.launch
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceEditorScreen(
    invoiceId: Long?,
    companyProfile: CompanyProfileEntity,
    signatures: List<SignatureEntity>,
    customers: List<CustomerEntity>,
    preferences: AppPreferences,
    loadInvoice: suspend (Long) -> InvoiceWithDetails?,
    previewNextInvoiceNumber: suspend (DocumentType) -> String,
    computeRateToBase: suspend (String, String) -> Double,
    onSaveInvoice: (InvoiceEntity, List<InvoiceItemEntity>, Boolean, (Long) -> Unit) -> Unit,
    onExportPdf: (InvoiceWithDetails, PdfPaperSize, PdfAction) -> Unit,
    onPrintPdf: (InvoiceWithDetails, PdfPaperSize) -> Unit,
    onSavePdfToDevice: (InvoiceWithDetails, PdfPaperSize) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Editor, 1 = Desain & Preview
    var initialized by remember { mutableStateOf(false) }

    val activeSig = remember(signatures, companyProfile.activeSignatureId) {
        signatures.firstOrNull { it.id == companyProfile.activeSignatureId }
    }

    var invoiceState by remember {
        val now = System.currentTimeMillis()
        mutableStateOf(
            InvoiceEntity(
                invoiceNumber = "",
                documentType = DocumentType.CORPORATE_INVOICE.name,
                status = InvoiceStatus.UNPAID.name,
                issueDateMillis = now,
                dueDateMillis = now + 14L * 86_400_000L,
                title = DocumentType.CORPORATE_INVOICE.defaultTitle,
                companyName = companyProfile.companyName,
                companyAddress = companyProfile.address,
                companyPhone = companyProfile.phone,
                companyEmail = companyProfile.email,
                companyWebsite = companyProfile.website,
                companyNpwp = companyProfile.npwp,
                bankName = companyProfile.bankName,
                bankAccountNumber = companyProfile.accountNumber,
                bankAccountHolder = companyProfile.accountHolderName,
                currencyCode = preferences.defaultCurrencyCode,
                baseCurrencyCode = preferences.baseCurrencyCode,
                exchangeRateToBase = "1",
                exchangeRateMode = preferences.exchangeRateMode.name,
                discountType = AdjustmentType.PERCENT.name,
                discountValue = preferences.defaultDiscountPercent.toString(),
                taxType = AdjustmentType.PERCENT.name,
                taxValue = preferences.defaultTaxPercent.toString(),
                templateStyle = preferences.defaultTemplate.name,
                accentColorHex = preferences.defaultTemplate.defaultAccentHex,
                logoPath = companyProfile.logoPath,
                logoScale = companyProfile.logoScale,
                logoAlignment = companyProfile.logoAlignment,
                stampPath = companyProfile.stampPath,
                stampScale = companyProfile.stampScale,
                stampRotation = companyProfile.stampRotation,
                stampAlignment = companyProfile.stampAlignment,
                signaturePath = activeSig?.imagePath,
                signerName = companyProfile.signerName,
                signerTitle = companyProfile.signerTitle,
                signatureAlignment = companyProfile.signatureAlignment,
                showSignature = companyProfile.signatureEnabled,
                footerText = companyProfile.defaultFooterText
            )
        )
    }

    val itemList = remember {
        mutableStateListOf(
            InvoiceLineInput(
                name = "Jasa Layanan / Produk",
                description = "",
                quantity = BigDecimal.ONE,
                unit = "Unit",
                unitPrice = BigDecimal("100000"),
                discount = BigDecimal.ZERO
            )
        )
    }

    LaunchedEffect(invoiceId) {
        if (!initialized) {
            if (invoiceId != null && invoiceId > 0L) {
                val existing = loadInvoice(invoiceId)
                if (existing != null) {
                    invoiceState = existing.invoice
                    itemList.clear()
                    existing.items.sortedBy { it.sortOrder }.forEach { item ->
                        itemList.add(
                            InvoiceLineInput(
                                id = item.id,
                                name = item.name,
                                description = item.description,
                                quantity = FinancialCalculator.parseDecimal(item.quantity),
                                unit = item.unit,
                                unitPrice = FinancialCalculator.parseDecimal(item.unitPrice),
                                discount = FinancialCalculator.parseDecimal(item.discount)
                            )
                        )
                    }
                }
            } else {
                val nextNo = previewNextInvoiceNumber(DocumentType.CORPORATE_INVOICE)
                val rate = computeRateToBase(preferences.defaultCurrencyCode, preferences.baseCurrencyCode)
                invoiceState = invoiceState.copy(
                    invoiceNumber = nextNo,
                    exchangeRateToBase = String.format(java.util.Locale.US, "%.4f", rate).trimEnd('0').trimEnd('.')
                )
            }
            initialized = true
        }
    }

    val totals = remember(
        itemList.toList(),
        invoiceState.discountType,
        invoiceState.discountValue,
        invoiceState.taxType,
        invoiceState.taxValue,
        invoiceState.additionalFee,
        invoiceState.downPayment,
        invoiceState.paidAmount
    ) {
        FinancialCalculator.compute(
            items = itemList.toList(),
            discountType = runCatching { AdjustmentType.valueOf(invoiceState.discountType) }.getOrDefault(AdjustmentType.PERCENT),
            discountValue = FinancialCalculator.parseDecimal(invoiceState.discountValue),
            taxType = runCatching { AdjustmentType.valueOf(invoiceState.taxType) }.getOrDefault(AdjustmentType.PERCENT),
            taxValue = FinancialCalculator.parseDecimal(invoiceState.taxValue),
            additionalFee = FinancialCalculator.parseDecimal(invoiceState.additionalFee),
            downPayment = FinancialCalculator.parseDecimal(invoiceState.downPayment),
            paidAmount = FinancialCalculator.parseDecimal(invoiceState.paidAmount)
        )
    }

    var showCustomerPicker by remember { mutableStateOf(false) }
    var editingItemIndex by remember { mutableStateOf<Int?>(null) }
    var showAddItemDialog by remember { mutableStateOf(false) }
    var showIssueDatePicker by remember { mutableStateOf(false) }
    var showDueDatePicker by remember { mutableStateOf(false) }
    var showCustomCurrencyDialog by remember { mutableStateOf(false) }
    var showPdfMenu by remember { mutableStateOf(false) }

    fun buildCurrentDetails(): InvoiceWithDetails {
        val entity = invoiceState.copy(grandTotal = totals.grandTotal.toPlainString())
        val itemEntities = itemList.mapIndexed { idx, it ->
            InvoiceItemEntity(
                invoiceId = entity.id,
                sortOrder = idx,
                name = it.name,
                description = it.description,
                quantity = it.quantity.toPlainString(),
                unit = it.unit,
                unitPrice = it.unitPrice.toPlainString(),
                discount = it.discount.toPlainString()
            )
        }
        return InvoiceWithDetails(entity, itemEntities, emptyList())
    }

    fun triggerSave(afterSave: ((InvoiceWithDetails) -> Unit)? = null) {
        val current = buildCurrentDetails()
        onSaveInvoice(current.invoice, current.items, invoiceState.id == 0L) { savedId ->
            invoiceState = current.invoice.copy(id = savedId)
            val savedDetails = current.copy(invoice = invoiceState)
            if (afterSave != null) {
                afterSave(savedDetails)
            } else {
                onBack()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (invoiceState.id == 0L) "Buat Dokumen" else "Edit ${invoiceState.invoiceNumber}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showPdfMenu = true },
                        modifier = Modifier.testTag("editor_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF & Bagikan")
                    }
                    Button(
                        onClick = { triggerSave(null) },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("editor_save_button")
                    ) {
                        Icon(Icons.Default.Save, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Simpan")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Editor Data") },
                    icon = { Icon(Icons.Default.Edit, null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Desain & Live Preview") },
                    icon = { Icon(Icons.Default.Palette, null, modifier = Modifier.size(18.dp)) }
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Document Type & Info
                    item {
                        EditorSectionCard("1. Jenis Dokumen & Informasi Invoice") {
                            Text("Jenis Dokumen", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DocumentType.entries.forEach { docType ->
                                    val selected = invoiceState.documentType == docType.name
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            scope.launch {
                                                val suggestedNum = if (invoiceState.id == 0L) {
                                                    previewNextInvoiceNumber(docType)
                                                } else invoiceState.invoiceNumber
                                                invoiceState = invoiceState.copy(
                                                    documentType = docType.name,
                                                    title = docType.defaultTitle,
                                                    invoiceNumber = suggestedNum
                                                )
                                            }
                                        },
                                        label = { Text(docType.label) }
                                    )
                                }
                            }

                            Text("Status", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                InvoiceStatus.entries.forEach { st ->
                                    FilterChip(
                                        selected = invoiceState.status == st.name,
                                        onClick = { invoiceState = invoiceState.copy(status = st.name) },
                                        label = { Text(st.label) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = invoiceState.invoiceNumber,
                                onValueChange = { invoiceState = invoiceState.copy(invoiceNumber = it) },
                                label = { Text("Nomor Invoice / Dokumen (Manual/Otomatis)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_invoice_number")
                            )

                            OutlinedTextField(
                                value = invoiceState.title,
                                onValueChange = { invoiceState = invoiceState.copy(title = it) },
                                label = { Text("Judul Dokumen") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showIssueDatePicker = true },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.CalendarMonth, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Column {
                                        Text("Terbit", style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            Formatters.formatDate(invoiceState.issueDateMillis, preferences.dateFormatPattern),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { showDueDatePicker = true },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.CalendarMonth, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Column {
                                        Text("Jatuh Tempo", style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            Formatters.formatDate(invoiceState.dueDateMillis, preferences.dateFormatPattern),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = invoiceState.transactionRef,
                                onValueChange = { invoiceState = invoiceState.copy(transactionRef = it) },
                                label = { Text("Referensi Transaksi / PO (Opsional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = invoiceState.description,
                                onValueChange = { invoiceState = invoiceState.copy(description = it) },
                                label = { Text("Deskripsi Pekerjaan / Proyek") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // 2. Customer Info
                    item {
                        EditorSectionCard("2. Informasi Pelanggan") {
                            OutlinedButton(
                                onClick = { showCustomerPicker = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("btn_pick_customer")
                            ) {
                                Icon(Icons.Default.People, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Pilih Pelanggan Tersimpan (${customers.size})")
                            }

                            OutlinedTextField(
                                value = invoiceState.customerName,
                                onValueChange = { invoiceState = invoiceState.copy(customerName = it) },
                                label = { Text("Nama Pelanggan / Perusahaan") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_customer_name")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = invoiceState.customerCode,
                                    onValueChange = { invoiceState = invoiceState.copy(customerCode = it) },
                                    label = { Text("ID Pelanggan") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = invoiceState.customerPhone,
                                    onValueChange = { invoiceState = invoiceState.copy(customerPhone = it) },
                                    label = { Text("No. Telepon") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = invoiceState.customerEmail,
                                onValueChange = { invoiceState = invoiceState.copy(customerEmail = it) },
                                label = { Text("Email Pelanggan") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = invoiceState.customerAddress,
                                onValueChange = { invoiceState = invoiceState.copy(customerAddress = it) },
                                label = { Text("Alamat Pelanggan") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = invoiceState.customerNotes,
                                onValueChange = { invoiceState = invoiceState.copy(customerNotes = it) },
                                label = { Text("Informasi Tambahan Pelanggan") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // 3. Multi-Currency & Kurs
                    item {
                        EditorSectionCard("3. Mata Uang & Pengaturan Kurs") {
                            Text("Mata Uang Invoice", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SupportedCurrencies.presets.forEach { cur ->
                                    FilterChip(
                                        selected = invoiceState.currencyCode.equals(cur.code, ignoreCase = true),
                                        onClick = {
                                            scope.launch {
                                                val rate = computeRateToBase(cur.code, invoiceState.baseCurrencyCode)
                                                invoiceState = invoiceState.copy(
                                                    currencyCode = cur.code,
                                                    exchangeRateToBase = String.format(java.util.Locale.US, "%.4f", rate).trimEnd('0').trimEnd('.')
                                                )
                                            }
                                        },
                                        label = { Text("${cur.code} (${cur.symbol})") }
                                    )
                                }
                                FilterChip(
                                    selected = SupportedCurrencies.presets.none { it.code.equals(invoiceState.currencyCode, ignoreCase = true) },
                                    onClick = { showCustomCurrencyDialog = true },
                                    label = { Text("Lainnya...") }
                                )
                            }

                            Text("Mode Kurs", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ExchangeRateMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = invoiceState.exchangeRateMode == mode.name,
                                        onClick = { invoiceState = invoiceState.copy(exchangeRateMode = mode.name) },
                                        label = { Text(mode.label) }
                                    )
                                }
                            }

                            if (!invoiceState.currencyCode.equals(invoiceState.baseCurrencyCode, ignoreCase = true)) {
                                OutlinedTextField(
                                    value = invoiceState.exchangeRateToBase,
                                    onValueChange = { invoiceState = invoiceState.copy(exchangeRateToBase = it) },
                                    label = { Text("Kurs (1 ${invoiceState.currencyCode} = ... ${invoiceState.baseCurrencyCode})") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Tampilkan info kurs pada invoice", style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = invoiceState.showExchangeRate,
                                        onCheckedChange = { invoiceState = invoiceState.copy(showExchangeRate = it) }
                                    )
                                }
                            }
                        }
                    }

                    // 4. Items Table
                    item {
                        EditorSectionCard("4. Daftar Item Barang / Jasa") {
                            if (itemList.isEmpty()) {
                                Text(
                                    "Belum ada item. Ketuk Tambah Item.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    itemsIndexed(itemList) { index, item ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingItemIndex = index }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name.ifBlank { "Item #${index + 1}" },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (item.description.isNotBlank()) {
                                        Text(
                                            text = item.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "${Formatters.formatQuantity(item.quantity)} ${item.unit} × ${Formatters.formatMoney(item.unitPrice, invoiceState.currencyCode, preferences.numberLocaleMode)}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    if (item.discount > BigDecimal.ZERO) {
                                        Text(
                                            text = "Diskon: -${Formatters.formatMoney(item.discount, invoiceState.currencyCode, preferences.numberLocaleMode)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = Formatters.formatMoney(item.netSubtotal, invoiceState.currencyCode, preferences.numberLocaleMode),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row {
                                        IconButton(onClick = { editingItemIndex = index }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit Item", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { itemList.removeAt(index) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Hapus Item", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Button(
                            onClick = { showAddItemDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_add_invoice_item")
                        ) {
                            Icon(Icons.Default.Add, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Tambah Item Barang / Jasa")
                        }
                    }

                    // 5. Discounts, Tax, Fees, DP & Real-time Summary
                    item {
                        EditorSectionCard("5. Diskon, Pajak, Biaya & Ringkasan") {
                            // Discount Type + Value
                            Text("Diskon Invoice", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AdjustmentType.entries.forEach { t ->
                                    FilterChip(
                                        selected = invoiceState.discountType == t.name,
                                        onClick = { invoiceState = invoiceState.copy(discountType = t.name) },
                                        label = { Text(t.label) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = invoiceState.discountValue,
                                onValueChange = { invoiceState = invoiceState.copy(discountValue = it) },
                                label = {
                                    Text(
                                        if (invoiceState.discountType == AdjustmentType.PERCENT.name) "Persentase Diskon (%)"
                                        else "Nominal Diskon (${invoiceState.currencyCode})"
                                    )
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Tax Type + Value
                            Text("Pajak (PPN / PPh)", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AdjustmentType.entries.forEach { t ->
                                    FilterChip(
                                        selected = invoiceState.taxType == t.name,
                                        onClick = { invoiceState = invoiceState.copy(taxType = t.name) },
                                        label = { Text(t.label) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = invoiceState.taxValue,
                                onValueChange = { invoiceState = invoiceState.copy(taxValue = it) },
                                label = {
                                    Text(
                                        if (invoiceState.taxType == AdjustmentType.PERCENT.name) "Persentase Pajak (%)"
                                        else "Nominal Pajak (${invoiceState.currencyCode})"
                                    )
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = invoiceState.additionalFee,
                                    onValueChange = { invoiceState = invoiceState.copy(additionalFee = it) },
                                    label = { Text("Biaya Tambahan") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = invoiceState.downPayment,
                                    onValueChange = { invoiceState = invoiceState.copy(downPayment = it) },
                                    label = { Text("Uang Muka (DP)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            OutlinedTextField(
                                value = invoiceState.paidAmount,
                                onValueChange = { invoiceState = invoiceState.copy(paidAmount = it) },
                                label = { Text("Pembayaran Diterima (${invoiceState.currencyCode})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            HorizontalDivider()

                            SummaryRow("Subtotal Item", Formatters.formatMoney(totals.itemsGrossSubtotal, invoiceState.currencyCode, preferences.numberLocaleMode))
                            SummaryRow("Total Diskon", "- ${Formatters.formatMoney(totals.totalDiscount, invoiceState.currencyCode, preferences.numberLocaleMode)}")
                            SummaryRow("Pajak", Formatters.formatMoney(totals.taxAmount, invoiceState.currencyCode, preferences.numberLocaleMode))
                            SummaryRow("Biaya Tambahan", Formatters.formatMoney(totals.additionalFee, invoiceState.currencyCode, preferences.numberLocaleMode))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("GRAND TOTAL", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    Formatters.formatMoney(totals.grandTotal, invoiceState.currencyCode, preferences.numberLocaleMode),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            SummaryRow("Uang Muka + Dibayar", Formatters.formatMoney(totals.downPayment.add(totals.paidAmount), invoiceState.currencyCode, preferences.numberLocaleMode))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Sisa Pembayaran", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    Formatters.formatMoney(totals.remainingBalance, invoiceState.currencyCode, preferences.numberLocaleMode),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (totals.remainingBalance > BigDecimal.ZERO) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }

                    // 6. Company Snapshot & Notes/Terms
                    item {
                        EditorSectionCard("6. Profil Perusahaan, Rekening & Catatan") {
                            OutlinedTextField(
                                value = invoiceState.companyName,
                                onValueChange = { invoiceState = invoiceState.copy(companyName = it) },
                                label = { Text("Nama Perusahaan") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = invoiceState.companyAddress,
                                onValueChange = { invoiceState = invoiceState.copy(companyAddress = it) },
                                label = { Text("Alamat Perusahaan") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = invoiceState.companyPhone,
                                    onValueChange = { invoiceState = invoiceState.copy(companyPhone = it) },
                                    label = { Text("Telepon") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = invoiceState.companyNpwp,
                                    onValueChange = { invoiceState = invoiceState.copy(companyNpwp = it) },
                                    label = { Text("NPWP (Opsional)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = invoiceState.companyEmail,
                                    onValueChange = { invoiceState = invoiceState.copy(companyEmail = it) },
                                    label = { Text("Email") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = invoiceState.companyWebsite,
                                    onValueChange = { invoiceState = invoiceState.copy(companyWebsite = it) },
                                    label = { Text("Website") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = invoiceState.bankName,
                                    onValueChange = { invoiceState = invoiceState.copy(bankName = it) },
                                    label = { Text("Nama Bank") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = invoiceState.bankAccountNumber,
                                    onValueChange = { invoiceState = invoiceState.copy(bankAccountNumber = it) },
                                    label = { Text("No. Rekening") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = invoiceState.bankAccountHolder,
                                onValueChange = { invoiceState = invoiceState.copy(bankAccountHolder = it) },
                                label = { Text("Nama Pemilik Rekening") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = invoiceState.signerName,
                                    onValueChange = { invoiceState = invoiceState.copy(signerName = it) },
                                    label = { Text("Nama Penanggung Jawab") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = invoiceState.signerTitle,
                                    onValueChange = { invoiceState = invoiceState.copy(signerTitle = it) },
                                    label = { Text("Jabatan") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = invoiceState.notes,
                                onValueChange = { invoiceState = invoiceState.copy(notes = it) },
                                label = { Text("Catatan") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = invoiceState.terms,
                                onValueChange = { invoiceState = invoiceState.copy(terms = it) },
                                label = { Text("Syarat & Ketentuan") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = invoiceState.footerText,
                                onValueChange = { invoiceState = invoiceState.copy(footerText = it) },
                                label = { Text("Teks Footer") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    item { Spacer(Modifier.height(24.dp)) }
                }
            } else {
                // TAB 1: Template Customizer & Live Preview
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        EditorSectionCard("Pilih Template & Gaya Dokumen") {
                            Text("6 Template Profesional", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TemplateStyle.entries.forEach { tpl ->
                                    FilterChip(
                                        selected = invoiceState.templateStyle == tpl.name,
                                        onClick = {
                                            invoiceState = invoiceState.copy(
                                                templateStyle = tpl.name,
                                                accentColorHex = tpl.defaultAccentHex
                                            )
                                        },
                                        label = { Text(tpl.label) }
                                    )
                                }
                            }

                            Text("Warna Utama", style = MaterialTheme.typography.labelLarge)
                            val colorSwatches = listOf("#1565C0", "#0C2947", "#047857", "#111827", "#7C2D12", "#6D28D9", "#B91C1C", "#0F766E")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                colorSwatches.forEach { hex ->
                                    val c = parseHexColor(hex)
                                    val selected = invoiceState.accentColorHex.equals(hex, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(
                                                width = if (selected) 3.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.onBackground else Color.White,
                                                shape = CircleShape
                                            )
                                            .clickable { invoiceState = invoiceState.copy(accentColorHex = hex) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }

                            Text("Jenis Font", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                InvoiceFontOption.entries.forEach { fontOpt ->
                                    FilterChip(
                                        selected = invoiceState.fontOption == fontOpt.name,
                                        onClick = { invoiceState = invoiceState.copy(fontOption = fontOpt.name) },
                                        label = { Text(fontOpt.label) }
                                    )
                                }
                            }

                            Text("Ukuran Logo (${String.format("%.1fx", invoiceState.logoScale)})", style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = invoiceState.logoScale,
                                onValueChange = { invoiceState = invoiceState.copy(logoScale = it) },
                                valueRange = 0.6f..1.8f
                            )

                            Text("Posisi Stempel & Tanda Tangan", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ElementAlignment.entries.forEach { align ->
                                    FilterChip(
                                        selected = invoiceState.signatureAlignment == align.name,
                                        onClick = {
                                            invoiceState = invoiceState.copy(
                                                signatureAlignment = align.name,
                                                stampAlignment = align.name
                                            )
                                        },
                                        label = { Text(align.label) }
                                    )
                                }
                            }

                            Text("Tampilkan / Sembunyikan Elemen", style = MaterialTheme.typography.labelLarge)
                            ToggleRow("Tampilkan Logo Perusahaan", invoiceState.showLogo) {
                                invoiceState = invoiceState.copy(showLogo = it)
                            }
                            ToggleRow("Tampilkan Stempel", invoiceState.showStamp) {
                                invoiceState = invoiceState.copy(showStamp = it)
                            }
                            ToggleRow("Tampilkan Tanda Tangan", invoiceState.showSignature) {
                                invoiceState = invoiceState.copy(showSignature = it)
                            }
                            ToggleRow("Tampilkan Info Rekening Bank", invoiceState.showBankInfo) {
                                invoiceState = invoiceState.copy(showBankInfo = it)
                            }
                            ToggleRow("Tampilkan Catatan", invoiceState.showNotes) {
                                invoiceState = invoiceState.copy(showNotes = it)
                            }
                            ToggleRow("Tampilkan Syarat & Ketentuan", invoiceState.showTerms) {
                                invoiceState = invoiceState.copy(showTerms = it)
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Live Preview Dokumen (Menyerupai Hasil PDF)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    item {
                        InvoiceLivePreviewCard(
                            invoice = invoiceState,
                            items = itemList.toList(),
                            totals = totals,
                            preferences = preferences
                        )
                    }

                    item {
                        Button(
                            onClick = { showPdfMenu = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Export PDF / Print / Bagikan WhatsApp")
                        }
                    }

                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }

    if (showCustomerPicker) {
        AlertDialog(
            onDismissRequest = { showCustomerPicker = false },
            title = { Text("Pilih Pelanggan") },
            text = {
                if (customers.isEmpty()) {
                    Text("Belum ada pelanggan tersimpan. Tambahkan pelanggan melalui menu Pelanggan.")
                } else {
                    LazyColumn(
                        modifier = Modifier.height(300.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(customers) { _, cust ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        invoiceState = invoiceState.copy(
                                            customerId = cust.id,
                                            customerCode = cust.customerCode,
                                            customerName = cust.name,
                                            customerAddress = cust.address,
                                            customerPhone = cust.phone,
                                            customerEmail = cust.email,
                                            customerNotes = cust.notes
                                        )
                                        showCustomerPicker = false
                                    },
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(cust.name, fontWeight = FontWeight.Bold)
                                    Text("${cust.customerCode} • ${cust.phone}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showCustomerPicker = false }) { Text("Tutup") } }
        )
    }

    if (showAddItemDialog) {
        ItemEditorDialog(
            initial = InvoiceLineInput(name = "", unit = "Unit", quantity = BigDecimal.ONE),
            currencyCode = invoiceState.currencyCode,
            onSave = { newItem ->
                itemList.add(newItem)
                showAddItemDialog = false
            },
            onDismiss = { showAddItemDialog = false }
        )
    }

    editingItemIndex?.let { idx ->
        if (idx in itemList.indices) {
            ItemEditorDialog(
                initial = itemList[idx],
                currencyCode = invoiceState.currencyCode,
                onSave = { updated ->
                    itemList[idx] = updated
                    editingItemIndex = null
                },
                onDismiss = { editingItemIndex = null }
            )
        }
    }

    if (showIssueDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = invoiceState.issueDateMillis)
        DatePickerDialog(
            onDismissRequest = { showIssueDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        invoiceState = invoiceState.copy(issueDateMillis = it)
                    }
                    showIssueDatePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = { TextButton(onClick = { showIssueDatePicker = false }) { Text("Batal") } }
        ) { DatePicker(state = state) }
    }

    if (showDueDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = invoiceState.dueDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDueDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        invoiceState = invoiceState.copy(dueDateMillis = it)
                    }
                    showDueDatePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = { TextButton(onClick = { showDueDatePicker = false }) { Text("Batal") } }
        ) { DatePicker(state = state) }
    }

    if (showCustomCurrencyDialog) {
        var customCode by remember { mutableStateOf(invoiceState.currencyCode) }
        AlertDialog(
            onDismissRequest = { showCustomCurrencyDialog = false },
            title = { Text("Kode Mata Uang Lainnya") },
            text = {
                OutlinedTextField(
                    value = customCode,
                    onValueChange = { customCode = it.uppercase().take(5) },
                    label = { Text("Kode (misal: KRW, AED, VND)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (customCode.isNotBlank()) {
                        invoiceState = invoiceState.copy(currencyCode = customCode.trim().uppercase())
                    }
                    showCustomCurrencyDialog = false
                }) { Text("Terapkan") }
            },
            dismissButton = { TextButton(onClick = { showCustomCurrencyDialog = false }) { Text("Batal") } }
        )
    }

    if (showPdfMenu) {
        PdfExportDialog(
            invoiceNumber = invoiceState.invoiceNumber,
            onPreview = { size ->
                showPdfMenu = false
                triggerSave { saved -> onExportPdf(saved, size, PdfAction.PREVIEW) }
            },
            onSaveToDevice = { size ->
                showPdfMenu = false
                triggerSave { saved -> onSavePdfToDevice(saved, size) }
            },
            onShareWhatsApp = { size ->
                showPdfMenu = false
                triggerSave { saved -> onExportPdf(saved, size, PdfAction.SHARE_WHATSAPP) }
            },
            onShareOther = { size ->
                showPdfMenu = false
                triggerSave { saved -> onExportPdf(saved, size, PdfAction.SHARE_GENERAL) }
            },
            onPrint = { size ->
                showPdfMenu = false
                triggerSave { saved -> onPrintPdf(saved, size) }
            },
            onDismiss = { showPdfMenu = false }
        )
    }
}

@Composable
private fun EditorSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            content()
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ItemEditorDialog(
    initial: InvoiceLineInput,
    currencyCode: String,
    onSave: (InvoiceLineInput) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var desc by remember { mutableStateOf(initial.description) }
    var qty by remember { mutableStateOf(initial.quantity.stripTrailingZeros().toPlainString()) }
    var unit by remember { mutableStateOf(initial.unit) }
    var price by remember { mutableStateOf(initial.unitPrice.stripTrailingZeros().toPlainString()) }
    var disc by remember { mutableStateOf(initial.discount.stripTrailingZeros().toPlainString()) }

    val previewLine = InvoiceLineInput(
        name = name,
        description = desc,
        quantity = FinancialCalculator.parseDecimal(qty),
        unit = unit,
        unitPrice = FinancialCalculator.parseDecimal(price),
        discount = FinancialCalculator.parseDecimal(disc)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Detail Item Barang / Jasa") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Barang / Jasa") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Deskripsi / Spesifikasi (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qty,
                        onValueChange = { qty = it },
                        label = { Text("Kuantitas") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Satuan") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it },
                    label = { Text("Harga Satuan ($currencyCode)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = disc,
                    onValueChange = { disc = it },
                    label = { Text("Diskon Item ($currencyCode)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Subtotal Item: ${Formatters.formatMoney(previewLine.netSubtotal, currencyCode)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(previewLine.copy(id = initial.id))
                    }
                }
            ) { Text("Simpan Item") }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Batal") } }
    )
}
