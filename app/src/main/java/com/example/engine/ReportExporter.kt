package com.example.engine

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import com.example.data.local.InvoiceWithDetails
import com.example.model.FinancialCalculator
import com.example.model.Formatters
import com.example.model.InvoiceStatus
import com.example.model.NumberLocaleMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal

object ReportExporter {

    suspend fun exportFinancialCsv(
        context: Context,
        invoices: List<InvoiceWithDetails>,
        datePattern: String
    ): File = withContext(Dispatchers.IO) {
        val outDir = File(context.cacheDir, "reports").apply { if (!exists()) mkdirs() }
        val file = File(outDir, "Laporan_Keuangan_RizzInvoice_${System.currentTimeMillis()}.csv")
        val sb = StringBuilder()
        sb.appendLine("No Invoice,Jenis Dokumen,Tanggal Terbit,Jatuh Tempo,Pelanggan,Status,Mata Uang,Grand Total,Sudah Dibayar,Sisa Piutang")
        invoices.forEach { details ->
            val inv = details.invoice
            val grand = FinancialCalculator.parseDecimal(inv.grandTotal)
            val dp = FinancialCalculator.parseDecimal(inv.downPayment)
            val paid = FinancialCalculator.parseDecimal(inv.paidAmount)
            val remaining = grand.subtract(dp).subtract(paid).max(BigDecimal.ZERO)
            val statusLabel = runCatching { InvoiceStatus.valueOf(inv.status).label }.getOrDefault(inv.status)
            sb.appendLine(
                listOf(
                    csvEscape(inv.invoiceNumber),
                    csvEscape(inv.title),
                    csvEscape(Formatters.formatDate(inv.issueDateMillis, datePattern)),
                    csvEscape(Formatters.formatDate(inv.dueDateMillis, datePattern)),
                    csvEscape(inv.customerName),
                    csvEscape(statusLabel),
                    csvEscape(inv.currencyCode),
                    grand.toPlainString(),
                    paid.add(dp).toPlainString(),
                    remaining.toPlainString()
                ).joinToString(",")
            )
        }
        file.writeText(sb.toString())
        file
    }

    suspend fun exportFinancialPdf(
        context: Context,
        title: String,
        periodLabel: String,
        totalPaid: BigDecimal,
        totalReceivable: BigDecimal,
        baseCurrency: String,
        invoices: List<InvoiceWithDetails>,
        datePattern: String,
        localeMode: NumberLocaleMode
    ): File = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        val headerBg = Paint().apply { color = Color.parseColor("#0C2947") }
        val titleP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 15f; typeface = Typeface.DEFAULT_BOLD
        }
        val subP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DCE6F2"); textSize = 9.5f
        }
        val bodyP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A"); textSize = 9f
        }
        val boldP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A"); textSize = 9f; typeface = Typeface.DEFAULT_BOLD
        }

        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 74f, headerBg)
        canvas.drawText(title, margin, 32f, titleP)
        canvas.drawText("Periode: $periodLabel", margin, 52f, subP)

        var y = 94f
        val kpiBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5F9") }
        canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 48f), 8f, 8f, kpiBg)
        canvas.drawText("Total Pendapatan ($baseCurrency)", margin + 12f, y + 18f, bodyP)
        canvas.drawText(Formatters.formatMoney(totalPaid, baseCurrency, localeMode), margin + 12f, y + 36f, boldP)
        canvas.drawText("Total Piutang ($baseCurrency)", margin + 270f, y + 18f, bodyP)
        canvas.drawText(Formatters.formatMoney(totalReceivable, baseCurrency, localeMode), margin + 270f, y + 36f, boldP)

        y += 66f
        val thBg = Paint().apply { color = Color.parseColor("#1565C0") }
        canvas.drawRect(margin, y, pageWidth - margin, y + 20f, thBg)
        val thP = TextPaint(boldP).apply { color = Color.WHITE }
        canvas.drawText("NO. INVOICE", margin + 6f, y + 14f, thP)
        canvas.drawText("PELANGGAN", margin + 120f, y + 14f, thP)
        canvas.drawText("TANGGAL", margin + 265f, y + 14f, thP)
        canvas.drawText("STATUS", margin + 355f, y + 14f, thP)
        canvas.drawText("TOTAL", margin + 440f, y + 14f, thP)
        y += 24f

        invoices.forEach { details ->
            if (y > pageHeight - margin - 30f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = margin
            }
            val inv = details.invoice
            val grand = FinancialCalculator.parseDecimal(inv.grandTotal)
            val statusLabel = runCatching { InvoiceStatus.valueOf(inv.status).label }.getOrDefault(inv.status)
            canvas.drawText(inv.invoiceNumber.take(18), margin + 6f, y + 12f, bodyP)
            canvas.drawText(inv.customerName.ifBlank { "Umum" }.take(22), margin + 120f, y + 12f, bodyP)
            canvas.drawText(Formatters.formatDate(inv.issueDateMillis, datePattern), margin + 265f, y + 12f, bodyP)
            canvas.drawText(statusLabel, margin + 355f, y + 12f, bodyP)
            canvas.drawText(Formatters.formatMoney(grand, inv.currencyCode, localeMode), margin + 440f, y + 12f, boldP)
            y += 18f
        }

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "reports").apply { if (!exists()) mkdirs() }
        val file = File(outDir, "Laporan_Keuangan_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    private fun csvEscape(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
