package io.docvault.app.domain.ai

/**
 * Abstraction for on-device OCR extraction.
 * Never transmits image or PDF bytes over the network.
 */
interface OcrEngine {
    suspend fun extractText(bytes: ByteArray, mimeType: String): String
}
