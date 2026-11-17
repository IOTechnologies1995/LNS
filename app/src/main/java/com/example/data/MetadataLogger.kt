package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import com.example.model.CaptureLogEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File

class MetadataLogger(private val context: Context) {

    private val logFile: File
        get() = File(context.filesDir, "lns_metadata_log.json")

    suspend fun loadLogs(): List<CaptureLogEntry> = withContext(Dispatchers.IO) {
        val file = logFile
        if (!file.exists()) return@withContext emptyList()
        runCatching {
            val content = file.readText()
            if (content.isBlank()) return@withContext emptyList()
            val array = JSONArray(content)
            val list = ArrayList<CaptureLogEntry>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                list.add(CaptureLogEntry.fromJsonObject(obj))
            }
            list
        }.getOrDefault(emptyList())
    }

    suspend fun saveLogs(entries: List<CaptureLogEntry>) = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = entries.take(MAX_LOG_ENTRIES)
            val json = CaptureLogEntry.listToJsonString(trimmed)
            logFile.writeText(json)
        }
    }

    suspend fun clearLogs() = withContext(Dispatchers.IO) {
        runCatching {
            if (logFile.exists()) {
                logFile.writeText("[]")
            }
        }
    }

    suspend fun readFileSizeBytes(uri: Uri?): Long? = withContext(Dispatchers.IO) {
        if (uri == null) return@withContext null
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) {
                        return@runCatching cursor.getLong(idx)
                    }
                }
            }
            null
        }.getOrNull()
    }

    suspend fun extractExifSummary(uri: Uri?): Map<String, String> = withContext(Dispatchers.IO) {
        if (uri == null) return@withContext emptyMap()
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val map = linkedMapOf<String, String>()
                exif.getAttribute(ExifInterface.TAG_MODEL)?.let { map["Device"] = it }
                exif.getAttribute(ExifInterface.TAG_IMAGE_WIDTH)?.let { w ->
                    exif.getAttribute(ExifInterface.TAG_IMAGE_LENGTH)?.let { h ->
                        map["Dimensions"] = "${w}x$h"
                    }
                }
                exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { map["F-Number"] = "f/$it" }
                exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.let { map["ExifShutter"] = "${it}s" }
                exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)?.let { map["ExifISO"] = it }
                exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)?.let { map["FocalLength"] = it }
                exif.getAttribute(ExifInterface.TAG_WHITE_BALANCE)?.let {
                    map["WhiteBalance"] = if (it == "1") "Manual" else "Auto"
                }
                exif.getAttribute(ExifInterface.TAG_COLOR_SPACE)?.let {
                    map["ColorSpace"] = if (it == "1") "sRGB" else "Uncalibrated/Wide"
                }
                map
            } ?: emptyMap()
        }.getOrDefault(emptyMap())
    }

    companion object {
        private const val MAX_LOG_ENTRIES = 200
    }
}
