package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.local.InvoiceWithDetails
import com.example.data.local.ReceiptEntity
import com.example.data.storage.ImageStorageHelper
import com.example.model.AdjustmentType
import com.example.model.ElementAlignment
import com.example.model.FinancialCalculator
import com.example.model.Formatters
import com.example.model.InvoiceFontOption
import com.example.model.InvoiceLineInput
import com.example.model.InvoiceStatus
import com.example.model.NumberLocaleMode
import com.example.model.PdfPaperSize
import com.example.model.TemplateStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal

object PdfGenerator {

    private fun resolveTypeface(context: Context, fontOption: InvoiceFontOption): Typeface {
        val resId = when (fontOption) {
            InvoiceFontOption.PLUS_JAKARTA -> R.font.plus_jakarta_sans
            InvoiceFontOption.INTER -> R.font.inter
            InvoiceFontOption.PLAYFAIR -> R.font.playfair_display
            InvoiceFontOption.JETBRAINS_MONO -> R.font.jetbrains_mono
        }
        return ResourcesCompat.getFont(context, resId) ?: Typeface.SANS_SERIF
    }

    private fun parseAndroidColor(hex: String, fallback: Int): Int {
        return try {
            Color.parseColor(if (hex.startsWith("#")) hex else "#$hex")
        } catch (_: Exception) {
            fallback
        }
    }

    suspend fun generateInvoicePdf(
        context: Context,
        details: InvoiceWithDetails,
        paperSize: PdfPaperSize,
        datePattern: String,
        localeMode: NumberLocaleMode
    ): File = withContext(Dispatchers.IO) {
        val inv = details.invoice
        val doc = PdfDocument()
        val pageWidth = paperSize.widthPt
        val pageHeight = paperSize.heightPt
        val isThermal = paperSize == PdfPaperSize.THERMAL_80
        val margin = if (isThermal) 12f else if (paperSize == PdfPaperSize.A5) 24f else 36f
        val contentWidth = pageWidth - margin * 2f
        val footerHeight = if (isThermal) 24f else 34f
        val maxContentY = pageHeight - margin - footerHeight

        val fontOption = runCatching { InvoiceFontOption.valueOf(inv.fontOption) }
            .getOrDefault(InvoiceFontOption.PLUS_JAKARTA)
        val baseTypeface = resolveTypeface(context, fontOption)
        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)
        val template = runCatching { TemplateStyle.valueOf(inv.templateStyle) }
            .getOrDefault(TemplateStyle.CORPORATE_BLUE)

        val accentColor = parseAndroidColor(inv.accentColorHex, Color.parseColor(template.defaultAccentHex))
        val headerBgColor = parseAndroidColor(template.headerBgHex, accentColor)

