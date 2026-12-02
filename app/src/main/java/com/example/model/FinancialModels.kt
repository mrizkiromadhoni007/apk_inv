package com.example.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.example.ui.theme.InterFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.PlusJakartaSansFamily
import java.math.BigDecimal
import java.math.RoundingMode

enum class ThemeMode(val label: String) {
    SYSTEM("Ikuti Sistem"),
    LIGHT("Mode Terang"),
    DARK("Mode Gelap")
}

enum class DocumentType(val label: String, val defaultTitle: String, val defaultPrefix: String) {
    CORPORATE_INVOICE("Invoice Perusahaan", "INVOICE", "INV"),
    TECHNICIAN_INVOICE("Invoice Jasa Teknisi", "INVOICE JASA TEKNISI", "TEK"),
    INTERNET_INSTALLATION("Invoice Pemasangan Internet", "INVOICE PEMASANGAN INTERNET", "NET"),
    NETWORK_HARDWARE("Invoice Perangkat Jaringan", "INVOICE PERANGKAT JARINGAN", "HRD"),
    GENERAL_PRODUCT_SERVICE("Invoice Produk & Layanan", "INVOICE", "INV"),
    QUOTATION("Penawaran Harga (Quotation)", "PENAWARAN HARGA", "QUO"),
    PURCHASE_ORDER("Purchase Order", "PURCHASE ORDER", "PO"),
    TRANSACTION_NOTE("Nota Transaksi", "NOTA TRANSAKSI", "NTA")
}

enum class InvoiceStatus(val label: String) {
    DRAFT("Draft"),
    SENT("Terkirim"),
    UNPAID("Belum Dibayar"),
    PARTIAL("Dibayar Sebagian"),
    PAID("Lunas"),
    OVERDUE("Terlambat"),
    CANCELLED("Dibatalkan")
}

enum class AdjustmentType(val label: String) {
    PERCENT("Persentase (%)"),
    FIXED("Nominal Tetap")
}

enum class TemplateStyle(
    val label: String,
    val defaultAccentHex: String,
    val headerBgHex: String,
    val isDarkHeader: Boolean
) {
    CORPORATE_BLUE("Corporate Blue", "#1565C0", "#0C2947", true),
    MINIMALIST_WHITE("Minimalist White", "#0F172A", "#FFFFFF", false),
    MODERN_BLACK("Modern Black", "#111827", "#111827", true),
    ELEGANT_NAVY("Elegant Navy", "#1E3A8A", "#0F294A", true),
    PROFESSIONAL_GREEN("Professional Green", "#047857", "#064E3B", true),
    CLASSIC_BUSINESS("Classic Business", "#7C2D12", "#FAF6F1", false)
}

enum class InvoiceFontOption(val label: String) {
    PLUS_JAKARTA("Plus Jakarta Sans"),
    INTER("Inter Corporate"),
    PLAYFAIR("Playfair Classic"),
    JETBRAINS_MONO("JetBrains Mono")
}

fun InvoiceFontOption.toComposeFontFamily(): FontFamily = when (this) {
    InvoiceFontOption.PLUS_JAKARTA -> PlusJakartaSansFamily
    InvoiceFontOption.INTER -> InterFamily
    InvoiceFontOption.PLAYFAIR -> PlayfairDisplayFamily
    InvoiceFontOption.JETBRAINS_MONO -> JetBrainsMonoFamily
}

enum class ElementAlignment(val label: String) {
    LEFT("Kiri"),
    CENTER("Tengah"),
    RIGHT("Kanan")
}

enum class ExchangeRateMode(val label: String) {
    MANUAL("Kurs Manual"),
    AUTO_API("Kurs Otomatis (Online)"),
    FIXED_ON_INVOICE("Kurs Tetap Invoice")
}

enum class NumberLocaleMode(val label: String) {
    INDONESIAN("Indonesia (1.000.000,00)"),
    INTERNATIONAL("Internasional (1,000,000.00)")
}

enum class PdfPaperSize(val label: String, val widthPt: Int, val heightPt: Int) {
    A4("A4 Standar (210 × 297 mm)", 595, 842),
    A5("A5 Ringkas (148 × 210 mm)", 420, 595),
    THERMAL_80("Thermal 80mm", 226, 842)
}

data class CurrencyDescriptor(
    val code: String,
    val name: String,
    val symbol: String,
    val defaultDecimalPlaces: Int = 2,
    val defaultRatePerUsd: Double = 1.0
)

