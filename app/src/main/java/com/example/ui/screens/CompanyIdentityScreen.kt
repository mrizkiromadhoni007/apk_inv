package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.local.CompanyProfileEntity
import com.example.data.local.SignatureEntity
import com.example.data.storage.ImageStorageHelper
import com.example.model.ElementAlignment

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanyIdentityScreen(
    profile: CompanyProfileEntity,
    signatures: List<SignatureEntity>,
    onSaveProfile: (CompanyProfileEntity) -> Unit,
    onUploadLogo: (android.net.Uri) -> Unit,
    onUploadStamp: (android.net.Uri) -> Unit,
    onUploadSignature: (android.net.Uri, String, String, String) -> Unit,
    onSaveDrawnSignature: (Bitmap, String, String, String) -> Unit,
    onSelectActiveSignature: (SignatureEntity) -> Unit,
    onDeleteSignature: (Long) -> Unit,
    onBack: () -> Unit
) {
    var draft by remember(profile) { mutableStateOf(profile) }
    var showSignaturePad by remember { mutableStateOf(false) }

    LaunchedEffect(profile.logoPath, profile.stampPath, profile.activeSignatureId) {
        draft = draft.copy(
            logoPath = profile.logoPath,
            stampPath = profile.stampPath,
            activeSignatureId = profile.activeSignatureId
        )
    }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onUploadLogo) }

    val stampPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onUploadStamp) }

    val sigPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let {
            onUploadSignature(it, "TTD Upload", draft.signerName, draft.signerTitle)
        }
    }

    val logoBitmap = remember(draft.logoPath) { ImageStorageHelper.loadBitmap(draft.logoPath)?.asImageBitmap() }
    val stampBitmap = remember(draft.stampPath) { ImageStorageHelper.loadBitmap(draft.stampPath)?.asImageBitmap() }
    val activeSig = remember(signatures, draft.activeSignatureId) {
        signatures.firstOrNull { it.id == draft.activeSignatureId }
    }
    val sigBitmap = remember(activeSig?.imagePath) {
        ImageStorageHelper.loadBitmap(activeSig?.imagePath)?.asImageBitmap()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Identitas Perusahaan") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    Button(
                        onClick = { onSaveProfile(draft) },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("identity_save_button")
                    ) {
                        Icon(Icons.Default.Save, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Simpan")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Company Details
            item {
                IdentityCard("Profil & Rekening Perusahaan") {
                    OutlinedTextField(
                        value = draft.companyName,
                        onValueChange = { draft = draft.copy(companyName = it) },
                        label = { Text("Nama Perusahaan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.address,
                        onValueChange = { draft = draft.copy(address = it) },
                        label = { Text("Alamat") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft.phone,
                            onValueChange = { draft = draft.copy(phone = it) },
                            label = { Text("Telepon") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draft.npwp,
                            onValueChange = { draft = draft.copy(npwp = it) },
                            label = { Text("NPWP (Opsional)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft.email,
                            onValueChange = { draft = draft.copy(email = it) },
                            label = { Text("Email") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draft.website,
                            onValueChange = { draft = draft.copy(website = it) },
                            label = { Text("Website") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft.bankName,
                            onValueChange = { draft = draft.copy(bankName = it) },
                            label = { Text("Nama Bank") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draft.accountNumber,
                            onValueChange = { draft = draft.copy(accountNumber = it) },
                            label = { Text("No. Rekening") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = draft.accountHolderName,
                        onValueChange = { draft = draft.copy(accountHolderName = it) },
                        label = { Text("Nama Pemilik Rekening") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 2. Logo Section
            item {
                IdentityCard("Logo Perusahaan (PNG / JPG)") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        if (logoBitmap != null) {
                            val align = when (runCatching { ElementAlignment.valueOf(draft.logoAlignment) }.getOrDefault(ElementAlignment.LEFT)) {
                                ElementAlignment.LEFT -> Alignment.CenterStart
                                ElementAlignment.CENTER -> Alignment.Center
                                ElementAlignment.RIGHT -> Alignment.CenterEnd
                            }
                            Image(
                                bitmap = logoBitmap,
                                contentDescription = "Preview Logo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .align(align)
                                    .height((48 * draft.logoScale.coerceIn(0.6f, 1.8f)).dp)
                            )
                        } else {
                            Text(
                                "Belum ada logo diunggah",
                                color = Color.Gray,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_upload_logo")
                        ) {
                            Icon(Icons.Default.Image, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Upload Logo")
                        }
                        if (draft.logoPath != null) {
                            OutlinedButton(onClick = { draft = draft.copy(logoPath = null); onSaveProfile(draft.copy(logoPath = null)) }) {
                                Text("Hapus")
                            }
                        }
                    }

                    Text("Ukuran Logo (${String.format("%.1fx", draft.logoScale)})", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = draft.logoScale,
                        onValueChange = { draft = draft.copy(logoScale = it) },
                        valueRange = 0.6f..1.8f
                    )
                    Text("Posisi Logo", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ElementAlignment.entries.forEach { a ->
                            FilterChip(
                                selected = draft.logoAlignment == a.name,
                                onClick = { draft = draft.copy(logoAlignment = a.name) },
                                label = { Text(a.label) }
                            )
                        }
                    }
                }
            }

            // 3. Stamp Section
            item {
                IdentityCard("Stempel Perusahaan (PNG Transparan / JPG)") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        if (stampBitmap != null) {
                            val align = when (runCatching { ElementAlignment.valueOf(draft.stampAlignment) }.getOrDefault(ElementAlignment.RIGHT)) {
                                ElementAlignment.LEFT -> Alignment.CenterStart
                                ElementAlignment.CENTER -> Alignment.Center
                                ElementAlignment.RIGHT -> Alignment.CenterEnd
                            }
                            Image(
                                bitmap = stampBitmap,
                                contentDescription = "Preview Stempel",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .align(align)
                                    .size((62 * draft.stampScale.coerceIn(0.6f, 1.6f)).dp)
                                    .rotate(draft.stampRotation)
                                    .alpha(0.85f)
                            )
                        } else {
                            Text("Belum ada stempel diunggah", color = Color.Gray, modifier = Modifier.align(Alignment.Center))
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                stampPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_upload_stamp")
                        ) {
                            Icon(Icons.Default.Upload, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Upload Stempel")
                        }
                        if (draft.stampPath != null) {
                            OutlinedButton(onClick = { draft = draft.copy(stampPath = null); onSaveProfile(draft.copy(stampPath = null)) }) {
                                Text("Hapus")
                            }
                        }
                    }

                    Text("Ukuran Stempel (${String.format("%.1fx", draft.stampScale)})", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = draft.stampScale,
                        onValueChange = { draft = draft.copy(stampScale = it) },
                        valueRange = 0.6f..1.6f
                    )
                    Text("Rotasi Stempel (${draft.stampRotation.toInt()}°)", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = draft.stampRotation,
                        onValueChange = { draft = draft.copy(stampRotation = it) },
                        valueRange = -45f..45f
                    )
                    Text("Posisi Stempel", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ElementAlignment.entries.forEach { a ->
                            FilterChip(
                                selected = draft.stampAlignment == a.name,
                                onClick = { draft = draft.copy(stampAlignment = a.name) },
                                label = { Text(a.label) }
                            )
                        }
                    }
                }
            }

            // 4. Digital Signature & Template Preview
            item {
                IdentityCard("Tanda Tangan Digital & Template Pejabat") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Aktifkan Tanda Tangan di Invoice", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = draft.signatureEnabled,
                            onCheckedChange = { draft = draft.copy(signatureEnabled = it) }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft.signerName,
                            onValueChange = { draft = draft.copy(signerName = it) },
                            label = { Text("Nama Pejabat") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draft.signerTitle,
                            onValueChange = { draft = draft.copy(signerTitle = it) },
                            label = { Text("Jabatan") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Posisi Tanda Tangan", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ElementAlignment.entries.forEach { a ->
                            FilterChip(
                                selected = draft.signatureAlignment == a.name,
                                onClick = { draft = draft.copy(signatureAlignment = a.name) },
                                label = { Text(a.label) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showSignaturePad = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_draw_signature")
                        ) {
                            Icon(Icons.Default.Draw, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Gambar di Layar")
                        }
                        OutlinedButton(
                            onClick = {
                                sigPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_upload_signature")
                        ) {
                            Icon(Icons.Default.Upload, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Upload PNG/JPG")
                        }
                    }

                    if (signatures.isNotEmpty()) {
                        Text("Tanda Tangan Tersimpan (${signatures.size})", style = MaterialTheme.typography.labelLarge)
                        signatures.forEach { sig ->
                            val isActive = sig.id == draft.activeSignatureId
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        draft = draft.copy(
                                            activeSignatureId = sig.id,
                                            signerName = sig.signerName.ifBlank { draft.signerName },
                                            signerTitle = sig.signerTitle.ifBlank { draft.signerTitle }
                                        )
                                        onSelectActiveSignature(sig)
                                    },
                                border = BorderStroke(
                                    width = if (isActive) 2.dp else 1.dp,
                                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val thumb = remember(sig.imagePath) {
                                        ImageStorageHelper.loadBitmap(sig.imagePath)?.asImageBitmap()
                                    }
                                    if (thumb != null) {
                                        Image(
                                            bitmap = thumb,
                                            contentDescription = sig.label,
                                            modifier = Modifier
                                                .size(52.dp, 34.dp)
                                                .background(Color.White, RoundedCornerShape(6.dp))
                                                .padding(2.dp),
                                            contentScale = ContentScale.Fit
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sig.label, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${sig.signerName.ifBlank { "-" }} • ${sig.signerTitle.ifBlank { "-" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isActive) {
                                        Icon(Icons.Default.CheckCircle, "Aktif", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { onDeleteSignature(sig.id) }) {
                                        Icon(Icons.Default.Delete, "Hapus TTD", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }

                    // Structured Signature Template Preview
                    Text("Preview Template Tanda Tangan", style = MaterialTheme.typography.labelLarge)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(12.dp))
                            .padding(16.dp)
                    ) {
                        val align = when (runCatching { ElementAlignment.valueOf(draft.signatureAlignment) }.getOrDefault(ElementAlignment.RIGHT)) {
                            ElementAlignment.LEFT -> Alignment.Start
                            ElementAlignment.CENTER -> Alignment.CenterHorizontally
                            ElementAlignment.RIGHT -> Alignment.End
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = align
                        ) {
                            Column(modifier = Modifier.width(180.dp)) {
                                Text("Hormat kami,", color = Color(0xFF475569), style = MaterialTheme.typography.bodySmall)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(64.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (stampBitmap != null) {
                                        Image(
                                            bitmap = stampBitmap,
                                            contentDescription = "Stempel Preview",
                                            modifier = Modifier
                                                .align(Alignment.CenterEnd)
                                                .size((52 * draft.stampScale.coerceIn(0.6f, 1.5f)).dp)
                                                .rotate(draft.stampRotation)
                                                .alpha(0.82f),
                                            contentScale = ContentScale.Fit
                                        )
                                    }
                                    if (sigBitmap != null && draft.signatureEnabled) {
                                        Image(
                                            bitmap = sigBitmap,
                                            contentDescription = "TTD Preview",
                                            modifier = Modifier
                                                .height(50.dp)
                                                .fillMaxWidth(),
                                            contentScale = ContentScale.Fit
                                        )
                                    } else {
                                        Text(
                                            "[AREA TANDA TANGAN]",
                                            color = Color(0xFF94A3B8),
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.align(Alignment.Center)
                                        )
                                    }
                                }
                                HorizontalDivider(color = Color(0xFF64748B))
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    draft.signerName.ifBlank { "[NAMA PENANGGUNG JAWAB]" },
                                    color = Color(0xFF0F172A),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    draft.signerTitle.ifBlank { "[JABATAN]" },
                                    color = Color(0xFF64748B),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = { onSaveProfile(draft) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(Icons.Default.Save, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Simpan Identitas Perusahaan")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showSignaturePad) {
        TouchSignatureDialog(
            defaultSignerName = draft.signerName,
            defaultSignerTitle = draft.signerTitle,
            onSave = { bitmap, label, sName, sTitle ->
                onSaveDrawnSignature(bitmap, label, sName, sTitle)
                showSignaturePad = false
            },
            onDismiss = { showSignaturePad = false }
        )
    }
}

@Composable
private fun IdentityCard(title: String, content: @Composable () -> Unit) {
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
private fun TouchSignatureDialog(
    defaultSignerName: String,
    defaultSignerTitle: String,
    onSave: (Bitmap, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var label by remember { mutableStateOf("Tanda Tangan Utama") }
    var signerName by remember { mutableStateOf(defaultSignerName) }
    var signerTitle by remember { mutableStateOf(defaultSignerTitle) }
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(600, 300)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gambar Tanda Tangan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label Tanda Tangan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = signerName,
                        onValueChange = { signerName = it },
                        label = { Text("Nama") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = signerTitle,
                        onValueChange = { signerTitle = it },
                        label = { Text("Jabatan") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Goreskan tanda tangan pada kotak putih di bawah:", style = MaterialTheme.typography.bodySmall)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(12.dp))
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { pos ->
                                    currentStroke = listOf(pos)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentStroke = currentStroke + change.position
                                },
                                onDragEnd = {
                                    if (currentStroke.isNotEmpty()) {
                                        strokes.add(currentStroke)
                                        currentStroke = emptyList()
                                    }
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val drawList = strokes.toList() + listOf(currentStroke)
                        drawList.forEach { pts ->
                            if (pts.size > 1) {
                                val path = Path().apply {
                                    moveTo(pts.first().x, pts.first().y)
                                    for (i in 1 until pts.size) {
                                        lineTo(pts[i].x, pts[i].y)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = Color(0xFF0F172A),
                                    style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { strokes.clear(); currentStroke = emptyList() }) {
                        Text("Bersihkan Kanvas")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = strokes.isNotEmpty(),
                onClick = {
                    val w = canvasSize.width.coerceAtLeast(300)
                    val h = canvasSize.height.coerceAtLeast(160)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val ac = AndroidCanvas(bmp)
                    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.parseColor("#0F172A")
                        style = AndroidPaint.Style.STROKE
                        strokeWidth = 6f
                        strokeCap = AndroidPaint.Cap.ROUND
                        strokeJoin = AndroidPaint.Join.ROUND
                    }
                    strokes.forEach { pts ->
                        if (pts.size > 1) {
                            val path = AndroidPath().apply {
                                moveTo(pts.first().x, pts.first().y)
                                for (i in 1 until pts.size) {
                                    lineTo(pts[i].x, pts[i].y)
                                }
                            }
                            ac.drawPath(path, paint)
                        }
                    }
                    onSave(bmp, label, signerName, signerTitle)
                }
            ) { Text("Simpan TTD") }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Batal") } }
    )
}
