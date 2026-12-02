package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.InvoiceWithDetails
import com.example.data.preferences.AppPreferences
import com.example.model.FinancialCalculator
import com.example.model.Formatters
import com.example.model.InvoiceStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CobaltSecondary
import com.example.ui.theme.EmeraldAccent
import java.math.BigDecimal
import java.util.Calendar

enum class ReportPeriod(val label: String) {
    DAILY("Harian"),
    WEEKLY("Mingguan"),
    MONTHLY("Bulanan"),
    YEARLY("Tahunan"),
    ALL("Semua")
}

@Composable
fun ReportsScreen(
    invoices: List<InvoiceWithDetails>,
    preferences: AppPreferences,
    onExportPdf: (String, BigDecimal, BigDecimal, List<InvoiceWithDetails>) -> Unit,
    onExportCsv: (List<InvoiceWithDetails>) -> Unit,
    modifier: Modifier = Modifier
) {
    var period by remember { mutableStateOf(ReportPeriod.MONTHLY) }
    val baseCur = preferences.baseCurrencyCode

    val filtered = remember(invoices, period) {
        val now = Calendar.getInstance()
        invoices.filter { d ->
            val invCal = Calendar.getInstance().apply { timeInMillis = d.invoice.issueDateMillis }
            when (period) {
                ReportPeriod.DAILY ->
                    invCal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                        invCal.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
                ReportPeriod.WEEKLY ->
                    d.invoice.issueDateMillis >= (System.currentTimeMillis() - 7L * 86_400_000L)
                ReportPeriod.MONTHLY ->
                    invCal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                        invCal.get(Calendar.MONTH) == now.get(Calendar.MONTH)
                ReportPeriod.YEARLY ->
                    invCal.get(Calendar.YEAR) == now.get(Calendar.YEAR)
                ReportPeriod.ALL -> true
            }
        }
    }

    val (totalRevenue, totalReceivable, paidCount, unpaidCount) = remember(filtered, baseCur) {
        var rev = BigDecimal.ZERO
        var rec = BigDecimal.ZERO
        var paid = 0
        var unpaid = 0
        filtered.forEach { d ->
            val inv = d.invoice
            val st = runCatching { InvoiceStatus.valueOf(inv.status) }.getOrDefault(InvoiceStatus.UNPAID)
            val rate = FinancialCalculator.parseDecimal(inv.exchangeRateToBase).let {
                if (it > BigDecimal.ZERO) it else BigDecimal.ONE
            }
            val mult = if (inv.currencyCode.equals(baseCur, ignoreCase = true)) BigDecimal.ONE else rate
            val grand = FinancialCalculator.parseDecimal(inv.grandTotal)
            val collected = FinancialCalculator.parseDecimal(inv.downPayment)
                .add(FinancialCalculator.parseDecimal(inv.paidAmount))
                .min(grand)
            val rem = grand.subtract(collected).max(BigDecimal.ZERO)

            if (st != InvoiceStatus.CANCELLED && st != InvoiceStatus.DRAFT) {
                rev = rev.add(collected.multiply(mult))
                rec = rec.add(rem.multiply(mult))
            }
            if (st == InvoiceStatus.PAID) paid++
            else if (st == InvoiceStatus.UNPAID || st == InvoiceStatus.PARTIAL || st == InvoiceStatus.OVERDUE || st == InvoiceStatus.SENT) unpaid++
        }
        listOf(rev, rec, paid, unpaid)
    }
    val revAmount = totalRevenue as BigDecimal
    val recAmount = totalReceivable as BigDecimal
    val paidCnt = paidCount as Int
    val unpaidCnt = unpaidCount as Int

    val customerBreakdown = remember(filtered, baseCur) {
        filtered
            .groupBy { it.invoice.customerName.ifBlank { "Pelanggan Umum" } }
            .map { (name, list) ->
                val sum = list.fold(BigDecimal.ZERO) { acc, d ->
                    val rate = FinancialCalculator.parseDecimal(d.invoice.exchangeRateToBase).let {
                        if (it > BigDecimal.ZERO) it else BigDecimal.ONE
                    }
                    val mult = if (d.invoice.currencyCode.equals(baseCur, ignoreCase = true)) BigDecimal.ONE else rate
                    acc.add(FinancialCalculator.parseDecimal(d.invoice.grandTotal).multiply(mult))
                }
                Triple(name, list.size, sum)
            }
            .sortedByDescending { it.third }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Laporan Keuangan",
                subtitle = "Rekap pendapatan, piutang & laporan per pelanggan"
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportPeriod.entries.forEach { p ->
                    FilterChip(
                        selected = period == p,
                        onClick = { period = p },
                        label = { Text(p.label) }
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricTile(
                        label = "Pendapatan (${period.label})",
                        value = Formatters.formatMoney(revAmount, baseCur, preferences.numberLocaleMode),
                        accentColor = EmeraldAccent,
                        icon = Icons.Default.AttachMoney,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricTile(
                        label = "Total Piutang",
                        value = Formatters.formatMoney(recAmount, baseCur, preferences.numberLocaleMode),
                        accentColor = AmberWarning,
                        icon = Icons.Default.Schedule,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricTile(
                        label = "Invoice Lunas",
                        value = paidCnt.toString(),
                        accentColor = CobaltSecondary,
                        icon = Icons.Default.CheckCircle,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricTile(
                        label = "Belum Lunas",
                        value = unpaidCnt.toString(),
                        accentColor = AmberWarning,
                        icon = Icons.Default.Description,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onExportPdf(period.label, revAmount, recAmount, filtered) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_export_report_pdf")
                ) {
                    Icon(Icons.Default.PictureAsPdf, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export PDF")
                }
                OutlinedButton(
                    onClick = { onExportCsv(filtered) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_export_report_csv")
                ) {
                    Icon(Icons.Default.Download, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export CSV")
                }
            }
        }

        item {
            SectionHeader(title = "Laporan Per Pelanggan", subtitle = "Ringkasan nilai transaksi")
        }

        if (customerBreakdown.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Description,
                    title = "Belum Ada Transaksi",
                    description = "Tidak ada data transaksi pada periode ${period.label}."
                )
            }
        } else {
            items(customerBreakdown) { (name, count, total) ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(name, fontWeight = FontWeight.Bold)
                            Text("$count dokumen", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            Formatters.formatMoney(total, baseCur, preferences.numberLocaleMode),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Riwayat Transaksi (${filtered.size})")
        }

        items(filtered, key = { it.invoice.id }) { d ->
            val inv = d.invoice
            val st = runCatching { InvoiceStatus.valueOf(inv.status) }.getOrDefault(InvoiceStatus.UNPAID)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(inv.invoiceNumber, fontWeight = FontWeight.Bold)
                        Text(inv.customerName.ifBlank { "Umum" }, style = MaterialTheme.typography.bodySmall)
                        Text(Formatters.formatDate(inv.issueDateMillis, preferences.dateFormatPattern), style = MaterialTheme.typography.labelSmall)
                    }
                    Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                        StatusBadge(st)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            Formatters.formatMoney(
                                FinancialCalculator.parseDecimal(inv.grandTotal),
                                inv.currencyCode,
                                preferences.numberLocaleMode
                            ),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
