package io.docvault.app.domain.ai

import io.docvault.app.data.db.DocumentSimHashTuple
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DuplicateDetectorTest {

    @Test
    fun `detects near-duplicate OCR text with minor OCR noise`() {
        val text1 = "BESCOM Electricity Bill Consumer Number 44556677 Units Consumed 185 kWh Billing Period November 2026 Total Amount 1420"
        val text2 = "BESCOM Electricity Bill Consumer Number 44556677 Units Consumed 185 kWh Billing Period November 2026 Total Amount 142O"

        val h1 = DuplicateDetector.computeTextSimHash(text1)
        val h2 = DuplicateDetector.computeTextSimHash(text2)

        val match = DuplicateDetector.findNearDuplicate(
            h2,
            listOf(DocumentSimHashTuple("id-1", "Electricity_Bill_November_2026.pdf", h1))
        )
        assertNotNull(match)
        assertEquals("id-1", match?.id)
    }

    @Test
    fun `does not match unrelated documents`() {
        val text1 = "BESCOM Electricity Bill Consumer Number 44556677 Units Consumed 185 kWh Billing Period November 2026"
        val text2 = "National Institute of Technology Bachelor of Technology Degree Certificate Convocation 2024"

        val h1 = DuplicateDetector.computeTextSimHash(text1)
        val h2 = DuplicateDetector.computeTextSimHash(text2)

        val match = DuplicateDetector.findNearDuplicate(
            h2,
            listOf(DocumentSimHashTuple("id-1", "Electricity_Bill_November_2026.pdf", h1))
        )
        assertNull(match)
    }
}
