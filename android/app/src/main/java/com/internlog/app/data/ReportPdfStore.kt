package com.internlog.app.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/**
 * Writes downloaded weekly report PDFs into cache/reports and exposes them through
 * the app's FileProvider so other apps can read the shared file.
 */
class ReportPdfStore(private val context: Context) {
    fun save(weekStart: String, bytes: ByteArray): File {
        val directory = File(context.cacheDir, "reports")
        if (!directory.exists()) {
            directory.mkdirs()
        }

        val file = File(directory, "InternLog-Weekly-Report-$weekStart.pdf")
        file.writeBytes(bytes)
        return file
    }

    fun shareIntent(file: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
