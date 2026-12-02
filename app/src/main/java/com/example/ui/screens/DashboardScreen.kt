package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CompanyProfileEntity
import com.example.data.local.InvoiceWithDetails
import com.example.data.preferences.AppPreferences
import com.example.model.FinancialCalculator
import com.example.model.Formatters
import com.example.model.InvoiceStatus
import com.example.ui.DashboardSummary
import com.example.ui.MonthlyChartPoint
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CobaltSecondary
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.NavyPrimary
import java.math.BigDecimal

@Composable
fun DashboardScreen(
    summary: DashboardSummary,
    companyProfile: CompanyProfileEntity,
    preferences: AppPreferences,
    onCreateInvoice: () -> Unit,
    onCreateReceipt: () -> Unit,
    onAddCustomer: () -> Unit,
    onOpenCompanyIdentity: () -> Unit,
    onOpenInvoice: (Long) -> Unit,
    onViewAllInvoices: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand & Hero Revenue Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(NavyPrimary, Color(0xFF154374), Color(0xFF0E6BA8))
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "RIZZ INVOICE PRO",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF93C5FD),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = companyProfile.companyName.ifBlank { "Profil Perusahaan" },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onOpenCompanyIdentity)
                                    .testTag("dashboard_identity_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Badge,
                                        contentDescription = "Identitas Perusahaan",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Identitas",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Total Pendapatan",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = Formatters.formatMoney(
                                        summary.totalRevenue,
                                        summary.baseCurrency,
                                        preferences.numberLocaleMode
                                    ),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color(0xFF6EE7B7),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Total Piutang",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = Formatters.formatMoney(
                                        summary.totalReceivable,
                                        summary.baseCurrency,
                                        preferences.numberLocaleMode
                                    ),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color(0xFFFDE68A),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onCreateInvoice,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("btn_dashboard_create_invoice"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Buat Invoice", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = onCreateReceipt,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("btn_dashboard_create_receipt"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Buat Kwitansi", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                OutlinedButton(
                    onClick = onAddCustomer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("btn_dashboard_add_customer"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Tambah Pelanggan Baru")
                }
            }
        }

        // 4 KPI Metrics Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricTile(
                        label = "Total Invoice",
                        value = summary.totalInvoices.toString(),
                        accentColor = CobaltSecondary,
                        icon = Icons.Default.Description,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricTile(
                        label = "Invoice Lunas",
                        value = summary.paidCount.toString(),
                        accentColor = EmeraldAccent,
                        icon = Icons.Default.CheckCircle,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricTile(
                        label = "Belum Dibayar",
                        value = summary.unpaidCount.toString(),
                        accentColor = AmberWarning,
                        icon = Icons.Default.Schedule,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricTile(
                        label = "Terlambat",
                        value = summary.overdueCount.toString(),
                        accentColor = CrimsonError,
                        icon = Icons.Default.Warning,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Monthly Revenue Chart
        item {
            MonthlyRevenueChartCard(
                points = summary.monthlyRevenue,
                baseCurrency = summary.baseCurrency,
                preferences = preferences
            )
        }

        // Recent Invoices
        item {
            SectionHeader(
                title = "Invoice Terbaru",
                subtitle = "Dokumen tagihan terakhir yang dibuat",
                actionLabel = if (summary.recentInvoices.isNotEmpty()) "Lihat Semua" else null,
                onAction = onViewAllInvoices
            )
        }

        if (summary.recentInvoices.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    title = "Belum Ada Invoice",
                    description = "Ketuk Buat Invoice untuk membuat invoice perusahaan, jasa teknisi, quotation, atau nota transaksi.",
                    buttonText = "Buat Invoice Pertama",
                    onButtonClick = onCreateInvoice
                )
            }
        } else {
            items(summary.recentInvoices, key = { it.invoice.id }) { details ->
                RecentInvoiceRow(
                    details = details,
                    preferences = preferences,
                    onClick = { onOpenInvoice(details.invoice.id) }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun MonthlyRevenueChartCard(
    points: List<MonthlyChartPoint>,
    baseCurrency: String,
    preferences: AppPreferences
) {
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val maxVal = points.maxOfOrNull { it.amount } ?: BigDecimal.ZERO

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SectionHeader(
                title = "Grafik Pendapatan Bulanan",
                subtitle = "6 bulan terakhir ($baseCurrency)"
            )
            Spacer(modifier = Modifier.height(16.dp))
            if (points.isEmpty() || maxVal <= BigDecimal.ZERO) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Belum ada transaksi pendapatan tercatat",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val maxDouble = maxVal.toDouble().coerceAtLeast(1.0)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                ) {
                    val count = points.size
                    val slotWidth = size.width / count
                    val barWidth = (slotWidth * 0.44f).coerceAtMost(36.dp.toPx())
                    val maxBarHeight = size.height - 8.dp.toPx()

                    points.forEachIndexed { idx, pt ->
                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(left, 0f),
                            size = Size(barWidth, maxBarHeight),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )
                        val ratio = (pt.amount.toDouble() / maxDouble).toFloat().coerceIn(0f, 1f)
                        val barH = (maxBarHeight * ratio).coerceAtLeast(if (ratio > 0f) 6.dp.toPx() else 0f)
                        if (barH > 0f) {
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(left, maxBarHeight - barH),
                                size = Size(barWidth, barH),
                                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    points.forEach { pt ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = pt.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                val peak = points.maxByOrNull { it.amount }
                if (peak != null && peak.amount > BigDecimal.ZERO) {
                    Text(
                        text = "Puncak (${peak.label}): ${Formatters.formatMoney(peak.amount, baseCurrency, preferences.numberLocaleMode)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentInvoiceRow(
    details: InvoiceWithDetails,
    preferences: AppPreferences,
    onClick: () -> Unit
) {
    val inv = details.invoice
    val status = runCatching { InvoiceStatus.valueOf(inv.status) }.getOrDefault(InvoiceStatus.UNPAID)
    val grand = FinancialCalculator.parseDecimal(inv.grandTotal)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("recent_invoice_card_${inv.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = inv.invoiceNumber,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusBadge(status = status)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = inv.customerName.ifBlank { "Pelanggan Umum" },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${inv.title} • ${Formatters.formatDate(inv.issueDateMillis, preferences.dateFormatPattern)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = Formatters.formatMoney(grand, inv.currencyCode, preferences.numberLocaleMode),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