object SupportedCurrencies {
    val presets = listOf(
        CurrencyDescriptor("IDR", "Rupiah Indonesia", "Rp", 0, 15850.0),
        CurrencyDescriptor("USD", "US Dollar", "$", 2, 1.0),
        CurrencyDescriptor("EUR", "Euro", "€", 2, 0.92),
        CurrencyDescriptor("MYR", "Ringgit Malaysia", "RM", 2, 4.45),
        CurrencyDescriptor("SGD", "Singapore Dollar", "S$", 2, 1.34),
        CurrencyDescriptor("JPY", "Japanese Yen", "¥", 0, 151.0),
        CurrencyDescriptor("GBP", "British Pound", "£", 2, 0.79),
        CurrencyDescriptor("SAR", "Saudi Riyal", "SAR", 2, 3.75),
        CurrencyDescriptor("AUD", "Australian Dollar", "A$", 2, 1.53),
        CurrencyDescriptor("CNY", "Chinese Yuan", "¥", 2, 7.24),
        CurrencyDescriptor("THB", "Thai Baht", "฿", 2, 34.5)
    )

    fun byCode(code: String): CurrencyDescriptor =
        presets.firstOrNull { it.code.equals(code, ignoreCase = true) }
            ?: CurrencyDescriptor(code.uppercase(), code.uppercase(), code.uppercase(), 2, 1.0)
}

data class InvoiceLineInput(
    val id: Long = 0L,
    val name: String,
    val description: String = "",
    val quantity: BigDecimal = BigDecimal.ONE,
    val unit: String = "Unit",
    val unitPrice: BigDecimal = BigDecimal.ZERO,
    val discount: BigDecimal = BigDecimal.ZERO
) {
    val grossSubtotal: BigDecimal
        get() = quantity.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP)

    val netSubtotal: BigDecimal
        get() = grossSubtotal.subtract(discount).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
}

data class InvoiceTotals(
    val itemsGrossSubtotal: BigDecimal,
    val itemDiscountTotal: BigDecimal,
    val subtotalAfterItemDiscount: BigDecimal,
    val invoiceDiscountAmount: BigDecimal,
    val totalDiscount: BigDecimal,
    val taxableBase: BigDecimal,
    val taxAmount: BigDecimal,
    val additionalFee: BigDecimal,
    val grandTotal: BigDecimal,
    val downPayment: BigDecimal,
    val paidAmount: BigDecimal,
    val remainingBalance: BigDecimal
)

object FinancialCalculator {
    private val HUNDRED = BigDecimal("100")

    fun compute(
        items: List<InvoiceLineInput>,
        discountType: AdjustmentType,
        discountValue: BigDecimal,
        taxType: AdjustmentType,
        taxValue: BigDecimal,
        additionalFee: BigDecimal,
        downPayment: BigDecimal,
        paidAmount: BigDecimal
    ): InvoiceTotals {
        val gross = items.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.grossSubtotal) }
            .setScale(2, RoundingMode.HALF_UP)
        val itemDisc = items.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.discount) }
            .setScale(2, RoundingMode.HALF_UP)
        val afterItemDisc = gross.subtract(itemDisc).max(BigDecimal.ZERO)
            .setScale(2, RoundingMode.HALF_UP)

        val invoiceDisc = when (discountType) {
            AdjustmentType.PERCENT -> afterItemDisc.multiply(discountValue.max(BigDecimal.ZERO))
                .divide(HUNDRED, 2, RoundingMode.HALF_UP)
            AdjustmentType.FIXED -> discountValue.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        }.min(afterItemDisc)

        val totalDisc = itemDisc.add(invoiceDisc).setScale(2, RoundingMode.HALF_UP)
        val taxable = afterItemDisc.subtract(invoiceDisc).max(BigDecimal.ZERO)
            .setScale(2, RoundingMode.HALF_UP)

        val taxAmt = when (taxType) {
            AdjustmentType.PERCENT -> taxable.multiply(taxValue.max(BigDecimal.ZERO))
                .divide(HUNDRED, 2, RoundingMode.HALF_UP)
            AdjustmentType.FIXED -> taxValue.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        }

        val addFee = additionalFee.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        val grand = taxable.add(taxAmt).add(addFee).max(BigDecimal.ZERO)
            .setScale(2, RoundingMode.HALF_UP)

        val dp = downPayment.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        val paid = paidAmount.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        val remaining = grand.subtract(dp).subtract(paid).max(BigDecimal.ZERO)
            .setScale(2, RoundingMode.HALF_UP)

        return InvoiceTotals(
            itemsGrossSubtotal = gross,
            itemDiscountTotal = itemDisc,
            subtotalAfterItemDiscount = afterItemDisc,
            invoiceDiscountAmount = invoiceDisc,
            totalDiscount = totalDisc,
            taxableBase = taxable,
            taxAmount = taxAmt,
            additionalFee = addFee,
            grandTotal = grand,
            downPayment = dp,
            paidAmount = paid,
            remainingBalance = remaining
        )
    }

    fun parseDecimal(raw: String): BigDecimal {
        val cleaned = raw.trim().replace(",", ".")
        return cleaned.toBigDecimalOrNull() ?: BigDecimal.ZERO
    }
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF1565C0)): Color {
    return try {
        val clean = hex.removePrefix("#")
        val value = clean.toLong(16)
        when (clean.length) {
            6 -> Color((0xFF000000L or value).toInt())
            8 -> Color(value.toInt())
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}
