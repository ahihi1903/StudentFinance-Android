package vn.studentfinance.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import vn.studentfinance.data.local.FinanceDatabase as Db
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object ReceiptStorage {
    fun receiptsDir(context: Context): File = File(context.filesDir, "receipts").apply { mkdirs() }
    fun reportsDir(context: Context): File = File(context.cacheDir, "reports").apply { mkdirs() }
    fun authority(context: Context): String = "${context.packageName}.fileprovider"

    fun importDocument(context: Context, source: Uri, transactionId: String): Db.Receipt {
        val resolver = context.contentResolver
        val displayName = resolver.query(source, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }?.takeIf { it.isNotBlank() } ?: source.lastPathSegment.orEmpty().ifBlank { "chung-tu" }
        val rawMime = resolver.getType(source)
        val mimeType = if (rawMime.isNullOrBlank() || rawMime == "application/octet-stream") guessMime(displayName) else rawMime
        val id = UUID.randomUUID().toString()
        val ext = extensionFor(displayName, mimeType)
        val dest = File(receiptsDir(context), "$id.$ext")
        try {
            val input = resolver.openInputStream(source) ?: throw IOException("Cannot open source receipt")
            input.use { src -> dest.outputStream().use { out -> src.copyTo(out) } }
        } catch (e: Exception) {
            dest.delete()
            throw e
        }
        return Db.Receipt(id, transactionId, Uri.fromFile(dest).toString(), displayName, mimeType)
    }

    fun createCameraTarget(context: Context): Pair<File, Uri> {
        val file = File(receiptsDir(context), "${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(context, authority(context), file)
        return file to uri
    }

    fun buildCameraReceipt(file: File, transactionId: String): Db.Receipt {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())
        return Db.Receipt(
            file.nameWithoutExtension,
            transactionId,
            Uri.fromFile(file).toString(),
            "Hoa-don-$stamp.jpg",
            "image/jpeg"
        )
    }

    fun localFile(uriString: String): File? {
        if (!uriString.startsWith("file://") || uriString.startsWith("file:///android_asset/")) return null
        val path = Uri.parse(uriString).path ?: return null
        return File(path)
    }

    fun deleteIfOwned(context: Context, uriString: String) {
        val file = localFile(uriString) ?: return
        val dir = receiptsDir(context).canonicalFile
        val target = runCatching { file.canonicalFile }.getOrNull() ?: return
        if (target.parentFile == dir) target.delete()
    }

    fun shareableUri(context: Context, uriString: String): Uri? {
        val local = localFile(uriString)
        if (local != null) {
            if (!local.exists()) return null
            return FileProvider.getUriForFile(context, authority(context), local)
        }
        if (uriString.startsWith("content://")) return Uri.parse(uriString)
        return null
    }

    fun decodeBitmap(context: Context, uriString: String, maxDimension: Int = 1280): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val first = openStream(context, uriString) ?: return null
        first.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDimension || bounds.outHeight / sample > maxDimension) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return openStream(context, uriString)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }

    fun isBitmapReceipt(displayName: String, mimeType: String): Boolean {
        if (mimeType.contains("svg", ignoreCase = true)) return false
        if (mimeType.startsWith("image/", ignoreCase = true)) return true
        val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return ext in setOf("jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif")
    }

    fun readText(context: Context, uriString: String): String? =
        openStream(context, uriString)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }

    private fun openStream(context: Context, uriString: String): InputStream? = runCatching {
        when {
            uriString.startsWith("file:///android_asset/") ->
                context.assets.open(uriString.removePrefix("file:///android_asset/"))
            uriString.startsWith("file://") ->
                localFile(uriString)?.takeIf { it.exists() }?.inputStream()
            else ->
                context.contentResolver.openInputStream(Uri.parse(uriString))
        }
    }.getOrNull()

    private fun guessMime(displayName: String): String {
        val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    private fun extensionFor(displayName: String, mimeType: String): String {
        val fromMime = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
        if (!fromMime.isNullOrBlank()) return fromMime.lowercase(Locale.ROOT)
        val fromName = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return fromName.filter { it.isLetterOrDigit() }.ifBlank { "bin" }
    }
}
