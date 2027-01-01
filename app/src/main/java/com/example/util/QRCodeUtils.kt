package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.QrPayload
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom

object QRCodeUtils {
    private val secureRandom = SecureRandom()

    /** Generates a cryptographically random 256-bit token encoded as 64 lowercase hex characters. */
    fun generateSecureToken(): String {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /** Computes lowercase hex SHA-256 hash matching Firestore security rules regex ^[a-f0-9]{64}$. */
    fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun buildQrPayloadJson(payload: QrPayload): String {
        return JSONObject()
            .put("v", 1)
            .put("sid", payload.sessionId)
            .put("tok", payload.token)
            .put("cid", payload.classId)
            .put("cls", payload.className)
            .put("sub", payload.subjectName)
            .put("tid", payload.teacherId)
            .toString()
    }

    fun parseQrPayload(raw: String): QrPayload? {
        return try {
            val trimmed = raw.trim()
            if (!trimmed.startsWith("{")) return null
            val obj = JSONObject(trimmed)
            val sid = obj.optString("sid").trim()
            val tok = obj.optString("tok").trim()
            val cid = obj.optString("cid").trim()
            val cls = obj.optString("cls").trim()
            val sub = obj.optString("sub").trim()
            val tid = obj.optString("tid").trim()
            if (sid.isEmpty() || tok.length < 32 || cid.isEmpty() || cls.length < 2 || sub.length < 2 || tid.isEmpty()) {
                null
            } else {
                QrPayload(
                    sessionId = sid,
                    token = tok,
                    classId = cid,
                    className = cls,
                    subjectName = sub,
                    teacherId = tid
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 720): Bitmap {
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 1
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        val darkColor = Color.rgb(15, 23, 42) // Slate 900 crisp contrast
        val lightColor = Color.WHITE
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (matrix.get(x, y)) darkColor else lightColor
            }
        }
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }
}
