package io.docvault.app.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentClassifierTest {

    @Test
    fun `classifies Aadhaar card from OCR text`() {
        val ocr = "Government of India\nUnique Identification Authority of India\nAadhaar\n1234 5678 9012\nDOB: 01/01/1995"
        val result = DocumentClassifier.classify(ocr, "IMG_20261201.jpg")
        assertEquals("identity", result.categoryId)
        assertEquals("Government ID", result.subcategoryName)
        assertEquals("Aadhaar Card", result.documentType)
        assertTrue(result.confidence >= 0.7f)
    }

    @Test
    fun `classifies PAN card from OCR text and pattern`() {
        val ocr = "INCOME TAX DEPARTMENT\nGOVT OF INDIA\nPermanent Account Number\nABCDE1234F"
        val result = DocumentClassifier.classify(ocr)
        assertEquals("financial", result.categoryId)
        assertEquals("Tax Documents", result.subcategoryName)
        assertEquals("PAN Card", result.documentType)
    }

    @Test
    fun `classifies bank passbook from OCR text`() {
        val ocr = "State Bank Passbook\nAccount Holder Name\nIFSC: SBIN0001234\nBranch: Main"
        val result = DocumentClassifier.classify(ocr)
        assertEquals("financial", result.categoryId)
        assertEquals("Bank Passbook", result.documentType)
    }

    @Test
    fun `classifies electricity bill`() {
        val ocr = "BESCOM Electricity Bill\nConsumer No: 99887766\nUnits Consumed: 210 kWh\nBilling Period: November 2026"
        val result = DocumentClassifier.classify(ocr)
        assertEquals("bills_receipts", result.categoryId)
        assertEquals("Electricity Bill", result.documentType)
    }

    @Test
    fun `classifies shopping receipt`() {
        val ocr = "Shopping Receipt\nTax Invoice\nSubtotal: 1200\nGrand Total: 1416\nPaid"
        val result = DocumentClassifier.classify(ocr)
        assertEquals("bills_receipts", result.categoryId)
        assertEquals("Shopping", result.subcategoryName)
        assertEquals("Shopping Receipt", result.documentType)
    }

    @Test
    fun `classifies educational certificate`() {
        val ocr = "National Institute of Technology\nBachelor of Technology Degree Certificate\nConvocation 2024"
        val result = DocumentClassifier.classify(ocr)
        assertEquals("education", result.categoryId)
        assertEquals("Educational Certificate", result.documentType)
    }

    @Test
    fun `classifies insurance document`() {
        val ocr = "Star Health Insurance\nPolicy Number: POL-99182\nSum Assured: 1000000\nAnnual Premium: 14500"
        val result = DocumentClassifier.classify(ocr)
        assertEquals("insurance", result.categoryId)
        assertEquals("Insurance Document", result.documentType)
    }

    @Test
    fun `falls back to others with low confidence for unknown text`() {
        val result = DocumentClassifier.classify("Random note without keywords", "note.jpg")
        assertEquals("others", result.categoryId)
        assertEquals("Document", result.documentType)
        assertTrue(result.confidence < 0.55f)
    }
}
