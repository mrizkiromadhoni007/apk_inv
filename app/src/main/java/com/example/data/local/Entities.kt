package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "company_profile")
data class CompanyProfileEntity(
    @PrimaryKey val id: Int = 1,
    val companyName: String = "",
    val address: String = "",
    val phone: String = "",
    val email: String = "",
    val website: String = "",
    val npwp: String = "",
    val bankName: String = "",
    val accountNumber: String = "",
    val accountHolderName: String = "",
    val logoPath: String? = null,
    val logoScale: Float = 1.0f,
    val logoAlignment: String = "LEFT",
    val stampPath: String? = null,
    val stampScale: Float = 1.0f,
    val stampRotation: Float = -12f,
    val stampAlignment: String = "RIGHT",
    val activeSignatureId: Long? = null,
    val signerName: String = "",
    val signerTitle: String = "",
    val signatureAlignment: String = "RIGHT",
    val signatureEnabled: Boolean = true,
    val defaultFooterText: String = "Terima kasih atas kepercayaan dan kerja sama Anda."
)

@Entity(tableName = "signatures")
data class SignatureEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val imagePath: String,
    val signerName: String = "",
    val signerTitle: String = "",
    val isTouchDrawn: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerCode: String,
    val name: String,
    val address: String = "",
    val phone: String = "",
    val email: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "invoices")
data class InvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceNumber: String,
    val documentType: String,
    val status: String,
    val issueDateMillis: Long,
    val dueDateMillis: Long,
    val transactionRef: String = "",
    val title: String,
    val description: String = "",
    val notes: String = "",
    val terms: String = "",

    // Company Snapshot (immutable once invoice is created/edited directly)
    val companyName: String = "",
    val companyAddress: String = "",
    val companyPhone: String = "",
    val companyEmail: String = "",
    val companyWebsite: String = "",
    val companyNpwp: String = "",
    val bankName: String = "",
    val bankAccountNumber: String = "",
    val bankAccountHolder: String = "",

    // Customer Snapshot
    val customerId: Long? = null,
    val customerCode: String = "",
    val customerName: String = "",
    val customerAddress: String = "",
    val customerPhone: String = "",
    val customerEmail: String = "",
    val customerNotes: String = "",

    // Multi-currency & FX Snapshot
    val currencyCode: String = "IDR",
    val baseCurrencyCode: String = "IDR",
    val exchangeRateToBase: String = "1",
    val exchangeRateMode: String = "MANUAL",
    val showExchangeRate: Boolean = false,

    // Financial Adjustments (BigDecimal strings)
    val discountType: String = "PERCENT",
    val discountValue: String = "0",
    val taxType: String = "PERCENT",
    val taxValue: String = "0",
    val additionalFee: String = "0",
    val downPayment: String = "0",
    val paidAmount: String = "0",
    val grandTotal: String = "0",

    // Visual Template & Identity Snapshot
    val templateStyle: String = "CORPORATE_BLUE",
    val accentColorHex: String = "#1565C0",
    val fontOption: String = "PLUS_JAKARTA",
    val logoPath: String? = null,
    val logoScale: Float = 1.0f,
    val logoAlignment: String = "LEFT",
    val stampPath: String? = null,
    val stampScale: Float = 1.0f,
    val stampRotation: Float = -12f,
    val stampAlignment: String = "RIGHT",
    val signaturePath: String? = null,
    val signerName: String = "",
    val signerTitle: String = "",
    val signatureAlignment: String = "RIGHT",

    // Element visibility toggles
    val showLogo: Boolean = true,
    val showStamp: Boolean = true,
    val showSignature: Boolean = true,
    val showBankInfo: Boolean = true,
    val showNotes: Boolean = true,
    val showTerms: Boolean = true,
    val footerText: String = "Terima kasih atas kepercayaan Anda.",

    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "invoice_items",
    foreignKeys = [
        ForeignKey(
            entity = InvoiceEntity::class,
            parentColumns = ["id"],
            childColumns = ["invoiceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("invoiceId")]
)
data class InvoiceItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceId: Long,
    val sortOrder: Int = 0,
    val name: String,
    val description: String = "",
    val quantity: String = "1",
    val unit: String = "Unit",
    val unitPrice: String = "0",
    val discount: String = "0"
)

@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = InvoiceEntity::class,
            parentColumns = ["id"],
            childColumns = ["invoiceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("invoiceId")]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceId: Long,
    val amount: String,
    val currencyCode: String,
    val paymentDateMillis: Long,
    val method: String = "Transfer Bank",
    val notes: String = "",
    val receiptNumber: String = "",
    val receiverName: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "receipts")
data class ReceiptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val receiptNumber: String,
    val invoiceId: Long? = null,
    val payerName: String,
    val amount: String,
    val currencyCode: String = "IDR",
    val terbilangText: String,
    val paymentFor: String,
    val paymentDateMillis: Long,
    val paymentMethod: String = "Transfer Bank",
    val receiverName: String = "",
    val signerName: String = "",
    val signerTitle: String = "",
    val signaturePath: String? = null,
    val stampPath: String? = null,
    val companyName: String = "",
    val companyAddress: String = "",
    val companyPhone: String = "",
    val logoPath: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "exchange_rates")
data class ExchangeRateEntity(
    @PrimaryKey val currencyCode: String,
    val ratePerUsd: Double,
    val isManualOverride: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

data class InvoiceWithDetails(
    @Embedded val invoice: InvoiceEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "invoiceId"
    )
    val items: List<InvoiceItemEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "invoiceId"
    )
    val payments: List<PaymentEntity>
)
