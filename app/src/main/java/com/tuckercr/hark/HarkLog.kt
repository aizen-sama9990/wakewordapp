package com.tuckercr.hark

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.RequiresApi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/** Temporary diagnostic log, appended to Downloads/hark-log.txt. It never throws. */
object HarkLog {
    private val writer = Executors.newSingleThreadExecutor()
    private var uri: Uri? = null

    fun add(
        context: Context,
        message: String,
    ) {
        Log.i("HarkLog", message)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val time = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
        writer.execute {
            val line = "$time $message\n"
            if (runCatching { append(context, line) }.isFailure) {
                uri = null
                runCatching { append(context, line) }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun append(
        context: Context,
        line: String,
    ) {
        val target = uri ?: find(context) ?: create(context)
        uri = target
        checkNotNull(context.contentResolver.openOutputStream(target, "wa")).use {
            it.write(line.toByteArray())
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun find(context: Context): Uri? {
        val files = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val found =
            context.contentResolver
                .query(
                    files,
                    arrayOf(MediaStore.MediaColumns._ID),
                    "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?",
                    arrayOf("hark-log%"),
                    "${MediaStore.MediaColumns._ID} DESC",
                )
        return found?.use {
            if (it.moveToFirst()) Uri.withAppendedPath(files, it.getLong(0).toString()) else null
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun create(context: Context): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "hark-log.txt")
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
        }
        return checkNotNull(context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
    }
}
