package io.docvault.app.domain.ai

import io.docvault.app.data.db.DocumentWithCategory
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId

data class SearchMatch(
    val document: DocumentWithCategory,
    val score: Float,
    val matchReason: String
)

/**
 * On-device natural-language document search engine.
 * Parses conversational queries ("Find my Aadhaar card", "Show my electricity bills",
 * "Find the receipt from last month", "Show my educational certificates",
 * "Find documents related to insurance") locally without any external network call.
 */
object SmartSearchEngine {

    private val stopWords = setOf(
        "find", "show", "get", "open", "search", "for", "my", "me", "the", "a", "an",
        "documents", "document", "docs", "doc", "files", "file", "papers", "paper",
        "related", "to", "about", "from", "in", "on", "of", "with", "all", "please"
    )

    private val synonymGroups: Map<String, List<String>> = mapOf(
        "aadhar" to listOf("aadhaar", "uidai"),
        "aadhaar" to listOf("aadhar", "uidai"),
        "license" to listOf("licence", "driving"),
        "licence" to listOf("license", "driving"),
        "electricity" to listOf("power", "kwh", "bescom", "meter", "utility"),
        "bills" to listOf("bill", "invoice", "receipt", "utility"),
        "bill" to listOf("bills", "invoice", "receipt", "utility"),
        "receipts" to listOf("receipt", "invoice", "purchase"),
        "receipt" to listOf("receipts", "invoice", "purchase"),
        "educational" to listOf("education", "certificate", "certificates", "degree", "marksheet", "diploma", "university"),
        "certificates" to listOf("certificate", "education", "degree", "diploma"),
        "certificate" to listOf("certificates", "education", "degree", "diploma"),
        "insurance" to listOf("policy", "premium", "health", "life", "motor"),
        "medical" to listOf("prescription", "lab", "hospital", "doctor", "diagnostic"),
        "bank" to listOf("banking", "statement", "passbook", "financial", "ifsc"),
        "tax" to listOf("pan", "itr", "financial", "income"),
        "property" to listOf("deed", "lease", "rent", "agreement"),
        "travel" to listOf("flight", "ticket", "boarding", "passport", "visa")
    )

    private data class DateWindow(
        val startEpochMs: Long,
        val endEpochMs: Long,
        val label: String
    )

    fun search(
        query: String,
        documents: List<DocumentWithCategory>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<SearchMatch> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return documents.map { SearchMatch(it, 1f, "") }
        }

        val lower = trimmed.lowercase()
        val dateWindow = extractDateWindow(lower, today, zoneId)
        val rawTokens = lower
            .replace("last month", " ")
            .replace("this month", " ")
            .replace("last year", " ")
            .replace("this year", " ")
            .split(Regex("""[^a-z0-9]+"""))
            .filter { it.isNotBlank() && it !in stopWords }

        val expandedTerms = rawTokens.map { token ->
            val syns = synonymGroups[token].orEmpty()
            listOf(token) + syns
        }

        val results = mutableListOf<SearchMatch>()

        for (doc in documents) {
            val docDateMs = doc.detectedDateEpochMs ?: doc.createdAt
            if (dateWindow != null && (docDateMs < dateWindow.startEpochMs || docDateMs > dateWindow.endEpochMs)) {
                continue
            }

            if (expandedTerms.isEmpty() && dateWindow != null) {
                results += SearchMatch(doc, 10f, "Matched ${dateWindow.label}")
                continue
            }

            val titleLower = doc.title.lowercase()
            val typeLower = doc.documentType.lowercase()
            val catLower = doc.categoryName.lowercase()
            val subLower = doc.subcategoryName?.lowercase().orEmpty()
            val ocrLower = doc.ocrText.lowercase()

            var score = 0f
            val matchedReasons = linkedSetOf<String>()

            for (group in expandedTerms) {
                var groupBest = 0f
                for (term in group) {
                    when {
                        typeLower.contains(term) -> {
                            groupBest = maxOf(groupBest, 12f)
                            matchedReasons += "Type: ${doc.documentType}"
                        }
                        titleLower.contains(term) -> {
                            groupBest = maxOf(groupBest, 10f)
                            matchedReasons += "Title match"
                        }
                        catLower.contains(term) || subLower.contains(term) -> {
                            groupBest = maxOf(groupBest, 8f)
                            matchedReasons += "Category: ${doc.categoryName}"
                        }
                        ocrLower.contains(term) -> {
                            groupBest = maxOf(groupBest, 5f)
                            matchedReasons += "Content match"
                        }
                    }
                }
                score += groupBest
            }

            if (dateWindow != null && score > 0f) {
                score += 4f
                matchedReasons += dateWindow.label
            }

            if (score > 0f) {
                results += SearchMatch(
                    document = doc,
                    score = score,
                    matchReason = matchedReasons.take(2).joinToString(" • ")
                )
            }
        }

        return results.sortedWith(
            compareByDescending<SearchMatch> { it.score }
                .thenByDescending { it.document.createdAt }
        )
    }

    private fun extractDateWindow(
        lowerQuery: String,
        today: LocalDate,
        zoneId: ZoneId
    ): DateWindow? {
        if (lowerQuery.contains("last month")) {
            val ym = YearMonth.from(today).minusMonths(1)
            return monthWindow(ym, "Last month", zoneId)
        }
        if (lowerQuery.contains("this month")) {
            val ym = YearMonth.from(today)
            return monthWindow(ym, "This month", zoneId)
        }
        if (lowerQuery.contains("last year")) {
            val year = today.year - 1
            return yearWindow(year, "Last year", zoneId)
        }
        if (lowerQuery.contains("this year")) {
            return yearWindow(today.year, "This year", zoneId)
        }

        for (month in Month.entries) {
            val full = month.name.lowercase()
            val short = full.take(3)
            if (Regex("""\b($full|$short)\b""").containsMatchIn(lowerQuery)) {
                val yearMatch = Regex("""\b(20\d{2})\b""").find(lowerQuery)
                val year = yearMatch?.groupValues?.get(1)?.toIntOrNull() ?: today.year
                return monthWindow(YearMonth.of(year, month), "${full.replaceFirstChar { it.uppercase() }} $year", zoneId)
            }
        }

        return null
    }

    private fun monthWindow(ym: YearMonth, label: String, zoneId: ZoneId): DateWindow {
        val start = ym.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val end = ym.atEndOfMonth().plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1
        return DateWindow(start, end, label)
    }

    private fun yearWindow(year: Int, label: String, zoneId: ZoneId): DateWindow {
        val start = LocalDate.of(year, 1, 1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val end = LocalDate.of(year + 1, 1, 1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1
        return DateWindow(start, end, label)
    }
}
