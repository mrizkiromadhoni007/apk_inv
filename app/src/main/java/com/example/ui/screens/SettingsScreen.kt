package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.ExchangeRateEntity
import com.example.data.preferences.AppPreferences
import com.example.model.ExchangeRateMode
import com.example.model.NumberLocaleMode
import com.example.model.SupportedCurrencies
import com.example.model.TemplateStyle
import com.example.model.ThemeMode

@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    exchangeRates: List<ExchangeRateEntity>,
    onUpdatePreferences: ((AppPreferences) -> AppPreferences) -> Unit,
    onSaveManualRate: (String, Double) -> Unit,
    onSyncOnlineRates: () -> Unit,
    onOpenCompanyIdentity: () -> Unit,
    onOpenReceipts: () -> Unit,
    onExportBackupUri: (android.net.Uri) -> Unit,
    onImportBackupUri: (android.net.Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingRate by remember { mutableStateOf<ExchangeRateEntity?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<android.net.Uri?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(onExportBackupUri) }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) pendingRestoreUri = uri }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Quick Shortcuts
        item {
            SettingsCard("Identitas & Dokumen") {
                SettingsActionRow(
                    icon = Icons.Default.Badge,
                    title = "Identitas Perusahaan",
                    subtitle = "Profil, logo, stempel & tanda tangan digital",
                    onClick = onOpenCompanyIdentity,
                    modifier = Modifier.testTag("settings_open_identity")
                )
                SettingsActionRow(
                    icon = Icons.Default.Receipt,
                    title = "Kwitansi Pembayaran",
                    subtitle = "Kelola & cetak kwitansi dengan terbilang otomatis",
                    onClick = onOpenReceipts,
                    modifier = Modifier.testTag("settings_open_receipts")
                )
            }
        }

        // Theme & Appearance
        item {
            SettingsCard("Tema & Tampilan") {
                Text("Tema Aplikasi", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = preferences.themeMode == mode,
                            onClick = { onUpdatePreferences { it.copy(themeMode = mode) } },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Text("Template Default", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TemplateStyle.entries.forEach { tpl ->
                        FilterChip(
                            selected = preferences.defaultTemplate == tpl,
                            onClick = { onUpdatePreferences { it.copy(defaultTemplate = tpl) } },
                            label = { Text(tpl.label) }
                        )
                    }
                }
            }
        }

        // Invoice Numbering & Defaults
        item {
            SettingsCard("Penomoran, Pajak & Format") {
                var prefixText by remember(preferences.invoicePrefix) { mutableStateOf(preferences.invoicePrefix) }
                var formatText by remember(preferences.invoiceFormatPattern) { mutableStateOf(preferences.invoiceFormatPattern) }
                var taxText by remember(preferences.defaultTaxPercent) { mutableStateOf(preferences.defaultTaxPercent.toString()) }
                var discText by remember(preferences.defaultDiscountPercent) { mutableStateOf(preferences.defaultDiscountPercent.toString()) }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = prefixText,
                        onValueChange = {
                            prefixText = it
                            onUpdatePreferences { p -> p.copy(invoicePrefix = it.ifBlank { "INV" }) }
                        },
                        label = { Text("Prefix Invoice") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = formatText,
                        onValueChange = {
                            formatText = it
                            onUpdatePreferences { p -> p.copy(invoiceFormatPattern = it) }
                        },
                        label = { Text("Format Nomor") },
                        singleLine = true,
                        modifier = Modifier.weight(2f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = taxText,
                        onValueChange = {
                            taxText = it
                            onUpdatePreferences { p -> p.copy(defaultTaxPercent = it.toDoubleOrNull() ?: 0.0) }
                        },
                        label = { Text("Pajak Default (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = discText,
                        onValueChange = {
                            discText = it
                            onUpdatePreferences { p -> p.copy(defaultDiscountPercent = it.toDoubleOrNull() ?: 0.0) }
                        },
                        label = { Text("Diskon Default (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Format Tanggal", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("dd MMM yyyy", "dd/MM/yyyy", "yyyy-MM-dd").forEach { pattern ->
                        FilterChip(
                            selected = preferences.dateFormatPattern == pattern,
                            onClick = { onUpdatePreferences { it.copy(dateFormatPattern = pattern) } },
                            label = { Text(pattern) }
                        )
                    }
                }

                Text("Format Angka", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NumberLocaleMode.entries.forEach { lm ->
                        FilterChip(
                            selected = preferences.numberLocaleMode == lm,
                            onClick = { onUpdatePreferences { it.copy(numberLocaleMode = lm) } },
                            label = { Text(lm.label) }
                        )
                    }
                }
            }
        }

        // Multi-Currency & FX
        item {
            SettingsCard("Mata Uang & Pengaturan Kurs") {
                Text("Mata Uang Utama (Laporan & Dashboard)", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SupportedCurrencies.presets.forEach { cur ->
                        FilterChip(
                            selected = preferences.baseCurrencyCode == cur.code,
                            onClick = { onUpdatePreferences { it.copy(baseCurrencyCode = cur.code) } },
                            label = { Text(cur.code) }
                        )
                    }
                }

                Text("Mata Uang Default Invoice", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SupportedCurrencies.presets.forEach { cur ->
                        FilterChip(
                            selected = preferences.defaultCurrencyCode == cur.code,
                            onClick = { onUpdatePreferences { it.copy(defaultCurrencyCode = cur.code) } },
                            label = { Text(cur.code) }
                        )
                    }
                }

                Text("Mode Kurs Default", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExchangeRateMode.entries.forEach { mode ->
                        FilterChip(
                            selected = preferences.exchangeRateMode == mode,
                            onClick = { onUpdatePreferences { it.copy(exchangeRateMode = mode) } },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Button(
                    onClick = onSyncOnlineRates,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_sync_fx")
                ) {
                    Icon(Icons.Default.Sync, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sinkronkan Kurs Online Sekarang")
                }

                Text("Daftar Kurs Tersimpan (basis 1 USD) — Ketuk untuk ubah manual:", style = MaterialTheme.typography.bodySmall)
                exchangeRates.forEach { rate ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingRate = rate }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CurrencyExchange, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${rate.currencyCode}${if (rate.isManualOverride) " (Manual)" else ""}",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text("1 USD = ${rate.ratePerUsd} ${rate.currencyCode}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Backup & Restore
        item {
            SettingsCard("Backup & Restore Database Offline") {
                Text(
                    "Simpan seluruh database (invoice, pelanggan, kwitansi, kurs, logo, stempel, tanda tangan, dan preferensi) dalam 1 file JSON.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        exportBackupLauncher.launch("rizz_invoice_backup_${System.currentTimeMillis()}.json")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_backup_json")
                ) {
                    Icon(Icons.Default.Backup, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Export Backup JSON")
                }
                OutlinedButton(
                    onClick = {
                        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_restore_json")
                ) {
                    Icon(Icons.Default.Restore, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Restore dari File JSON")
                }
            }
        }

        // About
        item {
            SettingsCard("Tentang Aplikasi") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("RIZZ INVOICE PRO", fontWeight = FontWeight.Bold)
                        Text(
                            "Versi 1.0 • Penyimpanan Offline SQLite + PDF Vector Engine",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    editingRate?.let { rate ->
        var valueText by remember(rate) { mutableStateOf(rate.ratePerUsd.toString()) }
        AlertDialog(
            onDismissRequest = { editingRate = null },
            title = { Text("Ubah Kurs Manual (${rate.currencyCode})") },
            text = {
                OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it },
                    label = { Text("1 USD sama dengan berapa ${rate.currencyCode}?") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val parsed = valueText.replace(",", ".").toDoubleOrNull()
                    if (parsed != null && parsed > 0.0) {
                        onSaveManualRate(rate.currencyCode, parsed)
                    }
                    editingRate = null
                }) { Text("Simpan") }
            },
            dismissButton = { OutlinedButton(onClick = { editingRate = null }) { Text("Batal") } }
        )
    }

    pendingRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text("Konfirmasi Restore Data") },
            text = { Text("Seluruh data saat ini akan diganti dengan isi file backup JSON yang dipilih. Lanjutkan?") },
            confirmButton = {
                Button(onClick = {
                    onImportBackupUri(uri)
                    pendingRestoreUri = null
                }) { Text("Ya, Restore") }
            },
            dismissButton = { OutlinedButton(onClick = { pendingRestoreUri = null }) { Text("Batal") } }
        )
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
