package io.docvault.app.domain.ai

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Generates clean, standardized, privacy-safe lowercase hyphenated filenames:
 * e.g., aadhaar-card-2026-12-03.jpg, bank-passbook-2026-12-03.jpg, electricity-bill-2026-12-03.pdf.
 * Never includes sensitive identifiers (account numbers, PAN, Aadhaar digits, OTPs, passwords).
 */
object SmartNamer {

    private val isoDateRegex = Regex("""\b(20\d{2}|19\d{2})[-/](0?[1-9]|1[0-2])[-/](0?[1-9]|[12]\d|3[01])\b""")
    private val dmyDateRegex = Regex("""\b(0?[1-9]|[12]\d|3[01])[-/](0?[1-9]|1[0-2])[-/](20\d{2}|19\d{2})\b""")
    private val monthNameRegex = Regex(
        """\b(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\s*,?\s*(20\d{2}|19\d{2})\b""",
        RegexOption.IGNORE_CASE
    )
    private val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun extractDocumentDateEpochMs(ocrText: String, zoneId: ZoneId = ZoneId.systemDefault()): Long? {
        isoDateRegex.find(ocrText)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return@let
            val mo = m.groupValues[2].toIntOrNull() ?: return@let
            val d = m.groupValues[3].toIntOrNull() ?: return@let
            runCatching { LocalDate.of(y, mo, d).atStartOfDay(zoneId).toInstant().toEpochMilli() }
                .getOrNull()?.let { return it }
        }

        dmyDateRegex.find(ocrText)?.let { m ->
            val d = m.groupValues[1].toIntOrNull() ?: return@let
            val mo = m.groupValues[2].toIntOrNull() ?: return@let
            val y = m.groupValues[3].toIntOrNull() ?: return@let
            runCatching { LocalDate.of(y, mo, d).atStartOfDay(zoneId).toInstant().toEpochMilli() }
                .getOrNull()?.let { return it }
        }

        monthNameRegex.find(ocrText)?.let { m ->
            val monthStr = m.groupValues[1].lowercase().take(3)
            val year = m.groupValues[2].toIntOrNull() ?: return@let
            val month = when (monthStr) {
                "jan" -> 1; "feb" -> 2; "mar" -> 3; "apr" -> 4
                "may" -> 5; "jun" -> 6; "jul" -> 7; "aug" -> 8
                "sep" -> 9; "oct" -> 10; "nov" -> 11; "dec" -> 12
                else -> return@let
            }
            return LocalDate.of(year, month, 1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        }

        return null
    }

    fun generateName(
        classification: ClassificationResult,
        detectedDateEpochMs: Long?,
        mimeType: String,
        originalFileName: String,
        fallbackNowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val ext = resolveExtension(mimeType, originalFileName)
        val sanitizedSlug = sanitizeTypeSlug(classification.documentType)

        val dateMs = detectedDateEpochMs ?: fallbackNowEpochMs
        val localDate = Instant.ofEpochMilli(dateMs).atZone(zoneId).toLocalDate()
        val formattedDate = localDate.format(dateFormatter)

        return "$sanitizedSlug-$formattedDate.$ext"
    }

    fun sanitizeTypeSlug(rawType: String): String {
        // Strip any long digit runs or ID-like tokens as a defense-in-depth safeguard
        val withoutNumbers = rawType.replace(Regex("""\b\d{4,}\b"""), "")
        return withoutNumbers
            .lowercase(Locale.ENGLISH)
            .replace(Regex("""[^a-z0-9]+"""), "-")
            .trim('-')
            .ifBlank { "document" }
    }

    fun appendDuplicateSuffix(filename: String, index: Int): String {
        if (index <= 1) return filename
        val dot = filename.lastIndexOf('.')
        return if (dot > 0) {
            val base = filename.substring(0, dot)
            val ext = filename.substring(dot)
            "$base-$index$ext"
        } else {
            "$filename-$index"
        }
    }

    private fun resolveExtension(mimeType: String, originalFileName: String): String {
        return when (mimeType.lowercase(Locale.ENGLISH)) {
            "application/pdf" -> "pdf"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/jpeg", "image/jpg" -> "jpg"
            else -> originalFileName.substringAfterLast('.', "jpg")
                .lowercase(Locale.ENGLISH)
                .takeIf { it.length in 2..5 && it.all(Char::isLetterOrDigit) }
                ?: "jpg"
        }
    }
}
