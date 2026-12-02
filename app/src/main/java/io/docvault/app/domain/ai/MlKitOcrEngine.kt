package io.docvault.app.domain.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import io.docvault.app.security.SafeLogger
import io.docvault.app.security.VaultCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume

/**
 * On-device OCR using bundled ML Kit Text Recognition (Latin).
 * For PDFs, renders up to the first 3 pages into bitmaps using Android PdfRenderer,
 * runs ML Kit locally, and securely wipes any temporary file immediately.
 */
class MlKitOcrEngine(private val context: Context) : OcrEngine {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    override suspend fun extractText(bytes: ByteArray, mimeType: String): String =
        withContext(Dispatchers.Default) {
            if (mimeType.equals("application/pdf", ignoreCase = true)) {
                extractPdfText(bytes)
            } else {
                extractImageText(bytes)
            }
        }

    private suspend fun extractImageText(bytes: ByteArray): String {
        val bitmap = decodeSampledBitmap(bytes, maxDimension = 1800) ?: return ""
        return try {
            recognizeBitmap(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    private suspend fun extractPdfText(bytes: ByteArray): String {
        val tempPdf = File(VaultCrypto.secureTempDir(context), "${UUID.randomUUID()}.pdf")
        return try {
            tempPdf.writeBytes(bytes)
            val pfd = ParcelFileDescriptor.open(tempPdf, ParcelFileDescriptor.MODE_READ_ONLY)
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val pageCount = minOf(renderer.pageCount, 3)
                    val sb = StringBuilder()
                    for (i in 0 until pageCount) {
                        renderer.openPage(i).use { page ->
                            val scale = 2
                            val width = (page.width * scale).coerceAtMost(2000)
                            val height = (page.height * scale).coerceAtMost(2800)
                            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            try {
                                Canvas(bmp).drawColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val pageText = recognizeBitmap(bmp)
                                if (pageText.isNotBlank()) {
                                    sb.appendLine(pageText)
                                }
                            } finally {
                                bmp.recycle()
                            }
                        }
                    }
                    sb.toString().trim()
                }
            }
        } catch (e: Exception) {
            SafeLogger.w("OcrEngine", "PDF OCR failed: ${e.javaClass.simpleName}")
            ""
        } finally {
            VaultCrypto.secureWipeFile(tempPdf)
        }
    }

    private suspend fun recognizeBitmap(bitmap: Bitmap): String =
        suspendCancellableCoroutine { cont ->
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(inputImage)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result.text.orEmpty())
                }
                .addOnFailureListener { e ->
                    SafeLogger.w("OcrEngine", "ML Kit OCR error: ${e.javaClass.simpleName}")
                    if (cont.isActive) cont.resume("")
                }
        }

    private fun decodeSampledBitmap(bytes: ByteArray, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sampleSize = 1
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxSide / sampleSize > maxDimension) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }
}
