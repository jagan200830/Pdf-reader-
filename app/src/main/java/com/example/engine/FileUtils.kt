package com.example.engine

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import android.content.ContentValues
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.model.DocumentItem
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.text.DecimalFormat

object FileUtils {

    private val KNOWN_EXTENSIONS = setOf(
        "pdf", "docx", "doc", "xlsx", "xls", "xlsm", "csv", "tsv",
        "pptx", "ppt", "txt", "md", "json", "xml", "log", "rtf",
        "jpg", "jpeg", "png", "webp", "zip"
    )

    fun extensionFromMimeType(mimeType: String?): String? {
        if (mimeType.isNullOrBlank()) return null
        val m = mimeType.lowercase().substringBefore(";").trim()
        return when (m) {
            "application/pdf" -> "pdf"
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
            "application/msword" -> "doc"
            "application/rtf", "text/rtf" -> "doc"
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.ms-excel.sheet.macroenabled.12" -> "xlsx"
            "application/vnd.ms-excel" -> "xls"
            "text/csv", "text/comma-separated-values", "application/csv" -> "csv"
            "text/tab-separated-values" -> "tsv"
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "application/vnd.ms-powerpoint.presentation.macroenabled.12" -> "pptx"
            "application/vnd.ms-powerpoint" -> "ppt"
            "text/plain" -> "txt"
            "text/markdown" -> "md"
            "application/json" -> "json"
            "application/xml", "text/xml" -> "xml"
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "application/zip" -> "zip"
            else -> MimeTypeMap.getSingleton().getExtensionFromMimeType(m)?.lowercase()
        }
    }

