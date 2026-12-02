package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.local.AppDatabase
import com.example.data.local.CompanyProfileEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.ExchangeRateEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceItemEntity
import com.example.data.local.InvoiceWithDetails
import com.example.data.local.PaymentEntity
import com.example.data.local.ReceiptEntity
import com.example.data.local.SignatureEntity
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.PreferencesRepository
import com.example.data.remote.ExchangeRateClient
import com.example.model.AdjustmentType
import com.example.model.DocumentType
import com.example.model.FinancialCalculator
import com.example.model.InvoiceLineInput
import com.example.model.InvoiceStatus
import com.example.model.SupportedCurrencies
import com.example.model.TerbilangHelper
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar

class InvoiceRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val prefsRepo: PreferencesRepository
) {
    private val companyDao = db.companyProfileDao()
    private val signatureDao = db.signatureDao()
    private val customerDao = db.customerDao()
    private val invoiceDao = db.invoiceDao()
    private val receiptDao = db.receiptDao()
    private val rateDao = db.exchangeRateDao()

    val companyProfile: Flow<CompanyProfileEntity?> = companyDao.observeProfile()
    val signatures: Flow<List<SignatureEntity>> = signatureDao.observeAll()
    val customers: Flow<List<CustomerEntity>> = customerDao.observeAll()
    val invoices: Flow<List<InvoiceWithDetails>> = invoiceDao.observeAllWithDetails()
    val receipts: Flow<List<ReceiptEntity>> = receiptDao.observeAll()
    val exchangeRates: Flow<List<ExchangeRateEntity>> = rateDao.observeAll()
    val preferences: Flow<AppPreferences> = prefsRepo.preferencesFlow

    suspend fun ensureDefaultsInitialized() {
        if (companyDao.getProfileOnce() == null) {
            companyDao.upsertProfile(
                CompanyProfileEntity(
                    id = 1,
                    companyName = "PT Rizz Solusi Teknologi",
                    address = "Jl. Jenderal Sudirman Kav. 52, Jakarta Selatan",
                    phone = "+62 812-0000-0000",
                    email = "billing@rizzinvoice.co.id",
                    website = "www.rizzinvoice.co.id",
                    npwp = "",
                    bankName = "Bank BCA",
                    accountNumber = "1234567890",
                    accountHolderName = "PT Rizz Solusi Teknologi",
                    signerName = "Direktur Keuangan",
                    signerTitle = "Finance & Billing Manager"
                )
            )
        }
        val existingRates = rateDao.getAllOnce()
        if (existingRates.isEmpty()) {
            val defaults = SupportedCurrencies.presets.map {
                ExchangeRateEntity(
                    currencyCode = it.code,
                    ratePerUsd = it.defaultRatePerUsd,
                    isManualOverride = false
                )
            }
            rateDao.upsertAll(defaults)
        }
        refreshOverdueStatuses()
    }

    suspend fun refreshOverdueStatuses() {
        val now = System.currentTimeMillis()
        val all = invoiceDao.getAllWithDetailsOnce()
        all.forEach { details ->
            val inv = details.invoice
            if ((inv.status == InvoiceStatus.UNPAID.name ||
                        inv.status == InvoiceStatus.SENT.name ||
                        inv.status == InvoiceStatus.PARTIAL.name) &&
                inv.dueDateMillis < now - 86_400_000L
            ) {
                invoiceDao.updateStatus(inv.id, InvoiceStatus.OVERDUE.name, now)
            }
        }
    }

    suspend fun saveCompanyProfile(profile: CompanyProfileEntity) {
        companyDao.upsertProfile(profile.copy(id = 1))
    }

    suspend fun saveSignature(signature: SignatureEntity): Long = signatureDao.insert(signature)

    suspend fun deleteSignature(id: Long) = signatureDao.deleteById(id)

    suspend fun saveCustomer(customer: CustomerEntity): Long {
        val code = customer.customerCode.ifBlank {
            "CUST-${System.currentTimeMillis().toString().takeLast(5)}"
        }
        return customerDao.insert(customer.copy(customerCode = code))
    }

    suspend fun deleteCustomer(id: Long) = customerDao.deleteById(id)

    suspend fun generateNextInvoiceNumber(docType: DocumentType): String {
        val prefs = prefsRepo.getSnapshot()
        val seq = prefsRepo.incrementInvoiceSequence()
        return formatSequenceNumber(
            pattern = prefs.invoiceFormatPattern,
            prefix = if (docType == DocumentType.CORPORATE_INVOICE || docType == DocumentType.GENERAL_PRODUCT_SERVICE) {
                prefs.invoicePrefix
            } else {
                docType.defaultPrefix
            },
            seq = seq
        )
    }

    suspend fun previewNextInvoiceNumber(docType: DocumentType): String {
        val prefs = prefsRepo.getSnapshot()
        return formatSequenceNumber(
            pattern = prefs.invoiceFormatPattern,
            prefix = if (docType == DocumentType.CORPORATE_INVOICE || docType == DocumentType.GENERAL_PRODUCT_SERVICE) {
                prefs.invoicePrefix
            } else {
                docType.defaultPrefix
            },
            seq = prefs.nextInvoiceSeq
        )
    }

    suspend fun generateNextReceiptNumber(): String {
        val prefs = prefsRepo.getSnapshot()
        val seq = prefsRepo.incrementReceiptSequence()
        return formatSequenceNumber("{PREFIX}/{YEAR}{MONTH}/{SEQ}", prefs.receiptPrefix, seq)
    }

    private fun formatSequenceNumber(pattern: String, prefix: String, seq: Int): String {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR).toString()
        val month = (cal.get(Calendar.MONTH) + 1).toString().padStart(2, '0')
        val seqPadded = seq.toString().padStart(4, '0')
        return pattern
            .replace("{PREFIX}", prefix.ifBlank { "INV" })
            .replace("{YEAR}", year)
            .replace("{MONTH}", month)
            .replace("{SEQ}", seqPadded)
    }

    suspend fun saveInvoice(
        invoice: InvoiceEntity,
        items: List<InvoiceItemEntity>
    ): Long {
        val lineInputs = items.map {
            InvoiceLineInput(
                name = it.name,
                description = it.description,
                quantity = FinancialCalculator.parseDecimal(it.quantity),
                unit = it.unit,
                unitPrice = FinancialCalculator.parseDecimal(it.unitPrice),
                discount = FinancialCalculator.parseDecimal(it.discount)
            )
        }
        val totals = FinancialCalculator.compute(
            items = lineInputs,
            discountType = runCatching { AdjustmentType.valueOf(invoice.discountType) }.getOrDefault(AdjustmentType.PERCENT),
            discountValue = FinancialCalculator.parseDecimal(invoice.discountValue),
            taxType = runCatching { AdjustmentType.valueOf(invoice.taxType) }.getOrDefault(AdjustmentType.PERCENT),
            taxValue = FinancialCalculator.parseDecimal(invoice.taxValue),
            additionalFee = FinancialCalculator.parseDecimal(invoice.additionalFee),
            downPayment = FinancialCalculator.parseDecimal(invoice.downPayment),
            paidAmount = FinancialCalculator.parseDecimal(invoice.paidAmount)
        )
        val computedStatus = if (invoice.status == InvoiceStatus.DRAFT.name ||
            invoice.status == InvoiceStatus.CANCELLED.name
        ) {
            invoice.status
        } else if (totals.remainingBalance <= BigDecimal.ZERO && totals.grandTotal > BigDecimal.ZERO) {
            InvoiceStatus.PAID.name
        } else if (totals.paidAmount > BigDecimal.ZERO || totals.downPayment > BigDecimal.ZERO) {
            if (invoice.dueDateMillis < System.currentTimeMillis() - 86_400_000L) {
                InvoiceStatus.OVERDUE.name
            } else {
                InvoiceStatus.PARTIAL.name
            }
        } else {
            if (invoice.dueDateMillis < System.currentTimeMillis() - 86_400_000L) {
                InvoiceStatus.OVERDUE.name
            } else if (invoice.status == InvoiceStatus.SENT.name) {
                InvoiceStatus.SENT.name
            } else {
                InvoiceStatus.UNPAID.name
            }
        }

        val entityToSave = invoice.copy(
            grandTotal = totals.grandTotal.toPlainString(),
            status = computedStatus,
            updatedAt = System.currentTimeMillis()
        )
        return invoiceDao.saveInvoiceWithItems(entityToSave, items)
    }

    suspend fun getInvoiceById(id: Long): InvoiceWithDetails? = invoiceDao.getByIdWithDetails(id)

    fun observeInvoice(id: Long): Flow<InvoiceWithDetails?> = invoiceDao.observeByIdWithDetails(id)

    suspend fun duplicateInvoice(sourceId: Long): Long? {
        val source = invoiceDao.getByIdWithDetails(sourceId) ?: return null
        val docType = runCatching { DocumentType.valueOf(source.invoice.documentType) }
            .getOrDefault(DocumentType.CORPORATE_INVOICE)
        val newNumber = generateNextInvoiceNumber(docType)
        val now = System.currentTimeMillis()
        val copyEntity = source.invoice.copy(
            id = 0,
            invoiceNumber = newNumber,
            status = InvoiceStatus.DRAFT.name,
            issueDateMillis = now,
            dueDateMillis = now + 14L * 86_400_000L,
            paidAmount = "0",
            downPayment = "0",
            createdAt = now,
            updatedAt = now
        )
        val copyItems = source.items.map { it.copy(id = 0, invoiceId = 0) }
        return invoiceDao.saveInvoiceWithItems(copyEntity, copyItems)
    }

    suspend fun deleteInvoice(id: Long) = invoiceDao.deleteInvoiceById(id)

    suspend fun markInvoiceAsPaid(
        invoiceId: Long,
        paymentMethod: String = "Transfer Bank",
        receiverName: String = "",
        createReceipt: Boolean = true
    ): Long? {
        val details = invoiceDao.getByIdWithDetails(invoiceId) ?: return null
        val inv = details.invoice
        val grand = FinancialCalculator.parseDecimal(inv.grandTotal)
        val dp = FinancialCalculator.parseDecimal(inv.downPayment)
        val currentPaid = FinancialCalculator.parseDecimal(inv.paidAmount)
        val remaining = grand.subtract(dp).subtract(currentPaid).max(BigDecimal.ZERO)

        val newPaid = currentPaid.add(remaining).setScale(2, RoundingMode.HALF_UP)
        val now = System.currentTimeMillis()
        val receiptNo = if (createReceipt) generateNextReceiptNumber() else ""

        if (remaining > BigDecimal.ZERO) {
            invoiceDao.insertPayment(
                PaymentEntity(
                    invoiceId = invoiceId,
                    amount = remaining.toPlainString(),
                    currencyCode = inv.currencyCode,
                    paymentDateMillis = now,
                    method = paymentMethod,
                    notes = "Pelunasan ${inv.invoiceNumber}",
                    receiptNumber = receiptNo,
                    receiverName = receiverName.ifBlank { inv.signerName }
                )
            )
        }
        invoiceDao.updatePaymentStatus(
            invoiceId = invoiceId,
            status = InvoiceStatus.PAID.name,
            paidAmount = newPaid.toPlainString(),
            updatedAt = now
        )

        return if (createReceipt) {
            val amountForReceipt = if (remaining > BigDecimal.ZERO) remaining else grand
            receiptDao.insert(
                ReceiptEntity(
                    receiptNumber = receiptNo,
                    invoiceId = invoiceId,
                    payerName = inv.customerName.ifBlank { "Pelanggan" },
                    amount = amountForReceipt.toPlainString(),
                    currencyCode = inv.currencyCode,
                    terbilangText = TerbilangHelper.toTerbilang(amountForReceipt, inv.currencyCode),
                    paymentFor = "Pembayaran ${inv.title} (${inv.invoiceNumber})",
                    paymentDateMillis = now,
                    paymentMethod = paymentMethod,
                    receiverName = receiverName.ifBlank { inv.signerName.ifBlank { inv.companyName } },
                    signerName = inv.signerName,
                    signerTitle = inv.signerTitle,
                    signaturePath = inv.signaturePath,
                    stampPath = inv.stampPath,
                    companyName = inv.companyName,
                    companyAddress = inv.companyAddress,
                    companyPhone = inv.companyPhone,
                    logoPath = inv.logoPath
                )
            )
        } else null
    }

    suspend fun recordPartialOrFullPayment(
        invoiceId: Long,
        amount: BigDecimal,
        method: String,
        notes: String,
        receiverName: String,
        generateReceipt: Boolean
    ): Long? {
        val details = invoiceDao.getByIdWithDetails(invoiceId) ?: return null
        val inv = details.invoice
        val grand = FinancialCalculator.parseDecimal(inv.grandTotal)
        val dp = FinancialCalculator.parseDecimal(inv.downPayment)
        val currentPaid = FinancialCalculator.parseDecimal(inv.paidAmount)
        val newPaid = currentPaid.add(amount.max(BigDecimal.ZERO)).setScale(2, RoundingMode.HALF_UP)
        val remaining = grand.subtract(dp).subtract(newPaid).max(BigDecimal.ZERO)

        val newStatus = when {
            remaining <= BigDecimal.ZERO -> InvoiceStatus.PAID.name
            newPaid > BigDecimal.ZERO || dp > BigDecimal.ZERO -> InvoiceStatus.PARTIAL.name
            else -> inv.status
        }

        val now = System.currentTimeMillis()
        val receiptNo = if (generateReceipt) generateNextReceiptNumber() else ""

        invoiceDao.insertPayment(
            PaymentEntity(
                invoiceId = invoiceId,
                amount = amount.setScale(2, RoundingMode.HALF_UP).toPlainString(),
                currencyCode = inv.currencyCode,
                paymentDateMillis = now,
                method = method,
                notes = notes,
                receiptNumber = receiptNo,
                receiverName = receiverName.ifBlank { inv.signerName }
            )
        )
        invoiceDao.updatePaymentStatus(invoiceId, newStatus, newPaid.toPlainString(), now)

        return if (generateReceipt) {
            receiptDao.insert(
                ReceiptEntity(
                    receiptNumber = receiptNo,
                    invoiceId = invoiceId,
                    payerName = inv.customerName.ifBlank { "Pelanggan" },
                    amount = amount.setScale(2, RoundingMode.HALF_UP).toPlainString(),
                    currencyCode = inv.currencyCode,
                    terbilangText = TerbilangHelper.toTerbilang(amount, inv.currencyCode),
                    paymentFor = notes.ifBlank { "Pembayaran ${inv.invoiceNumber}" },
                    paymentDateMillis = now,
                    paymentMethod = method,
                    receiverName = receiverName.ifBlank { inv.signerName.ifBlank { inv.companyName } },
                    signerName = inv.signerName,
                    signerTitle = inv.signerTitle,
                    signaturePath = inv.signaturePath,
                    stampPath = inv.stampPath,
                    companyName = inv.companyName,
                    companyAddress = inv.companyAddress,
                    companyPhone = inv.companyPhone,
                    logoPath = inv.logoPath
                )
            )
        } else null
    }

    suspend fun updateInvoiceStatus(invoiceId: Long, status: InvoiceStatus) {
        invoiceDao.updateStatus(invoiceId, status.name, System.currentTimeMillis())
    }

    suspend fun saveReceipt(receipt: ReceiptEntity): Long {
        val number = receipt.receiptNumber.ifBlank { generateNextReceiptNumber() }
        val amt = FinancialCalculator.parseDecimal(receipt.amount)
        val terbilang = receipt.terbilangText.ifBlank {
            TerbilangHelper.toTerbilang(amt, receipt.currencyCode)
        }
        return receiptDao.insert(receipt.copy(receiptNumber = number, terbilangText = terbilang))
    }

    suspend fun deleteReceipt(id: Long) = receiptDao.deleteById(id)

    suspend fun saveManualExchangeRate(currencyCode: String, ratePerUsd: Double) {
        rateDao.upsert(
            ExchangeRateEntity(
                currencyCode = currencyCode.uppercase(),
                ratePerUsd = ratePerUsd,
                isManualOverride = true,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun computeRateToBase(
        fromCurrency: String,
        toBaseCurrency: String
    ): Double {
        if (fromCurrency.equals(toBaseCurrency, ignoreCase = true)) return 1.0
        val rates = rateDao.getAllOnce().associateBy { it.currencyCode.uppercase() }
        val fromPerUsd = rates[fromCurrency.uppercase()]?.ratePerUsd
            ?: SupportedCurrencies.byCode(fromCurrency).defaultRatePerUsd
        val basePerUsd = rates[toBaseCurrency.uppercase()]?.ratePerUsd
            ?: SupportedCurrencies.byCode(toBaseCurrency).defaultRatePerUsd
        if (fromPerUsd <= 0.0) return 1.0
        return basePerUsd / fromPerUsd
    }

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun syncExchangeRatesFromApi(): Result<Int> {
        if (!isNetworkAvailable()) {
            return Result.failure(IllegalStateException("Tidak ada koneksi internet. Menggunakan kurs tersimpan."))
        }
        return try {
            val response = ExchangeRateClient.api.getLatestUsdRates()
            val ratesMap = response.rates ?: return Result.failure(IllegalStateException("Respons kurs kosong."))
            val existing = rateDao.getAllOnce().associateBy { it.currencyCode.uppercase() }
            val now = System.currentTimeMillis()
            val updatedList = SupportedCurrencies.presets.mapNotNull { preset ->
                val apiRate = ratesMap[preset.code] ?: return@mapNotNull null
                val old = existing[preset.code]
                if (old?.isManualOverride == true) {
                    old
                } else {
                    ExchangeRateEntity(
                        currencyCode = preset.code,
                        ratePerUsd = apiRate,
                        isManualOverride = false,
                        updatedAt = now
                    )
                }
            }
            rateDao.upsertAll(updatedList)
            Result.success(updatedList.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        prefsRepo.updatePreferences(transform)
    }
}
