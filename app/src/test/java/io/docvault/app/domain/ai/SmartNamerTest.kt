package io.docvault.app.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class SmartNamerTest {

    @Test
    fun `generates lowercase hyphenated bank passbook filename`() {
        val fallbackMs = LocalDate.of(2026, 12, 3).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val classification = ClassificationResult("financial", "Banking & Statements", "Bank Passbook", 0.9f)

        val name = SmartNamer.generateName(
            classification = classification,
            detectedDateEpochMs = null,
            mimeType = "image/jpeg",
            originalFileName = "IMG_9911.jpg",
            fallbackNowEpochMs = fallbackMs,
            zoneId = ZoneOffset.UTC
        )
        assertEquals("bank-passbook-2026-12-03.jpg", name)
    }

    @Test
    fun `prefers detected document date in ISO format`() {
        val ocr = "Electricity Bill\nDate: 2026-12-03\nTotal: 1420"
        val detectedDate = SmartNamer.extractDocumentDateEpochMs(ocr, ZoneOffset.UTC)
        assertNotNull(detectedDate)

        val classification = ClassificationResult("bills_receipts", "Utility Bills", "Electricity Bill", 0.95f)
        val name = SmartNamer.generateName(
            classification = classification,
            detectedDateEpochMs = detectedDate,
            mimeType = "application/pdf",
            originalFileName = "bill.pdf",
            zoneId = ZoneOffset.UTC
        )
        assertEquals("electricity-bill-2026-12-03.pdf", name)
    }

    @Test
    fun `strips sensitive long digit sequences from filename`() {
        val slug = SmartNamer.sanitizeTypeSlug("Aadhaar Card 123456789012")
        assertEquals("aadhaar-card", slug)
        assertFalse(slug.contains("1234"))
    }

    @Test
    fun `appends duplicate suffix cleanly before extension`() {
        assertEquals("aadhaar-card-2026-12-03-2.jpg", SmartNamer.appendDuplicateSuffix("aadhaar-card-2026-12-03.jpg", 2))
        assertEquals("pan-card-2026-12-03-3.pdf", SmartNamer.appendDuplicateSuffix("pan-card-2026-12-03.pdf", 3))
    }
}