        val lineInputs = details.items.sortedBy { it.sortOrder }.map {
            InvoiceLineInput(
                id = it.id,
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
            discountType = runCatching { AdjustmentType.valueOf(inv.discountType) }.getOrDefault(AdjustmentType.PERCENT),
            discountValue = FinancialCalculator.parseDecimal(inv.discountValue),
            taxType = runCatching { AdjustmentType.valueOf(inv.taxType) }.getOrDefault(AdjustmentType.PERCENT),
            taxValue = FinancialCalculator.parseDecimal(inv.taxValue),
            additionalFee = FinancialCalculator.parseDecimal(inv.additionalFee),
            downPayment = FinancialCalculator.parseDecimal(inv.downPayment),
            paidAmount = FinancialCalculator.parseDecimal(inv.paidAmount)
        )

        val logoBitmap = if (inv.showLogo) ImageStorageHelper.loadBitmap(inv.logoPath) else null
        val stampBitmap = if (inv.showStamp) ImageStorageHelper.loadBitmap(inv.stampPath) else null
        val signBitmap = if (inv.showSignature) ImageStorageHelper.loadBitmap(inv.signaturePath) else null

        val scaleFactor = when (paperSize) {
            PdfPaperSize.A4 -> 1.0f
            PdfPaperSize.A5 -> 0.78f
            PdfPaperSize.THERMAL_80 -> 0.62f
        }

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = baseTypeface
            color = Color.parseColor("#0F172A")
            textSize = 9.5f * scaleFactor
        }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = baseTypeface
            color = Color.parseColor("#475569")
            textSize = 8.5f * scaleFactor
        }
        val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface
            color = Color.parseColor("#0F172A")
            textSize = 9.5f * scaleFactor
        }

        var pageNum = 1
        var currentPage = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = currentPage.canvas

        fun drawFooter(c: Canvas, pageIndex: Int) {
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                strokeWidth = 0.8f
            }
            val fy = pageHeight - margin - 18f
            c.drawLine(margin, fy, pageWidth - margin, fy, linePaint)
            val fPaint = TextPaint(mutedPaint).apply { textSize = 7.5f * scaleFactor }
            val footerMsg = inv.footerText.ifBlank { inv.companyName }
            c.drawText(footerMsg.take(55), margin, fy + 12f, fPaint)
            val pageLabel = "Hal. $pageIndex"
            val labelW = fPaint.measureText(pageLabel)
            c.drawText(pageLabel, pageWidth - margin - labelW, fy + 12f, fPaint)
        }

        fun drawHeader(c: Canvas, continuation: Boolean): Float {
            if (isThermal) {
                var y = margin
                if (logoBitmap != null && !continuation) {
                    val h = 28f * inv.logoScale.coerceIn(0.6f, 1.5f)
                    val w = h * (logoBitmap.width.toFloat() / logoBitmap.height.coerceAtLeast(1))
                    val lx = margin + (contentWidth - w) / 2f
                    c.drawBitmap(logoBitmap, null, RectF(lx, y, lx + w, y + h), null)
                    y += h + 6f
                }
                val titleP = TextPaint(boldPaint).apply {
                    textSize = 11f
                    color = accentColor
                }
                val compText = inv.companyName.ifBlank { "RIZZ INVOICE PRO" }
                c.drawText(compText, margin, y + 10f, titleP)
                y += 14f
                if (!continuation && inv.companyAddress.isNotBlank()) {
                    y = drawStaticText(c, inv.companyAddress, margin, y, contentWidth, mutedPaint) + 2f
                }
                if (!continuation && inv.companyPhone.isNotBlank()) {
                    c.drawText("Tel: ${inv.companyPhone}", margin, y + 8f, mutedPaint)
                    y += 11f
                }
                val sep = Paint().apply { color = Color.parseColor("#94A3B8"); strokeWidth = 0.8f }
                c.drawLine(margin, y + 2f, pageWidth - margin, y + 2f, sep)
                y += 8f
                c.drawText("${inv.title} #${inv.invoiceNumber}", margin, y + 8f, boldPaint)
                y += 12f
                return y
            }

            // Standard A4 / A5 Template Header
            val bandHeight = if (continuation) 44f else 92f * scaleFactor
            val headerRect = RectF(0f, 0f, pageWidth.toFloat(), bandHeight)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (template.isDarkHeader) headerBgColor else Color.parseColor("#F8FAFC")
            }
            c.drawRect(headerRect, bgPaint)

            if (!template.isDarkHeader) {
                val accentBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
                c.drawRect(0f, 0f, pageWidth.toFloat(), 5f, accentBar)
                c.drawRect(0f, bandHeight - 1.5f, pageWidth.toFloat(), bandHeight, accentBar)
            }

            val headerTextColor = if (template.isDarkHeader) Color.WHITE else Color.parseColor("#0F172A")
            val headerSubColor = if (template.isDarkHeader) Color.parseColor("#DCE6F2") else Color.parseColor("#475569")
            val hTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = boldTypeface
                color = headerTextColor
                textSize = (if (continuation) 12f else 17f) * scaleFactor
            }
            val hSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = baseTypeface
                color = headerSubColor
                textSize = 8.5f * scaleFactor
            }

            if (continuation) {
                c.drawText("${inv.companyName} — ${inv.title}", margin, 26f, hTitlePaint)
                val rightStr = "#${inv.invoiceNumber}"
                c.drawText(rightStr, pageWidth - margin - hTitlePaint.measureText(rightStr), 26f, hTitlePaint)
                return bandHeight + 14f
            }

            val logoAlign = runCatching { ElementAlignment.valueOf(inv.logoAlignment) }
                .getOrDefault(ElementAlignment.LEFT)
            var leftTextX = margin
            if (logoBitmap != null) {
                val logoH = 44f * scaleFactor * inv.logoScale.coerceIn(0.6f, 1.8f)
                val aspect = logoBitmap.width.toFloat() / logoBitmap.height.coerceAtLeast(1)
                val logoW = (logoH * aspect).coerceAtMost(contentWidth * 0.32f)
                val finalH = logoW / aspect
                val logoX = when (logoAlign) {
                    ElementAlignment.LEFT -> margin
                    ElementAlignment.CENTER -> (pageWidth - logoW) / 2f
                    ElementAlignment.RIGHT -> pageWidth - margin - logoW
                }
                val logoY = (bandHeight - finalH) / 2f
                c.drawBitmap(logoBitmap, null, RectF(logoX, logoY, logoX + logoW, logoY + finalH), null)
                if (logoAlign == ElementAlignment.LEFT) {
                    leftTextX = margin + logoW + 12f
                }
            }

            val compName = inv.companyName.ifBlank { "Perusahaan Anda" }
            c.drawText(compName, leftTextX, 28f * scaleFactor, hTitlePaint)
            var subY = 36f * scaleFactor
            if (inv.companyAddress.isNotBlank()) {
                subY = drawStaticText(c, inv.companyAddress, leftTextX, subY, contentWidth * 0.55f, hSubPaint) + 2f
            }
            val contactLine = listOf(inv.companyPhone, inv.companyEmail, inv.companyWebsite)
                .filter { it.isNotBlank() }
                .joinToString("  •  ")
            if (contactLine.isNotBlank()) {
                drawStaticText(c, contactLine, leftTextX, subY, contentWidth * 0.58f, hSubPaint)
            }

            // Document Title on right (unless logo is on right)
            val docTitleX = if (logoBitmap != null && logoAlign == ElementAlignment.RIGHT) {
                margin
            } else {
                pageWidth - margin
            }
            val docLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = boldTypeface
                color = if (template.isDarkHeader) Color.WHITE else accentColor
                textSize = 16f * scaleFactor
            }
            val titleStr = inv.title.uppercase()
            val titleW = docLabelPaint.measureText(titleStr)
            val tx = if (logoBitmap != null && logoAlign == ElementAlignment.RIGHT) leftTextX else docTitleX - titleW
            if (logoAlign != ElementAlignment.RIGHT) {
                c.drawText(titleStr, tx, 34f * scaleFactor, docLabelPaint)
                val numStr = "#${inv.invoiceNumber}"
                val numW = hSubPaint.measureText(numStr)
                c.drawText(numStr, docTitleX - numW, 50f * scaleFactor, hSubPaint)
            }

            return bandHeight + 16f
        }

        fun ensureSpace(neededHeight: Float, currentY: Float, drawTableHeaderAfterBreak: Boolean = false): Float {
            if (currentY + neededHeight <= maxContentY) return currentY
            drawFooter(canvas, pageNum)
            doc.finishPage(currentPage)
            pageNum++
            currentPage = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = currentPage.canvas
            var newY = drawHeader(canvas, continuation = true)
            if (drawTableHeaderAfterBreak) {
                newY = drawItemsTableHeader(canvas, margin, contentWidth, newY, accentColor, boldTypeface, scaleFactor, isThermal)
            }
            return newY
        }

        var y = drawHeader(canvas, continuation = false)

        // Meta & Customer Section
        val statusEnum = runCatching { InvoiceStatus.valueOf(inv.status) }.getOrDefault(InvoiceStatus.UNPAID)
        val metaLeftX = margin
        val metaRightX = margin + contentWidth * (if (isThermal) 0f else 0.54f)

        val startMetaY = y
        val sectionLabelPaint = TextPaint(boldPaint).apply {
            color = accentColor
            textSize = 8.5f * scaleFactor
        }
        canvas.drawText("TAGIHAN KEPADA:", metaLeftX, y + 8f, sectionLabelPaint)
        var leftY = y + 14f
        val custName = inv.customerName.ifBlank { "Pelanggan Umum" }
        leftY = drawStaticText(canvas, custName, metaLeftX, leftY, contentWidth * (if (isThermal) 1f else 0.50f), boldPaint) + 2f
        if (inv.customerCode.isNotBlank()) {
            leftY = drawStaticText(canvas, "ID: ${inv.customerCode}", metaLeftX, leftY, contentWidth * 0.48f, mutedPaint) + 1f
        }
        if (inv.customerAddress.isNotBlank()) {
            leftY = drawStaticText(canvas, inv.customerAddress, metaLeftX, leftY, contentWidth * (if (isThermal) 1f else 0.48f), mutedPaint) + 1f
        }
        val custContact = listOf(inv.customerPhone, inv.customerEmail).filter { it.isNotBlank() }.joinToString(" | ")
        if (custContact.isNotBlank()) {
            leftY = drawStaticText(canvas, custContact, metaLeftX, leftY, contentWidth * (if (isThermal) 1f else 0.48f), mutedPaint) + 2f
        }

        var rightY = if (isThermal) leftY + 4f else startMetaY
        val metaWidth = if (isThermal) contentWidth else contentWidth * 0.46f
        val metaPairs = buildList {
            add("No. Dokumen" to inv.invoiceNumber)
            add("Tgl. Terbit" to Formatters.formatDate(inv.issueDateMillis, datePattern))
            add("Jatuh Tempo" to Formatters.formatDate(inv.dueDateMillis, datePattern))
            if (inv.transactionRef.isNotBlank()) add("Ref. Transaksi" to inv.transactionRef)
            add("Status" to statusEnum.label.uppercase())
            if (inv.companyNpwp.isNotBlank()) add("NPWP" to inv.companyNpwp)
        }
        metaPairs.forEach { (k, v) ->
            canvas.drawText(k, metaRightX, rightY + 9f, mutedPaint)
            val valW = boldPaint.measureText(v)
            canvas.drawText(v, metaRightX + metaWidth - valW, rightY + 9f, boldPaint)
            rightY += 13f * scaleFactor
        }

        y = maxOf(leftY, rightY) + 10f

        if (inv.description.isNotBlank()) {
            val descBoxH = measureStaticTextHeight(inv.description, contentWidth - 16f, textPaint) + 14f
            y = ensureSpace(descBoxH, y)
            val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5F9") }
            canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + descBoxH), 6f, 6f, boxPaint)
            drawStaticText(canvas, inv.description, margin + 8f, y + 6f, contentWidth - 16f, textPaint)
            y += descBoxH + 10f
        }

        // Items Table Header
        y = ensureSpace(32f, y)
        y = drawItemsTableHeader(canvas, margin, contentWidth, y, accentColor, boldTypeface, scaleFactor, isThermal)

        // Items Table Rows (Never split across pages)
        lineInputs.forEachIndexed { idx, item ->
            val itemText = buildString {
                append(item.name.ifBlank { "Item #${idx + 1}" })
                if (item.description.isNotBlank()) append("\n${item.description}")
            }
            val descColW = if (isThermal) contentWidth * 0.46f else contentWidth * 0.42f
            val rowTextH = measureStaticTextHeight(itemText, descColW - 8f, textPaint)
            val rowH = maxOf(rowTextH + 10f, 22f * scaleFactor)

            y = ensureSpace(rowH, y, drawTableHeaderAfterBreak = true)

            if (idx % 2 == 1) {
                val zebraPaint = Paint().apply { color = Color.parseColor("#F8FAFC") }
                canvas.drawRect(RectF(margin, y, pageWidth - margin, y + rowH), zebraPaint)
            }

            if (isThermal) {
                drawStaticText(canvas, itemText, margin + 2f, y + 4f, descColW - 4f, textPaint)
                val qtyStr = "${Formatters.formatQuantity(item.quantity)} ${item.unit}"
                canvas.drawText(qtyStr, margin + contentWidth * 0.47f, y + 12f, mutedPaint)
                val totalStr = Formatters.formatMoney(item.netSubtotal, inv.currencyCode, localeMode)
                canvas.drawText(totalStr, pageWidth - margin - boldPaint.measureText(totalStr), y + 12f, boldPaint)
            } else {
                val colNameX = margin + 6f
                val colQtyX = margin + contentWidth * 0.43f
                val colPriceX = margin + contentWidth * 0.56f
                val colDiscX = margin + contentWidth * 0.72f
                val colSubRightX = pageWidth - margin - 6f

                drawStaticText(canvas, itemText, colNameX, y + 5f, descColW - 8f, textPaint)
                val qtyStr = "${Formatters.formatQuantity(item.quantity)} ${item.unit}"
                canvas.drawText(qtyStr, colQtyX, y + 13f, textPaint)

                val priceStr = Formatters.formatMoney(item.unitPrice, inv.currencyCode, localeMode)
                canvas.drawText(priceStr, colPriceX, y + 13f, textPaint)

                val discStr = if (item.discount > BigDecimal.ZERO) {
                    Formatters.formatMoney(item.discount, inv.currencyCode, localeMode)
                } else "-"
                canvas.drawText(discStr, colDiscX, y + 13f, mutedPaint)

                val subStr = Formatters.formatMoney(item.netSubtotal, inv.currencyCode, localeMode)
                canvas.drawText(subStr, colSubRightX - boldPaint.measureText(subStr), y + 13f, boldPaint)
            }

            val rowBorder = Paint().apply { color = Color.parseColor("#E2E8F0"); strokeWidth = 0.6f }
            canvas.drawLine(margin, y + rowH, pageWidth - margin, y + rowH, rowBorder)
            y += rowH
        }

        y += 12f

        // Totals Summary Box
        val summaryRows = buildList {
            add("Subtotal" to Formatters.formatMoney(totals.itemsGrossSubtotal, inv.currencyCode, localeMode))
            if (totals.totalDiscount > BigDecimal.ZERO) {
                add("Total Diskon" to "- ${Formatters.formatMoney(totals.totalDiscount, inv.currencyCode, localeMode)}")
            }
            if (totals.taxAmount > BigDecimal.ZERO) {
                add("Pajak" to Formatters.formatMoney(totals.taxAmount, inv.currencyCode, localeMode))
            }
            if (totals.additionalFee > BigDecimal.ZERO) {
                add("Biaya Tambahan" to Formatters.formatMoney(totals.additionalFee, inv.currencyCode, localeMode))
            }
        }
        val summaryHeight = (summaryRows.size * 15f + 48f) * scaleFactor
        y = ensureSpace(summaryHeight, y)

        val sumStartX = if (isThermal) margin else margin + contentWidth * 0.50f
        val sumWidth = if (isThermal) contentWidth else contentWidth * 0.50f
        summaryRows.forEach { (label, value) ->
            canvas.drawText(label, sumStartX, y + 10f, mutedPaint)
            canvas.drawText(value, sumStartX + sumWidth - boldPaint.measureText(value), y + 10f, boldPaint)
            y += 15f * scaleFactor
        }

        val grandBoxH = 26f * scaleFactor
        val grandBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawRoundRect(RectF(sumStartX, y + 2f, sumStartX + sumWidth, y + 2f + grandBoxH), 6f, 6f, grandBg)
        val grandLabelPaint = TextPaint(boldPaint).apply { color = Color.WHITE; textSize = 10.5f * scaleFactor }
        canvas.drawText("GRAND TOTAL", sumStartX + 8f, y + 2f + grandBoxH * 0.66f, grandLabelPaint)
        val grandStr = Formatters.formatMoney(totals.grandTotal, inv.currencyCode, localeMode)
        canvas.drawText(grandStr, sumStartX + sumWidth - 8f - grandLabelPaint.measureText(grandStr), y + 2f + grandBoxH * 0.66f, grandLabelPaint)
        y += grandBoxH + 8f

        if (totals.downPayment > BigDecimal.ZERO) {
            canvas.drawText("Uang Muka (DP)", sumStartX, y + 9f, mutedPaint)
            val dpStr = Formatters.formatMoney(totals.downPayment, inv.currencyCode, localeMode)
            canvas.drawText(dpStr, sumStartX + sumWidth - boldPaint.measureText(dpStr), y + 9f, boldPaint)
            y += 14f * scaleFactor
        }
        if (totals.paidAmount > BigDecimal.ZERO) {
            canvas.drawText("Sudah Dibayar", sumStartX, y + 9f, mutedPaint)
            val paidStr = Formatters.formatMoney(totals.paidAmount, inv.currencyCode, localeMode)
            canvas.drawText(paidStr, sumStartX + sumWidth - boldPaint.measureText(paidStr), y + 9f, boldPaint)
            y += 14f * scaleFactor
        }
        if (totals.downPayment > BigDecimal.ZERO || totals.paidAmount > BigDecimal.ZERO) {
            val remPaint = TextPaint(boldPaint).apply { color = accentColor }
            canvas.drawText("Sisa Pembayaran", sumStartX, y + 10f, remPaint)
            val remStr = Formatters.formatMoney(totals.remainingBalance, inv.currencyCode, localeMode)
            canvas.drawText(remStr, sumStartX + sumWidth - remPaint.measureText(remStr), y + 10f, remPaint)
            y += 16f * scaleFactor
        }

        if (inv.showExchangeRate && !inv.currencyCode.equals(inv.baseCurrencyCode, ignoreCase = true)) {
            val fxRate = FinancialCalculator.parseDecimal(inv.exchangeRateToBase)
            val converted = totals.grandTotal.multiply(fxRate)
            val fxInfo = "Kurs (${inv.currencyCode} -> ${inv.baseCurrencyCode}): ${inv.exchangeRateToBase} | Setara ${Formatters.formatMoney(converted, inv.baseCurrencyCode, localeMode)}"
            y = drawStaticText(canvas, fxInfo, sumStartX, y + 2f, sumWidth, mutedPaint) + 6f
        }

        // Bank Info, Notes & Terms
        if (inv.showBankInfo && (inv.bankName.isNotBlank() || inv.bankAccountNumber.isNotBlank())) {
            val bankBlock = "Pembayaran ke: ${inv.bankName} — No. Rek: ${inv.bankAccountNumber} (a.n. ${inv.bankAccountHolder})"
            val bh = measureStaticTextHeight(bankBlock, contentWidth - 16f, textPaint) + 18f
            y = ensureSpace(bh, y)
            val bankBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5F9") }
            canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + bh), 6f, 6f, bankBg)
            canvas.drawText("INFORMASI REKENING PEMBAYARAN", margin + 8f, y + 12f, sectionLabelPaint)
            drawStaticText(canvas, bankBlock, margin + 8f, y + 17f, contentWidth - 16f, textPaint)
            y += bh + 8f
        }

        if (inv.showNotes && inv.notes.isNotBlank()) {
            val nh = measureStaticTextHeight(inv.notes, contentWidth, mutedPaint) + 16f
            y = ensureSpace(nh, y)
            canvas.drawText("Catatan:", margin, y + 9f, boldPaint)
            y = drawStaticText(canvas, inv.notes, margin, y + 13f, contentWidth, mutedPaint) + 6f
        }

        if (inv.showTerms && inv.terms.isNotBlank()) {
            val th = measureStaticTextHeight(inv.terms, contentWidth, mutedPaint) + 16f
            y = ensureSpace(th, y)
            canvas.drawText("Syarat & Ketentuan:", margin, y + 9f, boldPaint)
            y = drawStaticText(canvas, inv.terms, margin, y + 13f, contentWidth, mutedPaint) + 10f
        }

        // Signature & Stamp Block (Structured Professional Template)
        if (inv.showSignature || inv.showStamp) {
            val sigBlockH = 98f * scaleFactor
            y = ensureSpace(sigBlockH, y)
            val sigAlign = runCatching { ElementAlignment.valueOf(inv.signatureAlignment) }
                .getOrDefault(ElementAlignment.RIGHT)
            val sigBoxW = if (isThermal) contentWidth else 170f * scaleFactor
            val sigX = when (sigAlign) {
                ElementAlignment.LEFT -> margin
                ElementAlignment.CENTER -> (pageWidth - sigBoxW) / 2f
                ElementAlignment.RIGHT -> pageWidth - margin - sigBoxW
            }

            canvas.drawText("Hormat kami,", sigX, y + 10f, mutedPaint)
            val areaTop = y + 16f
            val areaH = 48f * scaleFactor

            if (stampBitmap != null) {
                val stH = 46f * scaleFactor * inv.stampScale.coerceIn(0.6f, 1.6f)
                val stW = stH * (stampBitmap.width.toFloat() / stampBitmap.height.coerceAtLeast(1))
                val stAlign = runCatching { ElementAlignment.valueOf(inv.stampAlignment) }
                    .getOrDefault(sigAlign)
                val stX = when (stAlign) {
                    ElementAlignment.LEFT -> sigX
                    ElementAlignment.CENTER -> sigX + (sigBoxW - stW) / 2f
                    ElementAlignment.RIGHT -> sigX + sigBoxW - stW
                }
                canvas.save()
                val cx = stX + stW / 2f
                val cy = areaTop + areaH / 2f
                canvas.rotate(inv.stampRotation, cx, cy)
                val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = 210 }
                canvas.drawBitmap(stampBitmap, null, RectF(stX, areaTop, stX + stW, areaTop + stH), stampPaint)
                canvas.restore()
            }

            if (signBitmap != null) {
                val sgH = 42f * scaleFactor
                val sgW = (sgH * (signBitmap.width.toFloat() / signBitmap.height.coerceAtLeast(1)))
                    .coerceAtMost(sigBoxW)
                canvas.drawBitmap(signBitmap, null, RectF(sigX, areaTop + 4f, sigX + sgW, areaTop + 4f + sgH), null)
            }

            val lineY = areaTop + areaH + 4f
            val sigLinePaint = Paint().apply { color = Color.parseColor("#64748B"); strokeWidth = 0.8f }
            canvas.drawLine(sigX, lineY, sigX + sigBoxW, lineY, sigLinePaint)
            val signerDisplay = inv.signerName.ifBlank { "Penanggung Jawab" }
            canvas.drawText(signerDisplay, sigX, lineY + 12f, boldPaint)
            if (inv.signerTitle.isNotBlank()) {
                canvas.drawText(inv.signerTitle, sigX, lineY + 23f, mutedPaint)
            }
        }

        drawFooter(canvas, pageNum)
        doc.finishPage(currentPage)

        val outDir = File(context.cacheDir, "pdfs").apply { if (!exists()) mkdirs() }
        val safeNum = inv.invoiceNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val outFile = File(outDir, "Invoice_${safeNum}_${paperSize.name}.pdf")
        FileOutputStream(outFile).use { fos ->
            doc.writeTo(fos)
        }
        doc.close()
        logoBitmap?.recycle()
        stampBitmap?.recycle()
        signBitmap?.recycle()
        outFile
    }

    private fun drawItemsTableHeader(
        canvas: Canvas,
        margin: Float,
        contentWidth: Float,
        y: Float,
        accentColor: Int,
        boldTypeface: Typeface,
        scaleFactor: Float,
        isThermal: Boolean
    ): Float {
        val h = 22f * scaleFactor
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawRoundRect(RectF(margin, y, margin + contentWidth, y + h), 4f, 4f, bg)
        val thPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface
            color = Color.WHITE
            textSize = 8.5f * scaleFactor
        }
        val textY = y + h * 0.66f
        if (isThermal) {
            canvas.drawText("ITEM", margin + 4f, textY, thPaint)
            canvas.drawText("QTY", margin + contentWidth * 0.47f, textY, thPaint)
            val totalHdr = "TOTAL"
            canvas.drawText(totalHdr, margin + contentWidth - 4f - thPaint.measureText(totalHdr), textY, thPaint)
        } else {
            canvas.drawText("DESKRIPSI ITEM / JASA", margin + 6f, textY, thPaint)
            canvas.drawText("QTY", margin + contentWidth * 0.43f, textY, thPaint)
            canvas.drawText("HARGA", margin + contentWidth * 0.56f, textY, thPaint)
            canvas.drawText("DISKON", margin + contentWidth * 0.72f, textY, thPaint)
            val subHdr = "SUBTOTAL"
            canvas.drawText(subHdr, margin + contentWidth - 6f - thPaint.measureText(subHdr), textY, thPaint)
        }
        return y + h + 2f
    }

    suspend fun generateReceiptPdf(
        context: Context,
        receipt: ReceiptEntity,
        datePattern: String,
        localeMode: NumberLocaleMode
    ): File = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 420 // A5 Landscape official voucher format
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val canvas = page.canvas

        val baseTypeface = resolveTypeface(context, InvoiceFontOption.PLUS_JAKARTA)
        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)
        val margin = 28f
        val contentWidth = pageWidth - margin * 2f

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0C2947")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(RectF(margin, margin, pageWidth - margin, pageHeight - margin), 10f, 10f, borderPaint)

        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0C2947") }
        canvas.drawRoundRect(RectF(margin, margin, pageWidth - margin, margin + 56f), 10f, 10f, headerBg)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface; color = Color.WHITE; textSize = 16f
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = baseTypeface; color = Color.parseColor("#DCE6F2"); textSize = 9f
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = baseTypeface; color = Color.parseColor("#0F172A"); textSize = 10f
        }
        val boldBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface; color = Color.parseColor("#0F172A"); textSize = 10f
        }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = baseTypeface; color = Color.parseColor("#475569"); textSize = 9f
        }

        val logo = ImageStorageHelper.loadBitmap(receipt.logoPath)
        var hx = margin + 14f
        if (logo != null) {
            val lh = 34f
            val lw = lh * (logo.width.toFloat() / logo.height.coerceAtLeast(1))
            canvas.drawBitmap(logo, null, RectF(hx, margin + 11f, hx + lw, margin + 11f + lh), null)
            hx += lw + 10f
        }
        canvas.drawText(receipt.companyName.ifBlank { "RIZZ INVOICE PRO" }, hx, margin + 26f, titlePaint)
        canvas.drawText(
            listOf(receipt.companyAddress, receipt.companyPhone).filter { it.isNotBlank() }.joinToString(" • "),
            hx,
            margin + 42f,
            subPaint
        )

        val kwTitle = "KWITANSI PEMBAYARAN"
        canvas.drawText(kwTitle, pageWidth - margin - 14f - titlePaint.measureText(kwTitle), margin + 26f, titlePaint)
        val noStr = "No: ${receipt.receiptNumber}"
        canvas.drawText(noStr, pageWidth - margin - 14f - subPaint.measureText(noStr), margin + 42f, subPaint)

        var y = margin + 74f
        val leftX = margin + 16f
        val valX = margin + 148f
        val valW = contentWidth - 164f

        fun drawRow(label: String, value: String, bold: Boolean = false) {
            canvas.drawText(label, leftX, y + 10f, labelPaint)
            y = drawStaticText(canvas, value, valX, y, valW, if (bold) boldBodyPaint else bodyPaint) + 8f
        }

        drawRow("Telah Diterima Dari", receipt.payerName, bold = true)
        drawRow("Uang Sejumlah", receipt.terbilangText, bold = true)
        drawRow("Untuk Pembayaran", receipt.paymentFor)
        drawRow("Metode & Tanggal", "${receipt.paymentMethod} • ${Formatters.formatDate(receipt.paymentDateMillis, datePattern)}")

        // Nominal Pill
        val amtVal = FinancialCalculator.parseDecimal(receipt.amount)
        val amtStr = Formatters.formatMoney(amtVal, receipt.currencyCode, localeMode)
        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E7EDF5") }
        val pillRect = RectF(leftX, y + 4f, leftX + 220f, y + 42f)
        canvas.drawRoundRect(pillRect, 8f, 8f, pillBg)
        val amtPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface; color = Color.parseColor("#0C2947"); textSize = 15f
        }
        canvas.drawText(amtStr, leftX + 12f, y + 28f, amtPaint)

        // Signature + Stamp on Right
        val sigX = pageWidth - margin - 175f
        val sigY = y - 6f
        canvas.drawText("Penerima,", sigX, sigY + 10f, labelPaint)

        val stamp = ImageStorageHelper.loadBitmap(receipt.stampPath)
        if (stamp != null) {
            val stH = 44f
            val stW = stH * (stamp.width.toFloat() / stamp.height.coerceAtLeast(1))
            val stPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = 200 }
            canvas.save()
            canvas.rotate(-10f, sigX + stW / 2f, sigY + 34f)
            canvas.drawBitmap(stamp, null, RectF(sigX, sigY + 12f, sigX + stW, sigY + 12f + stH), stPaint)
            canvas.restore()
            stamp.recycle()
        }
        val sign = ImageStorageHelper.loadBitmap(receipt.signaturePath)
        if (sign != null) {
            val sgH = 38f
            val sgW = (sgH * (sign.width.toFloat() / sign.height.coerceAtLeast(1))).coerceAtMost(140f)
            canvas.drawBitmap(sign, null, RectF(sigX + 10f, sigY + 14f, sigX + 10f + sgW, sigY + 14f + sgH), null)
            sign.recycle()
        }
        val lineP = Paint().apply { color = Color.parseColor("#64748B"); strokeWidth = 0.8f }
        canvas.drawLine(sigX, sigY + 58f, sigX + 150f, sigY + 58f, lineP)
        canvas.drawText(receipt.receiverName.ifBlank { receipt.signerName.ifBlank { "Bendahara" } }, sigX, sigY + 70f, boldBodyPaint)
        if (receipt.signerTitle.isNotBlank()) {
            canvas.drawText(receipt.signerTitle, sigX, sigY + 81f, labelPaint)
        }

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "pdfs").apply { if (!exists()) mkdirs() }
        val safeNo = receipt.receiptNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val outFile = File(outDir, "Kwitansi_${safeNo}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        logo?.recycle()
        outFile
    }

    private fun measureStaticTextHeight(text: String, width: Float, paint: TextPaint): Float {
        if (text.isBlank()) return 0f
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(10))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .build()
        return layout.height.toFloat()
    }

    private fun drawStaticText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Float,
        paint: TextPaint
    ): Float {
        if (text.isBlank()) return y
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(10))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return y + layout.height.toFloat()
    }
}
