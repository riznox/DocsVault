package io.docvault.app.domain.ai

import io.docvault.app.data.db.DocumentWithCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class SmartSearchEngineTest {

    private val today = LocalDate.of(2026, 12, 2)

    private fun doc(
        id: String,
        title: String,
        categoryName: String,
        docType: String,
        ocr: String,
        date: LocalDate
    ): DocumentWithCategory {
        val ms = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        return DocumentWithCategory(
            id = id,
            title = title,
            originalFileName = title,
            categoryId = categoryName.lowercase(),
            categoryName = categoryName,
            subcategoryId = null,
            subcategoryName = null,
            documentType = docType,
            mimeType = "application/pdf",
            fileSizeBytes = 1024,
            encryptedFilePath = "/tmp/$id.enc",
            encryptedThumbPath = null,
            sha256Hash = id,
            textSimHash = 0L,
            ocrText = ocr,
            detectedDateEpochMs = ms,
            isFavorite = false,
            createdAt = ms,
            updatedAt = ms
        )
    }

    private val corpus = listOf(
        doc("1", "Aadhaar_Card_2026.jpg", "Identity", "Aadhaar Card", "UIDAI 1234 5678 9012", LocalDate.of(2026, 5, 10)),
        doc("2", "Electricity_Bill_November_2026.pdf", "Bills & Receipts", "Electricity Bill", "BESCOM 210 kWh", LocalDate.of(2026, 11, 15)),
        doc("3", "Electronics_Receipt_November_2026.pdf", "Bills & Receipts", "Electronics Receipt", "Laptop invoice paid", LocalDate.of(2026, 11, 20)),
        doc("4", "Educational_Certificate_2024.pdf", "Education", "Educational Certificate", "University Degree", LocalDate.of(2024, 6, 1)),
        doc("5", "Insurance_Policy_2026.pdf", "Insurance", "Insurance Policy", "Health policy premium", LocalDate.of(2026, 1, 5))
    )

    @Test
    fun `finds Aadhaar card from natural query`() {
        val matches = SmartSearchEngine.search("Find my Aadhaar card", corpus, today, ZoneOffset.UTC)
        assertEquals("1", matches.first().document.id)
    }

    @Test
    fun `shows electricity bills`() {
        val matches = SmartSearchEngine.search("Show my electricity bills", corpus, today, ZoneOffset.UTC)
        assertTrue(matches.any { it.document.id == "2" })
        assertEquals("2", matches.first().document.id)
    }

    @Test
    fun `finds receipt from last month`() {
        val matches = SmartSearchEngine.search("Find the receipt from last month", corpus, today, ZoneOffset.UTC)
        assertTrue(matches.any { it.document.id == "3" })
    }

    @Test
    fun `shows educational certificates`() {
        val matches = SmartSearchEngine.search("Show my educational certificates", corpus, today, ZoneOffset.UTC)
        assertEquals("4", matches.first().document.id)
    }

    @Test
    fun `finds documents related to insurance`() {
        val matches = SmartSearchEngine.search("Find documents related to insurance", corpus, today, ZoneOffset.UTC)
        assertEquals("5", matches.first().document.id)
    }
}
