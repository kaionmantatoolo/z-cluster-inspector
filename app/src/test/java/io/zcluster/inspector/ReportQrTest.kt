package io.zcluster.inspector

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.Base64
import java.util.zip.GZIPInputStream

class ReportQrTest {
    @Test fun multiPageRoundTrip() {
        val random = java.util.Random(19)
        val json = "{\"text\":\"香港 " + (0 until 5000).map { ('a'.code + random.nextInt(26)).toChar() }.joinToString("") + "\"}"
        val pages = ReportQr.pages(json)
        assertTrue(pages.size > 1)
        val payload = pages.joinToString("") { it.substringAfter('\n') }
        val restored = GZIPInputStream(ByteArrayInputStream(Base64.getUrlDecoder().decode(payload))).bufferedReader(Charsets.UTF_8).use { it.readText() }
        assertEquals(json, restored)
        val matrix = ReportQr.matrix(pages.first())
        val pixels = IntArray(matrix.width * matrix.height) { i -> if (matrix[i % matrix.width, i / matrix.width]) 0xff000000.toInt() else 0xffffffff.toInt() }
        val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(matrix.width, matrix.height, pixels)))
        assertEquals(pages.first(), QRCodeReader().decode(bitmap).text)
    }

    @Test(expected = IllegalArgumentException::class)
    fun oversizedReportRejected() {
        ReportQr.pages("a".repeat(ReportQr.MAX_REPORT_BYTES + 1))
    }
}
