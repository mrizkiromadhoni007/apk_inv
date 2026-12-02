package com.example.engine

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.CompanyProfileEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.ExchangeRateEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceItemEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.ReceiptEntity
import com.example.data.local.SignatureEntity
import com.example.data.preferences.PreferencesRepository
import com.example.data.storage.ImageStorageHelper
import com.example.model.ExchangeRateMode
import com.example.model.NumberLocaleMode
import com.example.model.TemplateStyle
import com.example.model.ThemeMode
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@JsonClass(generateAdapter = true)
data class BackupDataPayload(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val companyProfile: CompanyProfileBackup? = null,
    val signatures: List<SignatureBackup> = emptyList(),
    val customers: List<CustomerBackup> = emptyList(),
    val invoices: List<InvoiceBackup> = emptyList(),
    val receipts: List<ReceiptBackup> = emptyList(),
    val exchangeRates: List<ExchangeRateBackup> = emptyList(),
    val preferences: PreferencesBackup? = null
)

@JsonClass(generateAdapter = true)
data class CompanyProfileBackup(
    val companyName: String,
    val address: String,
    val phone: String,
    val email: String,
    val website: String,
    val npwp: String,
    val bankName: String,
    val accountNumber: String,
    val accountHolderName: String,
    val logoBase64: String?,
    val logoScale: Float,
    val logoAlignment: String,
    val stampBase64: String?,
    val stampScale: Float,
    val stampRotation: Float,
    val stampAlignment: String,
    val signerName: String,
    val signerTitle: String,
    val signatureAlignment: String,
    val signatureEnabled: Boolean,
    val defaultFooterText: String
)

