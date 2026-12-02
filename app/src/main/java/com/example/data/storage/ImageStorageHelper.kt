package com.example.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

sealed class ImageSaveResult {
    data class Success(val path: String) : ImageSaveResult()
    data class Error(val message: String) : ImageSaveResult()
}

object ImageStorageHelper {
    private const val MAX_UPLOAD_BYTES = 5L * 1024L * 1024L // 5 MB limit
    private const val MAX_DIMENSION_PX = 1024

    private fun identityDir(context: Context): File {
        return File(context.filesDir, "identity_assets").apply {
            if (!exists()) mkdirs()
        }
    }

    suspend fun saveImageFromUri(
        context: Context,
        uri: Uri,
        prefix: String
    ): ImageSaveResult = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri).orEmpty()
            if (mimeType.contains("svg", ignoreCase = true)) {
                return@withContext ImageSaveResult.Error(
                    "Format SVG tidak didukung langsung oleh renderer bitmap Android. Silakan gunakan PNG transparan atau JPG."
                )
            }

            val bytes = resolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = input.read(chunk)
                    if (read == -1) break
                    total += read
                    if (total > MAX_UPLOAD_BYTES) {
                        return@withContext ImageSaveResult.Error(
                            "Ukuran gambar melebihi batas maksimum 5 MB."
                        )
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            } ?: return@withContext ImageSaveResult.Error("Gagal membaca file gambar.")

            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: return@withContext ImageSaveResult.Error("File bukan gambar PNG/JPG yang valid.")

            val scaled = scaleBitmapIfNeeded(decoded, MAX_DIMENSION_PX)
            val file = File(identityDir(context), "${prefix}_${UUID.randomUUID()}.png")
            FileOutputStream(file).use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
            ImageSaveResult.Success(file.absolutePath)
        } catch (e: Exception) {
            ImageSaveResult.Error("Gagal memproses gambar: ${e.message ?: "Error tidak diketahui"}")
        }
    }

    suspend fun saveBitmapAsPng(
        context: Context,
        bitmap: Bitmap,
        prefix: String
    ): ImageSaveResult = withContext(Dispatchers.IO) {
        try {
            val scaled = scaleBitmapIfNeeded(bitmap, MAX_DIMENSION_PX)
            val file = File(identityDir(context), "${prefix}_${UUID.randomUUID()}.png")
            FileOutputStream(file).use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            if (scaled !== bitmap) scaled.recycle()
            ImageSaveResult.Success(file.absolutePath)
        } catch (e: Exception) {
            ImageSaveResult.Error("Gagal menyimpan tanda tangan: ${e.message}")
        }
    }

    fun loadBitmap(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    fun encodeFileToBase64(path: String?): String? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists() || file.length() > MAX_UPLOAD_BYTES) return null
        return runCatching {
            Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
        }.getOrNull()
    }

    fun decodeBase64ToFile(context: Context, base64: String, prefix: String): String? {
        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val file = File(identityDir(context), "${prefix}_${UUID.randomUUID()}.png")
            file.writeBytes(bytes)
            file.absolutePath
        }.getOrNull()
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDim && height <= maxDim) return bitmap
        val ratio = width.toFloat() / height.toFloat()
        val targetW: Int
        val targetH: Int
        if (width >= height) {
            targetW = maxDim
            targetH = (maxDim / ratio).toInt().coerceAtLeast(1)
        } else {
            targetH = maxDim
            targetW = (maxDim * ratio).toInt().coerceAtLeast(1)
        }
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
