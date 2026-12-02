package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.InvoiceEntity
import com.example.data.preferences.AppPreferences
import com.example.data.storage.ImageStorageHelper
import com.example.model.ElementAlignment
import com.example.model.FinancialCalculator
import com.example.model.Formatters
import com.example.model.InvoiceFontOption
import com.example.model.InvoiceLineInput
import com.example.model.InvoiceStatus
import com.example.model.InvoiceTotals
import com.example.model.TemplateStyle
import com.example.model.parseHexColor
import com.example.model.toComposeFontFamily
import java.math.BigDecimal

@Composable
fun InvoiceLivePreviewCard(
    invoice: InvoiceEntity,
    items: List<InvoiceLineInput>,
    totals: InvoiceTotals,
    preferences: AppPreferences,
    modifier: Modifier = Modifier
) {
    val template = runCatching { TemplateStyle.valueOf(invoice.templateStyle) }
        .getOrDefault(TemplateStyle.CORPORATE_BLUE)
    val accentColor = parseHexColor(invoice.accentColorHex, parseHexColor(template.defaultAccentHex))
    val headerBg = if (template.isDarkHeader) {
        parseHexColor(template.headerBgHex, accentColor)
    } else {
        Color(0xFFF8FAFC)
    }
    val fontOption = runCatching { InvoiceFontOption.valueOf(invoice.fontOption) }
        .getOrDefault(InvoiceFontOption.PLUS_JAKARTA)
    val fontFamily = fontOption.toComposeFontFamily()

    val logoBitmap = remember(invoice.logoPath, invoice.showLogo) {
        if (invoice.showLogo) ImageStorageHelper.loadBitmap(invoice.logoPath)?.asImageBitmap() else null
    }
    val stampBitmap = remember(invoice.stampPath, invoice.showStamp) {
        if (invoice.showStamp) ImageStorageHelper.loadBitmap(invoice.stampPath)?.asImageBitmap() else null
    }
    val signBitmap = remember(invoice.signaturePath, invoice.showSignature) {
        if (invoice.showSignature) ImageStorageHelper.loadBitmap(invoice.signaturePath)?.asImageBitmap() else null
    }

    val logoAlign = runCatching { ElementAlignment.valueOf(invoice.logoAlignment) }
        .getOrDefault(ElementAlignment.LEFT)
    val stampAlign = runCatching { ElementAlignment.valueOf(invoice.stampAlignment) }
        .getOrDefault(ElementAlignment.RIGHT)
    val signAlign = runCatching { ElementAlignment.valueOf(invoice.signatureAlignment) }
        .getOrDefault(ElementAlignment.RIGHT)
    val status = runCatching { InvoiceStatus.valueOf(invoice.status) }
        .getOrDefault(InvoiceStatus.UNPAID)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top Accent Line for Light Headers
            if (!template.isDarkHeader) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .background(accentColor)
                )
            }

            // Document Header Band
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg)
                    .padding(14.dp)
            ) {
                val hTitleColor = if (template.isDarkHeader) Color.White else Color(0xFF0F172A)
                val hSubColor = if (template.isDarkHeader) Color(0xFFDCE6F2) else Color(0xFF475569)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (logoBitmap != null && logoAlign == ElementAlignment.LEFT) {
                        Image(
                            bitmap = logoBitmap,
                            contentDescription = "Logo Perusahaan",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .height((36 * invoice.logoScale.coerceIn(0.6f, 1.8f)).dp)
                                .padding(end = 10.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = invoice.companyName.ifBlank { "Nama Perusahaan Anda" },
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = hTitleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (invoice.companyAddress.isNotBlank()) {
                            Text(
                                text = invoice.companyAddress,
                                fontFamily = fontFamily,
                                fontSize = 9.sp,
                                lineHeight = 12.sp,
                                color = hSubColor
                            )
                        }
                        val contacts = listOf(invoice.companyPhone, invoice.companyEmail, invoice.companyWebsite)
                            .filter { it.isNotBlank() }
                            .joinToString(" • ")
                        if (contacts.isNotBlank()) {
                            Text(
                                text = contacts,
                                fontFamily = fontFamily,
                                fontSize = 8.5.sp,
                                color = hSubColor
                            )
                        }
                    }

                    if (logoBitmap != null && logoAlign == ElementAlignment.RIGHT) {
                        Image(
                            bitmap = logoBitmap,
                            contentDescription = "Logo Perusahaan",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .height((36 * invoice.logoScale.coerceIn(0.6f, 1.8f)).dp)
                                .padding(start = 8.dp)
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = invoice.title.uppercase(),
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (template.isDarkHeader) Color.White else accentColor
                            )
                            Text(
                                text = "#${invoice.invoiceNumber}",
                                fontFamily = fontFamily,
                                fontSize = 9.sp,
                                color = hSubColor
                            )
                        }
                    }
                }

                if (logoBitmap != null && logoAlign == ElementAlignment.CENTER) {
                    Spacer(Modifier.height(6.dp))
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Image(
                            bitmap = logoBitmap,
                            contentDescription = "Logo Perusahaan",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height((34 * invoice.logoScale.coerceIn(0.6f, 1.8f)).dp)
                        )
                    }
                }
            }

            if (!template.isDarkHeader) {
                HorizontalDivider(color = accentColor, thickness = 1.dp)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Customer & Invoice Metadata
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TAGIHAN KEPADA:",
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.5.sp,
                            color = accentColor
                        )
                        Text(
                            text = invoice.customerName.ifBlank { "Pelanggan Umum" },
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color(0xFF0F172A)
                        )
                        if (invoice.customerCode.isNotBlank()) {
                            Text("ID: ${invoice.customerCode}", fontFamily = fontFamily, fontSize = 8.5.sp, color = Color(0xFF475569))
                        }
                        if (invoice.customerAddress.isNotBlank()) {
                            Text(invoice.customerAddress, fontFamily = fontFamily, fontSize = 8.5.sp, lineHeight = 11.sp, color = Color(0xFF475569))
                        }
                        val custContact = listOf(invoice.customerPhone, invoice.customerEmail).filter { it.isNotBlank() }.joinToString(" | ")
                        if (custContact.isNotBlank()) {
                            Text(custContact, fontFamily = fontFamily, fontSize = 8.5.sp, color = Color(0xFF475569))
                        }
                    }

                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        PreviewMetaLine("No.", invoice.invoiceNumber, fontFamily)
                        PreviewMetaLine("Terbit", Formatters.formatDate(invoice.issueDateMillis, preferences.dateFormatPattern), fontFamily)
                        PreviewMetaLine("Jatuh Tempo", Formatters.formatDate(invoice.dueDateMillis, preferences.dateFormatPattern), fontFamily)
                        if (invoice.transactionRef.isNotBlank()) {
                            PreviewMetaLine("Ref", invoice.transactionRef, fontFamily)
                        }
                        PreviewMetaLine("Status", status.label.uppercase(), fontFamily)
                        if (invoice.companyNpwp.isNotBlank()) {
                            PreviewMetaLine("NPWP", invoice.companyNpwp, fontFamily)
                        }
                    }
                }

                if (invoice.description.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFFF1F5F9))
                            .padding(8.dp)
                    ) {
                        Text(
                            text = invoice.description,
                            fontFamily = fontFamily,
                            fontSize = 9.sp,
                            color = Color(0xFF334155)
                        )
                    }
                }

                // Items Table Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(accentColor)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text("ITEM / JASA", fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, color = Color.White, modifier = Modifier.weight(2.2f))
                    Text("QTY", fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, color = Color.White, modifier = Modifier.weight(0.9f), textAlign = TextAlign.Center)
                    Text("HARGA", fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, color = Color.White, modifier = Modifier.weight(1.3f), textAlign = TextAlign.End)
                    Text("TOTAL", fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, color = Color.White, modifier = Modifier.weight(1.4f), textAlign = TextAlign.End)
                }

                // Items Rows
                items.forEachIndexed { idx, item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (idx % 2 == 1) Color(0xFFF8FAFC) else Color.White)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                            Column(modifier = Modifier.weight(2.2f)) {
                                Text(
                                    text = item.name.ifBlank { "Item #${idx + 1}" },
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 9.5.sp,
                                    color = Color(0xFF0F172A)
                                )
                                if (item.description.isNotBlank()) {
                                    Text(
                                        text = item.description,
                                        fontFamily = fontFamily,
                                        fontSize = 8.sp,
                                        color = Color(0xFF64748B)
                                    )
                                }
                            }
                            Text(
                                text = "${Formatters.formatQuantity(item.quantity)} ${item.unit}",
                                fontFamily = fontFamily,
                                fontSize = 8.5.sp,
                                color = Color(0xFF334155),
                                modifier = Modifier.weight(0.9f),
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = Formatters.formatMoney(item.unitPrice, invoice.currencyCode, preferences.numberLocaleMode),
                                fontFamily = fontFamily,
                                fontSize = 8.5.sp,
                                color = Color(0xFF334155),
                                modifier = Modifier.weight(1.3f),
                                textAlign = TextAlign.End
                            )
                            Text(
                                text = Formatters.formatMoney(item.netSubtotal, invoice.currencyCode, preferences.numberLocaleMode),
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 8.5.sp,
                                color = Color(0xFF0F172A),
                                modifier = Modifier.weight(1.4f),
                                textAlign = TextAlign.End
                            )
                        }
                        if (item.discount > BigDecimal.ZERO) {
                            Text(
                                text = "Diskon item: -${Formatters.formatMoney(item.discount, invoice.currencyCode, preferences.numberLocaleMode)}",
                                fontFamily = fontFamily,
                                fontSize = 7.5.sp,
                                color = Color(0xFF059669)
                            )
                        }
                    }
                    HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 0.5.dp)
                }

                // Totals Block
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    PreviewTotalRow("Subtotal", Formatters.formatMoney(totals.itemsGrossSubtotal, invoice.currencyCode, preferences.numberLocaleMode), fontFamily)
                    if (totals.totalDiscount > BigDecimal.ZERO) {
                        PreviewTotalRow("Total Diskon", "- ${Formatters.formatMoney(totals.totalDiscount, invoice.currencyCode, preferences.numberLocaleMode)}", fontFamily)
                    }
                    if (totals.taxAmount > BigDecimal.ZERO) {
                        PreviewTotalRow("Pajak", Formatters.formatMoney(totals.taxAmount, invoice.currencyCode, preferences.numberLocaleMode), fontFamily)
                    }
                    if (totals.additionalFee > BigDecimal.ZERO) {
                        PreviewTotalRow("Biaya Tambahan", Formatters.formatMoney(totals.additionalFee, invoice.currencyCode, preferences.numberLocaleMode), fontFamily)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(accentColor)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("GRAND TOTAL", fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Color.White)
                        Text(
                            Formatters.formatMoney(totals.grandTotal, invoice.currencyCode, preferences.numberLocaleMode),
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = Color.White
                        )
                    }

                    if (totals.downPayment > BigDecimal.ZERO) {
                        PreviewTotalRow("Uang Muka (DP)", Formatters.formatMoney(totals.downPayment, invoice.currencyCode, preferences.numberLocaleMode), fontFamily)
                    }
                    if (totals.paidAmount > BigDecimal.ZERO) {
                        PreviewTotalRow("Sudah Dibayar", Formatters.formatMoney(totals.paidAmount, invoice.currencyCode, preferences.numberLocaleMode), fontFamily)
                    }
                    if (totals.downPayment > BigDecimal.ZERO || totals.paidAmount > BigDecimal.ZERO) {
                        PreviewTotalRow(
                            "Sisa Pembayaran",
                            Formatters.formatMoney(totals.remainingBalance, invoice.currencyCode, preferences.numberLocaleMode),
                            fontFamily,
                            highlightColor = accentColor
                        )
                    }
                    if (invoice.showExchangeRate && !invoice.currencyCode.equals(invoice.baseCurrencyCode, ignoreCase = true)) {
                        val rate = FinancialCalculator.parseDecimal(invoice.exchangeRateToBase)
                        val converted = totals.grandTotal.multiply(rate)
                        Text(
                            text = "Kurs ${invoice.currencyCode}/${invoice.baseCurrencyCode}: ${invoice.exchangeRateToBase} (= ${Formatters.formatMoney(converted, invoice.baseCurrencyCode, preferences.numberLocaleMode)})",
                            fontFamily = fontFamily,
                            fontSize = 8.sp,
                            color = Color(0xFF475569)
                        )
                    }
                }

                // Bank Info
                if (invoice.showBankInfo && (invoice.bankName.isNotBlank() || invoice.bankAccountNumber.isNotBlank())) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFFF1F5F9))
                            .padding(8.dp)
                    ) {
                        Column {
                            Text("PEMBAYARAN KE REKENING:", fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 8.sp, color = accentColor)
                            Text(
                                text = "${invoice.bankName} • No. Rek: ${invoice.bankAccountNumber} (a.n. ${invoice.bankAccountHolder})",
                                fontFamily = fontFamily,
                                fontSize = 9.sp,
                                color = Color(0xFF0F172A)
                            )
                        }
                    }
                }

                if (invoice.showNotes && invoice.notes.isNotBlank()) {
                    Column {
                        Text("Catatan:", fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, color = Color(0xFF0F172A))
                        Text(invoice.notes, fontFamily = fontFamily, fontSize = 8.5.sp, color = Color(0xFF475569))
                    }
                }

                if (invoice.showTerms && invoice.terms.isNotBlank()) {
                    Column {
                        Text("Syarat & Ketentuan:", fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 8.5.sp, color = Color(0xFF0F172A))
                        Text(invoice.terms, fontFamily = fontFamily, fontSize = 8.5.sp, color = Color(0xFF475569))
                    }
                }

                // Structured Signature & Stamp Template
                if (invoice.showSignature || invoice.showStamp) {
                    val boxAlign = when (signAlign) {
                        ElementAlignment.LEFT -> Alignment.Start
                        ElementAlignment.CENTER -> Alignment.CenterHorizontally
                        ElementAlignment.RIGHT -> Alignment.End
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = boxAlign
                    ) {
                        Column(
                            modifier = Modifier.width(160.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Text("Hormat kami,", fontFamily = fontFamily, fontSize = 8.5.sp, color = Color(0xFF475569))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .border(
                                        width = if (signBitmap == null && stampBitmap == null) 0.6.dp else 0.dp,
                                        color = if (signBitmap == null && stampBitmap == null) Color(0xFFCBD5E1) else Color.Transparent,
                                        shape = RoundedCornerShape(4.dp)
                                    ),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (stampBitmap != null) {
                                    val stampBoxAlign = when (stampAlign) {
                                        ElementAlignment.LEFT -> Alignment.CenterStart
                                        ElementAlignment.CENTER -> Alignment.Center
                                        ElementAlignment.RIGHT -> Alignment.CenterEnd
                                    }
                                    Image(
                                        bitmap = stampBitmap,
                                        contentDescription = "Stempel Perusahaan",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .align(stampBoxAlign)
                                            .size((46 * invoice.stampScale.coerceIn(0.6f, 1.6f)).dp)
                                            .rotate(invoice.stampRotation)
                                            .alpha(0.82f)
                                    )
                                }
                                if (signBitmap != null) {
                                    Image(
                                        bitmap = signBitmap,
                                        contentDescription = "Tanda Tangan",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .height(44.dp)
                                            .fillMaxWidth()
                                    )
                                } else if (stampBitmap == null) {
                                    Text(
                                        text = "[Area Tanda Tangan]",
                                        fontFamily = fontFamily,
                                        fontSize = 8.sp,
                                        color = Color(0xFF94A3B8),
                                        modifier = Modifier.align(Alignment.Center)
                                    )
                                }
                            }
                            HorizontalDivider(color = Color(0xFF64748B), thickness = 0.8.dp)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = invoice.signerName.ifBlank { "[Nama Penanggung Jawab]" },
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = invoice.signerTitle.ifBlank { "[Jabatan]" },
                                fontFamily = fontFamily,
                                fontSize = 8.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                    }
                }

                // Footer
                if (invoice.footerText.isNotBlank()) {
                    HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 0.8.dp)
                    Text(
                        text = invoice.footerText,
                        fontFamily = fontFamily,
                        fontSize = 8.sp,
                        color = Color(0xFF64748B)
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewMetaLine(
    label: String,
    value: String,
    fontFamily: androidx.compose.ui.text.font.FontFamily
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = "$label:", fontFamily = fontFamily, fontSize = 8.sp, color = Color(0xFF64748B))
        Text(text = value, fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 8.5.sp, color = Color(0xFF0F172A))
    }
}

@Composable
private fun PreviewTotalRow(
    label: String,
    value: String,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    highlightColor: Color? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(0.72f),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontFamily = fontFamily,
            fontSize = 8.5.sp,
            color = highlightColor ?: Color(0xFF475569),
            fontWeight = if (highlightColor != null) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = value,
            fontFamily = fontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = highlightColor ?: Color(0xFF0F172A)
        )
    }
}