@JsonClass(generateAdapter = true)
data class SignatureBackup(
    val id: Long,
    val label: String,
    val imageBase64: String?,
    val signerName: String,
    val signerTitle: String,
    val isTouchDrawn: Boolean,
    val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class CustomerBackup(
    val id: Long,
    val customerCode: String,
    val name: String,
    val address: String,
    val phone: String,
    val email: String,
    val notes: String,
    val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class InvoiceItemBackup(
    val sortOrder: Int,
    val name: String,
    val description: String,
    val quantity: String,
    val unit: String,
    val unitPrice: String,
    val discount: String
)

@JsonClass(generateAdapter = true)
data class PaymentBackup(
    val amount: String,
    val currencyCode: String,
    val paymentDateMillis: Long,
    val method: String,
    val notes: String,
    val receiptNumber: String,
    val receiverName: String,
    val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class InvoiceBackup(
    val id: Long,
    val invoiceNumber: String,
    val documentType: String,
    val status: String,
    val issueDateMillis: Long,
    val dueDateMillis: Long,
    val transactionRef: String,
    val title: String,
    val description: String,
    val notes: String,
    val terms: String,
    val companyName: String,
    val companyAddress: String,
    val companyPhone: String,
    val companyEmail: String,
    val companyWebsite: String,
    val companyNpwp: String,
    val bankName: String,
    val bankAccountNumber: String,
    val bankAccountHolder: String,
    val customerId: Long?,
    val customerCode: String,
    val customerName: String,
    val customerAddress: String,
    val customerPhone: String,
    val customerEmail: String,
    val customerNotes: String,
    val currencyCode: String,
    val baseCurrencyCode: String,
    val exchangeRateToBase: String,
    val exchangeRateMode: String,
    val showExchangeRate: Boolean,
    val discountType: String,
    val discountValue: String,
    val taxType: String,
    val taxValue: String,
    val additionalFee: String,
    val downPayment: String,
    val paidAmount: String,
    val grandTotal: String,
    val templateStyle: String,
    val accentColorHex: String,
    val fontOption: String,
    val logoScale: Float,
    val logoAlignment: String,
    val stampScale: Float,
    val stampRotation: Float,
    val stampAlignment: String,
    val signerName: String,
    val signerTitle: String,
    val signatureAlignment: String,
    val showLogo: Boolean,
    val showStamp: Boolean,
    val showSignature: Boolean,
    val showBankInfo: Boolean,
    val showNotes: Boolean,
    val showTerms: Boolean,
    val footerText: String,
    val createdAt: Long,
    val updatedAt: Long,
    val items: List<InvoiceItemBackup>,
    val payments: List<PaymentBackup>
)

@JsonClass(generateAdapter = true)
data class ReceiptBackup(
    val receiptNumber: String,
    val invoiceId: Long?,
    val payerName: String,
    val amount: String,
    val currencyCode: String,
    val terbilangText: String,
    val paymentFor: String,
    val paymentDateMillis: Long,
    val paymentMethod: String,
    val receiverName: String,
    val signerName: String,
    val signerTitle: String,
    val companyName: String,
    val companyAddress: String,
    val companyPhone: String,
    val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class ExchangeRateBackup(
    val currencyCode: String,
    val ratePerUsd: Double,
    val isManualOverride: Boolean,
    val updatedAt: Long
)

@JsonClass(generateAdapter = true)
data class PreferencesBackup(
    val invoicePrefix: String,
    val invoiceFormatPattern: String,
    val nextInvoiceSeq: Int,
    val receiptPrefix: String,
    val nextReceiptSeq: Int,
    val defaultCurrencyCode: String,
    val baseCurrencyCode: String,
    val exchangeRateMode: String,
    val dateFormatPattern: String,
    val numberLocaleMode: String,
    val defaultTaxPercent: Double,
    val defaultDiscountPercent: Double,
    val defaultTemplate: String,
    val themeMode: String
)

object BackupManager {
    private val moshi: Moshi by lazy {
        Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    }
    private val adapter by lazy { moshi.adapter(BackupDataPayload::class.java).indent("  ") }

    suspend fun createJsonBackup(
        context: Context,
        db: AppDatabase,
        prefsRepo: PreferencesRepository
    ): String = withContext(Dispatchers.IO) {
        val profile = db.companyProfileDao().getProfileOnce()
        val sigs = db.signatureDao().getAllOnce()
        val customers = db.customerDao().getAllOnce()
        val invoices = db.invoiceDao().getAllWithDetailsOnce()
        val receipts = db.receiptDao().getAllOnce()
        val rates = db.exchangeRateDao().getAllOnce()
        val prefs = prefsRepo.getSnapshot()

        val payload = BackupDataPayload(
            companyProfile = profile?.let {
                CompanyProfileBackup(
                    companyName = it.companyName,
                    address = it.address,
                    phone = it.phone,
                    email = it.email,
                    website = it.website,
                    npwp = it.npwp,
                    bankName = it.bankName,
                    accountNumber = it.accountNumber,
                    accountHolderName = it.accountHolderName,
                    logoBase64 = ImageStorageHelper.encodeFileToBase64(it.logoPath),
                    logoScale = it.logoScale,
                    logoAlignment = it.logoAlignment,
                    stampBase64 = ImageStorageHelper.encodeFileToBase64(it.stampPath),
                    stampScale = it.stampScale,
                    stampRotation = it.stampRotation,
                    stampAlignment = it.stampAlignment,
                    signerName = it.signerName,
                    signerTitle = it.signerTitle,
                    signatureAlignment = it.signatureAlignment,
                    signatureEnabled = it.signatureEnabled,
                    defaultFooterText = it.defaultFooterText
                )
            },
            signatures = sigs.map {
                SignatureBackup(
                    id = it.id,
                    label = it.label,
                    imageBase64 = ImageStorageHelper.encodeFileToBase64(it.imagePath),
                    signerName = it.signerName,
                    signerTitle = it.signerTitle,
                    isTouchDrawn = it.isTouchDrawn,
                    createdAt = it.createdAt
                )
            },
            customers = customers.map {
                CustomerBackup(
                    id = it.id,
                    customerCode = it.customerCode,
                    name = it.name,
                    address = it.address,
                    phone = it.phone,
                    email = it.email,
                    notes = it.notes,
                    createdAt = it.createdAt
                )
            },
            invoices = invoices.map { d ->
                val inv = d.invoice
                InvoiceBackup(
                    id = inv.id,
                    invoiceNumber = inv.invoiceNumber,
                    documentType = inv.documentType,
                    status = inv.status,
                    issueDateMillis = inv.issueDateMillis,
                    dueDateMillis = inv.dueDateMillis,
                    transactionRef = inv.transactionRef,
                    title = inv.title,
                    description = inv.description,
                    notes = inv.notes,
                    terms = inv.terms,
                    companyName = inv.companyName,
                    companyAddress = inv.companyAddress,
                    companyPhone = inv.companyPhone,
                    companyEmail = inv.companyEmail,
                    companyWebsite = inv.companyWebsite,
                    companyNpwp = inv.companyNpwp,
                    bankName = inv.bankName,
                    bankAccountNumber = inv.bankAccountNumber,
                    bankAccountHolder = inv.bankAccountHolder,
                    customerId = inv.customerId,
                    customerCode = inv.customerCode,
                    customerName = inv.customerName,
                    customerAddress = inv.customerAddress,
                    customerPhone = inv.customerPhone,
                    customerEmail = inv.customerEmail,
                    customerNotes = inv.customerNotes,
                    currencyCode = inv.currencyCode,
                    baseCurrencyCode = inv.baseCurrencyCode,
                    exchangeRateToBase = inv.exchangeRateToBase,
                    exchangeRateMode = inv.exchangeRateMode,
                    showExchangeRate = inv.showExchangeRate,
                    discountType = inv.discountType,
                    discountValue = inv.discountValue,
                    taxType = inv.taxType,
                    taxValue = inv.taxValue,
                    additionalFee = inv.additionalFee,
                    downPayment = inv.downPayment,
                    paidAmount = inv.paidAmount,
                    grandTotal = inv.grandTotal,
                    templateStyle = inv.templateStyle,
                    accentColorHex = inv.accentColorHex,
                    fontOption = inv.fontOption,
                    logoScale = inv.logoScale,
                    logoAlignment = inv.logoAlignment,
                    stampScale = inv.stampScale,
                    stampRotation = inv.stampRotation,
                    stampAlignment = inv.stampAlignment,
                    signerName = inv.signerName,
                    signerTitle = inv.signerTitle,
                    signatureAlignment = inv.signatureAlignment,
                    showLogo = inv.showLogo,
                    showStamp = inv.showStamp,
                    showSignature = inv.showSignature,
                    showBankInfo = inv.showBankInfo,
                    showNotes = inv.showNotes,
                    showTerms = inv.showTerms,
                    footerText = inv.footerText,
                    createdAt = inv.createdAt,
                    updatedAt = inv.updatedAt,
                    items = d.items.map {
                        InvoiceItemBackup(it.sortOrder, it.name, it.description, it.quantity, it.unit, it.unitPrice, it.discount)
                    },
                    payments = d.payments.map {
                        PaymentBackup(it.amount, it.currencyCode, it.paymentDateMillis, it.method, it.notes, it.receiptNumber, it.receiverName, it.createdAt)
                    }
                )
            },
            receipts = receipts.map {
                ReceiptBackup(
                    receiptNumber = it.receiptNumber,
                    invoiceId = it.invoiceId,
                    payerName = it.payerName,
                    amount = it.amount,
                    currencyCode = it.currencyCode,
                    terbilangText = it.terbilangText,
                    paymentFor = it.paymentFor,
                    paymentDateMillis = it.paymentDateMillis,
                    paymentMethod = it.paymentMethod,
                    receiverName = it.receiverName,
                    signerName = it.signerName,
                    signerTitle = it.signerTitle,
                    companyName = it.companyName,
                    companyAddress = it.companyAddress,
                    companyPhone = it.companyPhone,
                    createdAt = it.createdAt
                )
            },
            exchangeRates = rates.map {
                ExchangeRateBackup(it.currencyCode, it.ratePerUsd, it.isManualOverride, it.updatedAt)
            },
            preferences = PreferencesBackup(
                invoicePrefix = prefs.invoicePrefix,
                invoiceFormatPattern = prefs.invoiceFormatPattern,
                nextInvoiceSeq = prefs.nextInvoiceSeq,
                receiptPrefix = prefs.receiptPrefix,
                nextReceiptSeq = prefs.nextReceiptSeq,
                defaultCurrencyCode = prefs.defaultCurrencyCode,
                baseCurrencyCode = prefs.baseCurrencyCode,
                exchangeRateMode = prefs.exchangeRateMode.name,
                dateFormatPattern = prefs.dateFormatPattern,
                numberLocaleMode = prefs.numberLocaleMode.name,
                defaultTaxPercent = prefs.defaultTaxPercent,
                defaultDiscountPercent = prefs.defaultDiscountPercent,
                defaultTemplate = prefs.defaultTemplate.name,
                themeMode = prefs.themeMode.name
            )
        )
        adapter.toJson(payload)
    }

    suspend fun exportBackupToUri(
        context: Context,
        uri: Uri,
        db: AppDatabase,
        prefsRepo: PreferencesRepository
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val json = createJsonBackup(context, db, prefsRepo)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            } ?: return@withContext Result.failure(IllegalStateException("Gagal membuka tujuan file backup."))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importBackupFromUri(
        context: Context,
        uri: Uri,
        db: AppDatabase,
        prefsRepo: PreferencesRepository
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: return@withContext Result.failure(IllegalStateException("File backup kosong atau tidak terbaca."))
            val payload = adapter.fromJson(json)
                ?: return@withContext Result.failure(IllegalStateException("Format JSON backup tidak valid."))

            val restoredLogoPath = payload.companyProfile?.logoBase64?.let {
                ImageStorageHelper.decodeBase64ToFile(context, it, "logo")
            }
            val restoredStampPath = payload.companyProfile?.stampBase64?.let {
                ImageStorageHelper.decodeBase64ToFile(context, it, "stamp")
            }

            var firstSigPath: String? = null
            var firstSigId: Long? = null

            db.withTransaction {
                db.invoiceDao().deleteAllInvoices()
                db.customerDao().deleteAll()
                db.receiptDao().deleteAll()
                db.signatureDao().deleteAll()
                db.exchangeRateDao().deleteAll()

                payload.signatures.forEachIndexed { idx, s ->
                    val sigPath = s.imageBase64?.let { ImageStorageHelper.decodeBase64ToFile(context, it, "sig") }
                    if (sigPath != null) {
                        val newId = db.signatureDao().insert(
                            SignatureEntity(
                                label = s.label,
                                imagePath = sigPath,
                                signerName = s.signerName,
                                signerTitle = s.signerTitle,
                                isTouchDrawn = s.isTouchDrawn,
                                createdAt = s.createdAt
                            )
                        )
                        if (idx == 0) {
                            firstSigId = newId
                            firstSigPath = sigPath
                        }
                    }
                }

                payload.companyProfile?.let { cp ->
                    db.companyProfileDao().upsertProfile(
                        CompanyProfileEntity(
                            id = 1,
                            companyName = cp.companyName,
                            address = cp.address,
                            phone = cp.phone,
                            email = cp.email,
                            website = cp.website,
                            npwp = cp.npwp,
                            bankName = cp.bankName,
                            accountNumber = cp.accountNumber,
                            accountHolderName = cp.accountHolderName,
                            logoPath = restoredLogoPath,
                            logoScale = cp.logoScale,
                            logoAlignment = cp.logoAlignment,
                            stampPath = restoredStampPath,
                            stampScale = cp.stampScale,
                            stampRotation = cp.stampRotation,
                            stampAlignment = cp.stampAlignment,
                            activeSignatureId = firstSigId,
                            signerName = cp.signerName,
                            signerTitle = cp.signerTitle,
                            signatureAlignment = cp.signatureAlignment,
                            signatureEnabled = cp.signatureEnabled,
                            defaultFooterText = cp.defaultFooterText
                        )
                    )
                }

                payload.customers.forEach { c ->
                    db.customerDao().insert(
                        CustomerEntity(
                            id = c.id,
                            customerCode = c.customerCode,
                            name = c.name,
                            address = c.address,
                            phone = c.phone,
                            email = c.email,
                            notes = c.notes,
                            createdAt = c.createdAt
                        )
                    )
                }

                payload.invoices.forEach { inv ->
                    val newInvId = db.invoiceDao().insertInvoice(
                        InvoiceEntity(
                            id = 0,
                            invoiceNumber = inv.invoiceNumber,
                            documentType = inv.documentType,
                            status = inv.status,
                            issueDateMillis = inv.issueDateMillis,
                            dueDateMillis = inv.dueDateMillis,
                            transactionRef = inv.transactionRef,
                            title = inv.title,
                            description = inv.description,
                            notes = inv.notes,
                            terms = inv.terms,
                            companyName = inv.companyName,
                            companyAddress = inv.companyAddress,
                            companyPhone = inv.companyPhone,
                            companyEmail = inv.companyEmail,
                            companyWebsite = inv.companyWebsite,
                            companyNpwp = inv.companyNpwp,
                            bankName = inv.bankName,
                            bankAccountNumber = inv.bankAccountNumber,
                            bankAccountHolder = inv.bankAccountHolder,
                            customerId = inv.customerId,
                            customerCode = inv.customerCode,
                            customerName = inv.customerName,
                            customerAddress = inv.customerAddress,
                            customerPhone = inv.customerPhone,
                            customerEmail = inv.customerEmail,
                            customerNotes = inv.customerNotes,
                            currencyCode = inv.currencyCode,
                            baseCurrencyCode = inv.baseCurrencyCode,
                            exchangeRateToBase = inv.exchangeRateToBase,
                            exchangeRateMode = inv.exchangeRateMode,
                            showExchangeRate = inv.showExchangeRate,
                            discountType = inv.discountType,
                            discountValue = inv.discountValue,
                            taxType = inv.taxType,
                            taxValue = inv.taxValue,
                            additionalFee = inv.additionalFee,
                            downPayment = inv.downPayment,
                            paidAmount = inv.paidAmount,
                            grandTotal = inv.grandTotal,
                            templateStyle = inv.templateStyle,
                            accentColorHex = inv.accentColorHex,
                            fontOption = inv.fontOption,
                            logoPath = restoredLogoPath,
                            logoScale = inv.logoScale,
                            logoAlignment = inv.logoAlignment,
                            stampPath = restoredStampPath,
                            stampScale = inv.stampScale,
                            stampRotation = inv.stampRotation,
                            stampAlignment = inv.stampAlignment,
                            signaturePath = firstSigPath,
                            signerName = inv.signerName,
                            signerTitle = inv.signerTitle,
                            signatureAlignment = inv.signatureAlignment,
                            showLogo = inv.showLogo,
                            showStamp = inv.showStamp,
                            showSignature = inv.showSignature,
                            showBankInfo = inv.showBankInfo,
                            showNotes = inv.showNotes,
                            showTerms = inv.showTerms,
                            footerText = inv.footerText,
                            createdAt = inv.createdAt,
                            updatedAt = inv.updatedAt
                        )
                    )
                    db.invoiceDao().insertItems(
                        inv.items.map { item ->
                            InvoiceItemEntity(
                                invoiceId = newInvId,
                                sortOrder = item.sortOrder,
                                name = item.name,
                                description = item.description,
                                quantity = item.quantity,
                                unit = item.unit,
                                unitPrice = item.unitPrice,
                                discount = item.discount
                            )
                        }
                    )
                    db.invoiceDao().insertPayments(
                        inv.payments.map { p ->
                            PaymentEntity(
                                invoiceId = newInvId,
                                amount = p.amount,
                                currencyCode = p.currencyCode,
                                paymentDateMillis = p.paymentDateMillis,
                                method = p.method,
                                notes = p.notes,
                                receiptNumber = p.receiptNumber,
                                receiverName = p.receiverName,
                                createdAt = p.createdAt
                            )
                        }
                    )
                }

                payload.receipts.forEach { r ->
                    db.receiptDao().insert(
                        ReceiptEntity(
                            receiptNumber = r.receiptNumber,
                            invoiceId = r.invoiceId,
                            payerName = r.payerName,
                            amount = r.amount,
                            currencyCode = r.currencyCode,
                            terbilangText = r.terbilangText,
                            paymentFor = r.paymentFor,
                            paymentDateMillis = r.paymentDateMillis,
                            paymentMethod = r.paymentMethod,
                            receiverName = r.receiverName,
                            signerName = r.signerName,
                            signerTitle = r.signerTitle,
                            signaturePath = firstSigPath,
                            stampPath = restoredStampPath,
                            companyName = r.companyName,
                            companyAddress = r.companyAddress,
                            companyPhone = r.companyPhone,
                            logoPath = restoredLogoPath,
                            createdAt = r.createdAt
                        )
                    )
                }

                db.exchangeRateDao().upsertAll(
                    payload.exchangeRates.map {
                        ExchangeRateEntity(it.currencyCode, it.ratePerUsd, it.isManualOverride, it.updatedAt)
                    }
                )
            }

            payload.preferences?.let { p ->
                prefsRepo.updatePreferences {
                    it.copy(
                        invoicePrefix = p.invoicePrefix,
                        invoiceFormatPattern = p.invoiceFormatPattern,
                        nextInvoiceSeq = p.nextInvoiceSeq,
                        receiptPrefix = p.receiptPrefix,
                        nextReceiptSeq = p.nextReceiptSeq,
                        defaultCurrencyCode = p.defaultCurrencyCode,
                        baseCurrencyCode = p.baseCurrencyCode,
                        exchangeRateMode = runCatching { ExchangeRateMode.valueOf(p.exchangeRateMode) }.getOrDefault(ExchangeRateMode.MANUAL),
                        dateFormatPattern = p.dateFormatPattern,
                        numberLocaleMode = runCatching { NumberLocaleMode.valueOf(p.numberLocaleMode) }.getOrDefault(NumberLocaleMode.INDONESIAN),
                        defaultTaxPercent = p.defaultTaxPercent,
                        defaultDiscountPercent = p.defaultDiscountPercent,
                        defaultTemplate = runCatching { TemplateStyle.valueOf(p.defaultTemplate) }.getOrDefault(TemplateStyle.CORPORATE_BLUE),
                        themeMode = runCatching { ThemeMode.valueOf(p.themeMode) }.getOrDefault(ThemeMode.SYSTEM)
                    )
                }
            }

            Result.success(payload.invoices.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