    fun detectDocumentExtension(file: File, declaredName: String? = null, mimeType: String? = null): String {
        val fromName = declaredName?.substringAfterLast('.', "")?.lowercase()
        if (fromName != null && fromName in KNOWN_EXTENSIONS) return fromName

        val fromFile = file.extension.lowercase()
        if (fromFile in KNOWN_EXTENSIONS) return fromFile

        extensionFromMimeType(mimeType)?.let { if (it in KNOWN_EXTENSIONS) return it }

        // Inspect magic bytes and ZIP OOXML entries
        try {
            val header = ByteArray(16)
            val read = file.inputStream().use { it.read(header) }
            if (read >= 4) {
                val str4 = String(header, 0, 4, Charsets.US_ASCII)
                if (str4 == "%PDF") return "pdf"
                if (str4 == "{\\rt") return "doc"
                if (header[0] == 0x89.toByte() && header[1] == 0x50.toByte() && header[2] == 0x4E.toByte() && header[3] == 0x47.toByte()) return "png"
                if (header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte()) return "jpg"
                // ZIP signature PK\x03\x04
                if (header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() && header[2] == 0x03.toByte() && header[3] == 0x04.toByte()) {
                    java.util.zip.ZipFile(file).use { zip ->
                        val entryNames = zip.entries().asSequence().map { it.name.lowercase() }.toList()
                        return when {
                            entryNames.any { it.startsWith("ppt/") } -> "pptx"
                            entryNames.any { it.startsWith("xl/") } -> "xlsx"
                            entryNames.any { it.startsWith("word/") } -> "docx"
                            else -> "zip"
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }

        return extensionFromMimeType(mimeType) ?: "txt"
    }

    fun copyUriToTempFile(context: Context, uri: Uri, customPrefix: String = "upload_"): File {
        val rawName = getFileName(context.contentResolver, uri) ?: "file_${System.currentTimeMillis()}"
        val safeBaseName = rawName.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val mime = context.contentResolver.getType(uri)
        val initialExt = getFileExtension(context, uri, safeBaseName)
        val hasKnownExt = safeBaseName.substringAfterLast('.', "").lowercase() in KNOWN_EXTENSIONS
        val targetName = if (hasKnownExt) safeBaseName else "${safeBaseName.substringBeforeLast('.')}.$initialExt"
        var tempFile = File(context.cacheDir, "${customPrefix}${System.currentTimeMillis()}_$targetName")

        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tempFile).use { output ->
                input.copyTo(output)
            }
        }

        // Verify extension against actual magic bytes/OOXML content if extension wasn't explicit
        if (!hasKnownExt && tempFile.exists()) {
            val detected = detectDocumentExtension(tempFile, safeBaseName, mime)
            if (detected != tempFile.extension.lowercase()) {
                val renamed = File(tempFile.parentFile, "${tempFile.nameWithoutExtension}.$detected")
                if (tempFile.renameTo(renamed)) {
                    tempFile = renamed
                }
            }
        }
        return tempFile
    }

    fun getFileName(contentResolver: ContentResolver, uri: Uri): String? {
        var name: String? = null
        if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
            try {
                val cursor = contentResolver.query(uri, null, null, null, null)
                cursor?.use {
                    if (it.moveToFirst()) {
                        val nameIndex = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIndex != -1) {
                            name = it.getString(nameIndex)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
        if (name == null) {
            name = uri.lastPathSegment
        }
        return name
    }

    fun getFileSizeBytes(context: Context, uri: Uri): Long {
        if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
            try {
                val cursor = context.contentResolver.query(uri, null, null, null, null)
                cursor?.use {
                    if (it.moveToFirst()) {
                        val sizeIndex = it.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIndex != -1) {
                            return it.getLong(sizeIndex)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
        return try {
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
            val size = pfd?.statSize ?: 0L
            pfd?.close()
            size
        } catch (e: Exception) {
            0L
        }
    }

    fun getFileExtension(context: Context, uri: Uri, fileName: String?): String {
        fileName?.substringAfterLast('.', "")?.lowercase()?.let {
            if (it in KNOWN_EXTENSIONS) return it
        }
        val mimeType = context.contentResolver.getType(uri)
        return extensionFromMimeType(mimeType) ?: "bin"
    }

    private val shortDateFormat = ThreadLocal.withInitial {
        java.text.SimpleDateFormat("MMM d", java.util.Locale.getDefault())
    }

    private val dateTimeFormat = ThreadLocal.withInitial {
        java.text.SimpleDateFormat("MMM d, yyyy • HH:mm", java.util.Locale.getDefault())
    }

    private val compactDateTimeFormat = ThreadLocal.withInitial {
        java.text.SimpleDateFormat("MMM d, HH:mm", java.util.Locale.getDefault())
    }

    fun formatShortDate(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        return shortDateFormat.get()?.format(java.util.Date(timestampMs)) ?: ""
    }

    fun formatDateTime(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        return dateTimeFormat.get()?.format(java.util.Date(timestampMs)) ?: ""
    }

    fun formatCompactDateTime(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        return compactDateTimeFormat.get()?.format(java.util.Date(timestampMs)) ?: ""
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
        val index = digitGroups.coerceIn(0, units.size - 1)
        val value = bytes / Math.pow(1024.0, index.toDouble())
        return DecimalFormat("#,##0.#").format(value) + " " + units[index]
    }

    fun mimeTypeForExtension(ext: String): String {
        return when (ext.lowercase()) {
            "pdf" -> "application/pdf"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "doc" -> "application/msword"
            "xlsx", "xlsm" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "xls" -> "application/vnd.ms-excel"
            "csv" -> "text/csv"
            "tsv" -> "text/tab-separated-values"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "ppt" -> "application/vnd.ms-powerpoint"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "zip" -> "application/zip"
            else -> "text/plain"
        }
    }

    fun openFileExternal(context: Context, file: File, mimeType: String = "*/*"): Boolean {
        return try {
            val resolvedMime = if (mimeType == "*/*" || mimeType == "application/octet-stream") {
                mimeTypeForExtension(file.extension)
            } else mimeType
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, resolvedMime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(viewIntent, "Open ${file.name} with"))
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String = "*/*") {
        try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share ${file.name}"))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun shareMultipleFiles(context: Context, files: List<File>, mimeType: String = "*/*") {
        try {
            val uris = ArrayList<Uri>()
            for (f in files) {
                uris.add(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f))
            }
            val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share ${files.size} Files"))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun saveFileToDownloads(context: Context, sourceFile: File, mimeType: String = "*/*"): Uri? {
        if (!sourceFile.exists()) return null
        return try {
            val resolver = context.contentResolver
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, sourceFile.name)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/DocMaster")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { outputStream ->
                        sourceFile.inputStream().use { inputStream ->
                            inputStream.copyTo(outputStream)
                        }
                    }
                    contentValues.clear()
                    contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, contentValues, null, null)
                }
                uri
            } else {
                val downloadsDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "DocMaster")
                downloadsDir.mkdirs()
                val destFile = File(downloadsDir, sourceFile.name)
                sourceFile.copyTo(destFile, overwrite = true)
                MediaScannerConnection.scanFile(context, arrayOf(destFile.absolutePath), arrayOf(mimeType), null)
                Uri.fromFile(destFile)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun saveMultipleFilesToDownloads(context: Context, files: List<File>): Int {
        var count = 0
        for (file in files) {
            val mimeType = when (file.extension.lowercase()) {
                "pdf" -> "application/pdf"
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "webp" -> "image/webp"
                "csv" -> "text/csv"
                "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                "zip" -> "application/zip"
                else -> "*/*"
            }
            val uri = saveFileToDownloads(context, file, mimeType)
            if (uri != null) count++
        }
        return count
    }

    fun scanDeviceDocuments(context: Context): List<DocumentItem> {
        val found = mutableListOf<DocumentItem>()
        try {
            val uri = MediaStore.Files.getContentUri("external")
            val projection = arrayOf(
                MediaStore.Files.FileColumns._ID,
                MediaStore.Files.FileColumns.DISPLAY_NAME,
                MediaStore.Files.FileColumns.SIZE,
                MediaStore.Files.FileColumns.MIME_TYPE,
                MediaStore.Files.FileColumns.DATE_MODIFIED
            )
            val selection = "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.pdf' OR " +
                    "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.pptx' OR " +
                    "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.ppt' OR " +
                    "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.docx' OR " +
                    "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.doc' OR " +
                    "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.xlsx' OR " +
                    "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.xls' OR " +
                    "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.csv' OR " +
                    "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.txt'"

            context.contentResolver.query(uri, projection, selection, null, "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC")?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                val mimeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                val dateCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)

                var count = 0
                while (cursor.moveToNext() && count < 80) {
                    val id = if (idCol != -1) cursor.getLong(idCol) else continue
                    val name = if (nameCol != -1) cursor.getString(nameCol) ?: continue else continue
                    val size = if (sizeCol != -1) cursor.getLong(sizeCol) else 0L
                    val mime = if (mimeCol != -1) cursor.getString(mimeCol) ?: "*/*" else "*/*"
                    val modSec = if (dateCol != -1) cursor.getLong(dateCol) else 0L
                    val modMs = if (modSec > 0) modSec * 1000L else System.currentTimeMillis()
                    val contentUri = android.content.ContentUris.withAppendedId(uri, id)

                    found.add(
                        DocumentItem(
                            name = name,
                            uri = contentUri,
                            sizeBytes = size,
                            mimeType = mime,
                            dateModified = modMs
                        )
                    )
                    count++
                }
            }
        } catch (e: Throwable) {
            e.printStackTrace()
        }
        return found
    }

    fun loadLocalDocumentsOnly(context: Context): List<DocumentItem> {
        val allDocs = mutableListOf<DocumentItem>()
        try {
            allDocs.addAll(SampleDocGenerator.ensureSampleDocuments(context))
        } catch (e: Throwable) {
            e.printStackTrace()
        }

        try {
            val docsDir = File(context.filesDir, "device_documents")
            val existingNames = allDocs.map { it.name }.toMutableSet()
            docsDir.listFiles()?.sortedByDescending { it.lastModified() }?.forEach { f ->
                if (f.isFile && !existingNames.contains(f.name)) {
                    val ext = f.extension.lowercase()
                    allDocs.add(
                        0,
                        DocumentItem(
                            name = f.name,
                            uri = Uri.fromFile(f),
                            sizeBytes = f.length(),
                            mimeType = mimeTypeForExtension(ext),
                            tempFilePath = f.absolutePath,
                            dateModified = f.lastModified()
                        )
                    )
                    existingNames.add(f.name)
                }
            }
        } catch (e: Throwable) {
            e.printStackTrace()
        }
        return allDocs
    }

    fun loadAllAvailableDocuments(context: Context): List<DocumentItem> {
        val allDocs = loadLocalDocumentsOnly(context).toMutableList()
        try {
            val scanned = scanDeviceDocuments(context)
            val existingNames = allDocs.map { it.name }.toSet()
            for (item in scanned) {
                if (!existingNames.contains(item.name)) {
                    allDocs.add(item)
                }
            }
        } catch (e: Throwable) {
            e.printStackTrace()
        }
        return allDocs
    }
}
