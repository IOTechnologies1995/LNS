package com.example.camera

import android.net.Uri
import com.example.model.QrPayloadType
import com.example.model.QrScanResult
import com.google.mlkit.vision.barcode.common.Barcode

/**
 * Parses and classifies decoded QR payloads safely into actionable metadata
 * without allowing unsafe URI schemes.
 */
object QrCodeParser {

    private val ALLOWED_ACTION_SCHEMES = setOf("http", "https", "mailto", "tel", "geo")

    fun fromMlKitBarcode(barcode: Barcode, nowMs: Long = System.currentTimeMillis()): QrScanResult? {
        val raw = barcode.rawValue?.trim()?.takeIf { it.isNotEmpty() } ?: return null

        if (barcode.valueType == Barcode.TYPE_WIFI) {
            val ssid = barcode.wifi?.ssid?.takeIf { it.isNotBlank() }
            val pwd = barcode.wifi?.password?.takeIf { it.isNotEmpty() }
            return QrScanResult(
                rawValue = raw,
                displayText = ssid?.let { "Wi-Fi: $it" } ?: (barcode.displayValue ?: raw),
                type = QrPayloadType.WIFI,
                actionUri = null,
                wifiSsid = ssid,
                wifiPassword = pwd,
                detectedAtMs = nowMs
            )
        }

        if (barcode.valueType == Barcode.TYPE_URL) {
            val url = barcode.url?.url?.trim()?.takeIf { it.isNotEmpty() } ?: raw
            val safeUri = sanitizeActionUri(url)
            return QrScanResult(
                rawValue = raw,
                displayText = compactUrlDisplay(url),
                type = QrPayloadType.URL,
                actionUri = safeUri,
                detectedAtMs = nowMs
            )
        }

        return parseRawPayload(raw, nowMs)
    }

    fun parseRawPayload(rawInput: String, nowMs: Long = System.currentTimeMillis()): QrScanResult? {
        val raw = rawInput.trim()
        if (raw.isEmpty()) return null

        val lower = raw.lowercase()
        return when {
            lower.startsWith("http://") || lower.startsWith("https://") -> {
                QrScanResult(
                    rawValue = raw,
                    displayText = compactUrlDisplay(raw),
                    type = QrPayloadType.URL,
                    actionUri = sanitizeActionUri(raw),
                    detectedAtMs = nowMs
                )
            }
            lower.startsWith("wifi:") -> {
                val ssid = extractWifiField(raw, "S")
                val pwd = extractWifiField(raw, "P")
                QrScanResult(
                    rawValue = raw,
                    displayText = ssid?.let { "Wi-Fi: $it" } ?: raw,
                    type = QrPayloadType.WIFI,
                    actionUri = null,
                    wifiSsid = ssid,
                    wifiPassword = pwd,
                    detectedAtMs = nowMs
                )
            }
            lower.startsWith("mailto:") -> {
                val addr = raw.substringAfter(":").substringBefore("?")
                QrScanResult(
                    rawValue = raw,
                    displayText = addr.ifBlank { raw },
                    type = QrPayloadType.EMAIL,
                    actionUri = sanitizeActionUri(raw),
                    detectedAtMs = nowMs
                )
            }
            lower.startsWith("tel:") -> {
                QrScanResult(
                    rawValue = raw,
                    displayText = raw.substringAfter(":").ifBlank { raw },
                    type = QrPayloadType.PHONE,
                    actionUri = sanitizeActionUri(raw),
                    detectedAtMs = nowMs
                )
            }
            lower.startsWith("smsto:") || lower.startsWith("sms:") -> {
                QrScanResult(
                    rawValue = raw,
                    displayText = raw.substringAfter(":").substringBefore(":").ifBlank { raw },
                    type = QrPayloadType.SMS,
                    actionUri = null,
                    detectedAtMs = nowMs
                )
            }
            lower.startsWith("geo:") -> {
                QrScanResult(
                    rawValue = raw,
                    displayText = raw.substringAfter(":").substringBefore("?").ifBlank { raw },
                    type = QrPayloadType.GEO,
                    actionUri = sanitizeActionUri(raw),
                    detectedAtMs = nowMs
                )
            }
            else -> {
                QrScanResult(
                    rawValue = raw,
                    displayText = raw.replace('\n', ' '),
                    type = QrPayloadType.TEXT,
                    actionUri = null,
                    detectedAtMs = nowMs
                )
            }
        }
    }

    fun sanitizeActionUri(candidate: String?): String? {
        if (candidate.isNullOrBlank()) return null
        val parsed = runCatching { Uri.parse(candidate.trim()) }.getOrNull() ?: return null
        val scheme = parsed.scheme?.lowercase() ?: return null
        return if (scheme in ALLOWED_ACTION_SCHEMES) candidate.trim() else null
    }

    private fun compactUrlDisplay(url: String): String {
        return url
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .trimEnd('/')
            .ifBlank { url }
    }

    private fun extractWifiField(payload: String, fieldKey: String): String? {
        val body = payload.removePrefix("WIFI:").removePrefix("wifi:")
        val token = "$fieldKey:"
        var start = body.indexOf(token)
        while (start > 0 && body[start - 1] != ';') {
            start = body.indexOf(token, start + token.length)
        }
        if (start < 0) return null
        val valueStart = start + token.length
        val sb = StringBuilder()
        var i = valueStart
        while (i < body.length) {
            val ch = body[i]
            if (ch == '\\' && i + 1 < body.length) {
                sb.append(body[i + 1])
                i += 2
                continue
            }
            if (ch == ';') break
            sb.append(ch)
            i++
        }
        return sb.toString().takeIf { it.isNotEmpty() }
    }
}
