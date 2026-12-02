package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.RizzInvoiceApp
import com.example.data.local.CompanyProfileEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.ExchangeRateEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceItemEntity
import com.example.data.local.InvoiceWithDetails
import com.example.data.local.ReceiptEntity
import com.example.data.local.SignatureEntity
import com.example.data.preferences.AppPreferences
import com.example.data.storage.ImageSaveResult
import com.example.data.storage.ImageStorageHelper
import com.example.engine.BackupManager
import com.example.engine.PdfGenerator
import com.example.engine.PrintAndShareHelper
import com.example.engine.ReportExporter
import com.example.model.DocumentType
import com.example.model.FinancialCalculator
import com.example.model.InvoiceStatus
import com.example.model.PdfPaperSize
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class MonthlyChartPoint(
    val label: String,
    val amount: BigDecimal
)

data class DashboardSummary(
    val totalInvoices: Int = 0,
    val paidCount: Int = 0,
    val unpaidCount: Int = 0,
    val overdueCount: Int = 0,
    val totalRevenue: BigDecimal = BigDecimal.ZERO,
    val totalReceivable: BigDecimal = BigDecimal.ZERO,
    val baseCurrency: String = "IDR",
    val monthlyRevenue: List<MonthlyChartPoint> = emptyList(),
    val recentInvoices: List<InvoiceWithDetails> = emptyList()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as RizzInvoiceApp
    private val repo = app.invoiceRepository
    private val db = app.database
    private val prefsRepo = app.preferencesRepository

    val companyProfile: StateFlow<CompanyProfileEntity> = repo.companyProfile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CompanyProfileEntity())
        .let { flow ->
            MutableStateFlow(CompanyProfileEntity()).apply {
                viewModelScope.launch {
                    repo.companyProfile.collect { if (it != null) value = it }
                }
            }
        }

    val signatures: StateFlow<List<SignatureEntity>> = repo.signatures
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customers: StateFlow<List<CustomerEntity>> = repo.customers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val invoices: StateFlow<List<InvoiceWithDetails>> = repo.invoices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val receipts: StateFlow<List<ReceiptEntity>> = repo.receipts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exchangeRates: StateFlow<List<ExchangeRateEntity>> = repo.exchangeRates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<AppPreferences> = repo.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<String>()
    val events = _events.asSharedFlow()

    val dashboardSummary: StateFlow<DashboardSummary> = combine(invoices, preferences) { list, prefs ->
        buildDashboardSummary(list, prefs.baseCurrencyCode)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardSummary())

    private fun buildDashboardSummary(
        list: List<InvoiceWithDetails>,
        baseCurrency: String
    ): DashboardSummary {
        var paidCount = 0
        var unpaidCount = 0
        var overdueCount = 0
        var totalRevenue = BigDecimal.ZERO
        var totalReceivable = BigDecimal.ZERO

        list.forEach { d ->
            val inv = d.invoice
            val status = runCatching { InvoiceStatus.valueOf(inv.status) }.getOrDefault(InvoiceStatus.UNPAID)
            val rate = FinancialCalculator.parseDecimal(inv.exchangeRateToBase).let {
                if (it > BigDecimal.ZERO) it else BigDecimal.ONE
            }
            val grand = FinancialCalculator.parseDecimal(inv.grandTotal)
            val dp = FinancialCalculator.parseDecimal(inv.downPayment)
            val paid = FinancialCalculator.parseDecimal(inv.paidAmount)
            val totalCollected = dp.add(paid).min(grand)
            val remaining = grand.subtract(totalCollected).max(BigDecimal.ZERO)

            val multiplier = if (inv.currencyCode.equals(baseCurrency, ignoreCase = true)) {
                BigDecimal.ONE
            } else {
                rate
            }

            if (status != InvoiceStatus.CANCELLED && status != InvoiceStatus.DRAFT) {
                totalRevenue = totalRevenue.add(totalCollected.multiply(multiplier))
                totalReceivable = totalReceivable.add(remaining.multiply(multiplier))
            }

            when (status) {
                InvoiceStatus.PAID -> paidCount++
                InvoiceStatus.OVERDUE -> overdueCount++
                InvoiceStatus.UNPAID, InvoiceStatus.PARTIAL, InvoiceStatus.SENT -> unpaidCount++
                else -> {}
            }
        }

        // Last 6 months chart
        val cal = Calendar.getInstance()
        val monthFormat = SimpleDateFormat("MMM", Locale("id", "ID"))
        val monthPoints = (5 downTo 0).map { offset ->
            val c = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -offset) }
            val yr = c.get(Calendar.YEAR)
            val mo = c.get(Calendar.MONTH)
            val sum = list.fold(BigDecimal.ZERO) { acc, d ->
                val inv = d.invoice
                val invCal = Calendar.getInstance().apply { timeInMillis = inv.issueDateMillis }
                if (invCal.get(Calendar.YEAR) == yr && invCal.get(Calendar.MONTH) == mo &&
                    inv.status != InvoiceStatus.CANCELLED.name && inv.status != InvoiceStatus.DRAFT.name
                ) {
                    val rate = FinancialCalculator.parseDecimal(inv.exchangeRateToBase).let {
                        if (it > BigDecimal.ZERO) it else BigDecimal.ONE
                    }
                    val mult = if (inv.currencyCode.equals(baseCurrency, ignoreCase = true)) BigDecimal.ONE else rate
                    val collected = FinancialCalculator.parseDecimal(inv.downPayment)
                        .add(FinancialCalculator.parseDecimal(inv.paidAmount))
                    val target = if (inv.status == InvoiceStatus.PAID.name) {
                        FinancialCalculator.parseDecimal(inv.grandTotal)
                    } else collected
                    acc.add(target.multiply(mult))
                } else acc
            }
            MonthlyChartPoint(monthFormat.format(Date(c.timeInMillis)), sum)
        }

        return DashboardSummary(
            totalInvoices = list.size,
            paidCount = paidCount,
            unpaidCount = unpaidCount,
            overdueCount = overdueCount,
            totalRevenue = totalRevenue,
            totalReceivable = totalReceivable,
            baseCurrency = baseCurrency,
            monthlyRevenue = monthPoints,
            recentInvoices = list.take(5)
        )
    }

    fun emitMessage(msg: String) {
        viewModelScope.launch { _events.emit(msg) }
    }

    suspend fun getNextInvoiceNumber(docType: DocumentType): String =
        repo.previewNextInvoiceNumber(docType)

    suspend fun computeRateToBase(from: String, to: String): Double =
        repo.computeRateToBase(from, to)

    fun saveCompanyProfile(profile: CompanyProfileEntity) {
        viewModelScope.launch {
            repo.saveCompanyProfile(profile)
            _events.emit("Profil & identitas perusahaan tersimpan")
        }
    }

    fun uploadLogo(uri: Uri) {
        viewModelScope.launch {
            when (val res = ImageStorageHelper.saveImageFromUri(app, uri, "logo")) {
                is ImageSaveResult.Success -> {
                    val updated = companyProfile.value.copy(logoPath = res.path)
                    repo.saveCompanyProfile(updated)
                    _events.emit("Logo perusahaan berhasil diperbarui")
                }
                is ImageSaveResult.Error -> _events.emit(res.message)
            }
        }
    }

    fun uploadStamp(uri: Uri) {
        viewModelScope.launch {
            when (val res = ImageStorageHelper.saveImageFromUri(app, uri, "stamp")) {
                is ImageSaveResult.Success -> {
                    val updated = companyProfile.value.copy(stampPath = res.path)
                    repo.saveCompanyProfile(updated)
                    _events.emit("Stempel perusahaan berhasil diperbarui")
                }
                is ImageSaveResult.Error -> _events.emit(res.message)
            }
        }
    }

    fun uploadSignatureImage(uri: Uri, label: String, signerName: String, signerTitle: String) {
        viewModelScope.launch {
            when (val res = ImageStorageHelper.saveImageFromUri(app, uri, "sig")) {
                is ImageSaveResult.Success -> {
                    val sigId = repo.saveSignature(
                        SignatureEntity(
                            label = label.ifBlank { "Tanda Tangan" },
                            imagePath = res.path,
                            signerName = signerName,
                            signerTitle = signerTitle,
                            isTouchDrawn = false
                        )
                    )
                    repo.saveCompanyProfile(
                        companyProfile.value.copy(
                            activeSignatureId = sigId,
                            signerName = signerName.ifBlank { companyProfile.value.signerName },
                            signerTitle = signerTitle.ifBlank { companyProfile.value.signerTitle }
                        )
                    )
                    _events.emit("Tanda tangan berhasil diunggah")
                }
                is ImageSaveResult.Error -> _events.emit(res.message)
            }
        }
    }

    fun saveDrawnSignature(bitmap: Bitmap, label: String, signerName: String, signerTitle: String) {
        viewModelScope.launch {
            when (val res = ImageStorageHelper.saveBitmapAsPng(app, bitmap, "sig_draw")) {
                is ImageSaveResult.Success -> {
                    val sigId = repo.saveSignature(
                        SignatureEntity(
                            label = label.ifBlank { "Tanda Tangan Layar" },
                            imagePath = res.path,
                            signerName = signerName,
                            signerTitle = signerTitle,
                            isTouchDrawn = true
                        )
                    )
                    repo.saveCompanyProfile(
                        companyProfile.value.copy(
                            activeSignatureId = sigId,
                            signerName = signerName.ifBlank { companyProfile.value.signerName },
                            signerTitle = signerTitle.ifBlank { companyProfile.value.signerTitle }
                        )
                    )
                    _events.emit("Tanda tangan layar tersimpan")
                }
                is ImageSaveResult.Error -> _events.emit(res.message)
            }
        }
    }

    fun setActiveSignature(sig: SignatureEntity) {
        viewModelScope.launch {
            repo.saveCompanyProfile(
                companyProfile.value.copy(
                    activeSignatureId = sig.id,
                    signerName = sig.signerName.ifBlank { companyProfile.value.signerName },
                    signerTitle = sig.signerTitle.ifBlank { companyProfile.value.signerTitle }
                )
            )
            _events.emit("Tanda tangan aktif diganti ke ${sig.label}")
        }
    }

    fun deleteSignature(id: Long) {
        viewModelScope.launch {
            repo.deleteSignature(id)
            if (companyProfile.value.activeSignatureId == id) {
                repo.saveCompanyProfile(companyProfile.value.copy(activeSignatureId = null))
            }
            _events.emit("Tanda tangan dihapus")
        }
    }

    fun saveCustomer(customer: CustomerEntity, onDone: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repo.saveCustomer(customer)
            _events.emit("Data pelanggan tersimpan")
            onDone(id)
        }
    }

    fun deleteCustomer(id: Long) {
        viewModelScope.launch {
            repo.deleteCustomer(id)
            _events.emit("Pelanggan dihapus")
        }
    }

    suspend fun loadInvoice(id: Long): InvoiceWithDetails? = repo.getInvoiceById(id)

    fun saveInvoice(
        invoice: InvoiceEntity,
        items: List<InvoiceItemEntity>,
        consumeAutoSequence: Boolean,
        onSaved: (Long) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                if (consumeAutoSequence && invoice.id == 0L) {
                    val docType = runCatching { DocumentType.valueOf(invoice.documentType) }
                        .getOrDefault(DocumentType.CORPORATE_INVOICE)
                    repo.generateNextInvoiceNumber(docType)
                }
                val savedId = repo.saveInvoice(invoice, items)
                _events.emit("Invoice ${invoice.invoiceNumber} berhasil disimpan")
                onSaved(savedId)
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun duplicateInvoice(id: Long) {
        viewModelScope.launch {
            val newId = repo.duplicateInvoice(id)
            if (newId != null) {
                _events.emit("Invoice berhasil diduplikasi sebagai Draft")
            }
        }
    }

    fun deleteInvoice(id: Long) {
        viewModelScope.launch {
            repo.deleteInvoice(id)
            _events.emit("Invoice dihapus")
        }
    }

    fun markAsPaid(invoiceId: Long, method: String, receiverName: String, createReceipt: Boolean) {
        viewModelScope.launch {
            val receiptId = repo.markInvoiceAsPaid(invoiceId, method, receiverName, createReceipt)
            _events.emit(
                if (receiptId != null) "Invoice ditandai lunas & kwitansi otomatis dibuat"
                else "Invoice ditandai lunas"
            )
        }
    }

    fun recordPayment(
        invoiceId: Long,
        amount: BigDecimal,
        method: String,
        notes: String,
        receiverName: String,
        createReceipt: Boolean
    ) {
        viewModelScope.launch {
            repo.recordPartialOrFullPayment(invoiceId, amount, method, notes, receiverName, createReceipt)
            _events.emit("Pembayaran berhasil dicatat")
        }
    }

    fun updateInvoiceStatus(invoiceId: Long, status: InvoiceStatus) {
        viewModelScope.launch {
            repo.updateInvoiceStatus(invoiceId, status)
            _events.emit("Status diperbarui: ${status.label}")
        }
    }

    fun saveReceipt(receipt: ReceiptEntity, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repo.saveReceipt(receipt)
            _events.emit("Kwitansi berhasil disimpan")
            onSaved(id)
        }
    }

    fun deleteReceipt(id: Long) {
        viewModelScope.launch {
            repo.deleteReceipt(id)
            _events.emit("Kwitansi dihapus")
        }
    }

    fun exportAndActionInvoicePdf(
        details: InvoiceWithDetails,
        paperSize: PdfPaperSize,
        action: PdfAction
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val prefs = preferences.value
                val file = PdfGenerator.generateInvoicePdf(
                    context = app,
                    details = details,
                    paperSize = paperSize,
                    datePattern = prefs.dateFormatPattern,
                    localeMode = prefs.numberLocaleMode
                )
                performFileAction(file, "Invoice ${details.invoice.invoiceNumber}", action)
            } catch (e: Exception) {
                _events.emit("Gagal membuat PDF: ${e.message}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun exportAndActionReceiptPdf(receipt: ReceiptEntity, action: PdfAction) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val prefs = preferences.value
                val file = PdfGenerator.generateReceiptPdf(
                    context = app,
                    receipt = receipt,
                    datePattern = prefs.dateFormatPattern,
                    localeMode = prefs.numberLocaleMode
                )
                performFileAction(file, "Kwitansi ${receipt.receiptNumber}", action)
            } catch (e: Exception) {
                _events.emit("Gagal membuat PDF Kwitansi: ${e.message}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveInvoicePdfToSaf(details: InvoiceWithDetails, paperSize: PdfPaperSize, targetUri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val prefs = preferences.value
                val file = PdfGenerator.generateInvoicePdf(
                    context = app,
                    details = details,
                    paperSize = paperSize,
                    datePattern = prefs.dateFormatPattern,
                    localeMode = prefs.numberLocaleMode
                )
                app.contentResolver.openOutputStream(targetUri)?.use { out ->
                    file.inputStream().use { it.copyTo(out) }
                }
                _events.emit("PDF berhasil disimpan ke perangkat")
            } catch (e: Exception) {
                _events.emit("Gagal menyimpan PDF: ${e.message}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    private fun performFileAction(file: File, title: String, action: PdfAction) {
        when (action) {
            PdfAction.PREVIEW -> PrintAndShareHelper.openPdfPreview(app, file)
            PdfAction.SHARE_GENERAL -> PrintAndShareHelper.sharePdf(app, file, title, preferWhatsApp = false)
            PdfAction.SHARE_WHATSAPP -> PrintAndShareHelper.sharePdf(app, file, title, preferWhatsApp = true)
            PdfAction.PRINT -> { /* Handled from Activity context when needed */ }
        }
    }

    suspend fun generateInvoicePdfFile(details: InvoiceWithDetails, paperSize: PdfPaperSize): File {
        val prefs = preferences.value
        return PdfGenerator.generateInvoicePdf(
            context = app,
            details = details,
            paperSize = paperSize,
            datePattern = prefs.dateFormatPattern,
            localeMode = prefs.numberLocaleMode
        )
    }

    suspend fun generateReceiptPdfFile(receipt: ReceiptEntity): File {
        val prefs = preferences.value
        return PdfGenerator.generateReceiptPdf(
            context = app,
            receipt = receipt,
            datePattern = prefs.dateFormatPattern,
            localeMode = prefs.numberLocaleMode
        )
    }

    fun saveManualRate(code: String, ratePerUsd: Double) {
        viewModelScope.launch {
            repo.saveManualExchangeRate(code, ratePerUsd)
            _events.emit("Kurs $code diperbarui secara manual")
        }
    }

    fun syncOnlineRates() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.syncExchangeRatesFromApi()
            _isBusy.value = false
            res.onSuccess { count ->
                _events.emit("$count kurs mata uang berhasil disinkronkan online")
            }.onFailure { err ->
                _events.emit(err.message ?: "Gagal sinkronisasi kurs online")
            }
        }
    }

    fun exportReportCsv(filteredInvoices: List<InvoiceWithDetails>) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val file = ReportExporter.exportFinancialCsv(app, filteredInvoices, preferences.value.dateFormatPattern)
                PrintAndShareHelper.shareFile(app, file, "text/csv", "Laporan Keuangan CSV")
            } catch (e: Exception) {
                _events.emit("Gagal export CSV: ${e.message}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun exportReportPdf(
        periodLabel: String,
        totalPaid: BigDecimal,
        totalReceivable: BigDecimal,
        filteredInvoices: List<InvoiceWithDetails>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val prefs = preferences.value
                val file = ReportExporter.exportFinancialPdf(
                    context = app,
                    title = "LAPORAN KEUANGAN — RIZZ INVOICE PRO",
                    periodLabel = periodLabel,
                    totalPaid = totalPaid,
                    totalReceivable = totalReceivable,
                    baseCurrency = prefs.baseCurrencyCode,
                    invoices = filteredInvoices,
                    datePattern = prefs.dateFormatPattern,
                    localeMode = prefs.numberLocaleMode
                )
                PrintAndShareHelper.openPdfPreview(app, file)
            } catch (e: Exception) {
                _events.emit("Gagal export Laporan PDF: ${e.message}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = BackupManager.exportBackupToUri(app, uri, db, prefsRepo)
            _isBusy.value = false
            res.onSuccess { _events.emit("Backup JSON lengkap (termasuk logo/stempel/TTD) berhasil disimpan") }
                .onFailure { _events.emit("Gagal backup: ${it.message}") }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = BackupManager.importBackupFromUri(app, uri, db, prefsRepo)
            _isBusy.value = false
            res.onSuccess { count -> _events.emit("Restore berhasil! $count invoice & seluruh data dipulihkan") }
                .onFailure { _events.emit("Gagal restore: ${it.message}") }
        }
    }

    fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        viewModelScope.launch {
            repo.updatePreferences(transform)
        }
    }
}

enum class PdfAction {
    PREVIEW,
    SHARE_WHATSAPP,
    SHARE_GENERAL,
    PRINT
}
