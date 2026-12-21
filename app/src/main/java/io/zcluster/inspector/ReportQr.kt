package io.zcluster.inspector

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.Base64
import java.util.zip.GZIPOutputStream

/** Offline transport; each page is plain text, not a URL. No network, camera or storage. */
internal object ReportQr {
    const val CHUNK_SIZE = 640
    const val MAX_REPORT_BYTES = 512 * 1024
    fun pages(json: String): List<String> {
        val bytes = json.toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_REPORT_BYTES) { "Report too large for QR; use Save JSON." }
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
        val compressed = ByteArrayOutputStream()
        GZIPOutputStream(compressed).use { it.write(bytes) }
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(compressed.toByteArray())
        val chunks = encoded.chunked(CHUNK_SIZE)
        return chunks.mapIndexed { i, chunk -> "ZCQR1 $hash ${i + 1}/${chunks.size}\n$chunk" }
    }
    fun matrix(page: String): BitMatrix = QRCodeWriter().encode(
        page, BarcodeFormat.QR_CODE, 800, 800,
        mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
              EncodeHintType.MARGIN to 4, EncodeHintType.CHARACTER_SET to "UTF-8")
    )
}
