package io.docvault.app.domain.ai

data class ClassificationResult(
    val categoryId: String,
    val subcategoryName: String,
    val documentType: String,
    val confidence: Float
)

/**
 * Deterministic, 100% offline document classifier combining regex patterns
 * (for structured IDs like Aadhaar, PAN, Passport) and weighted keyword scoring.
 */
object DocumentClassifier {

    private data class Rule(
        val categoryId: String,
        val subcategoryName: String,
        val documentType: String,
        val strongRegexes: List<Regex> = emptyList(),
        val keywords: Map<String, Int>
    )

    private val aadhaarPattern = Regex("""\b\d{4}\s?\d{4}\s?\d{4}\b""")
    private val panPattern = Regex("""\b[A-Z]{5}[0-9]{4}[A-Z]\b""")
    private val ifscPattern = Regex("""\b[A-Z]{4}0[A-Z0-9]{6}\b""")
    private val gstinPattern = Regex("""\b\d{2}[A-Z]{5}\d{4}[A-Z][A-Z\d]Z[A-Z\d]\b""")

    private val rules = listOf(
        Rule(
            categoryId = "identity",
            subcategoryName = "Government ID",
            documentType = "Aadhaar Card",
            strongRegexes = listOf(aadhaarPattern),
            keywords = mapOf(
                "aadhaar" to 10, "aadhar" to 10, "uidai" to 10,
                "unique identification" to 8, "government of india" to 3,
                "enrolment" to 4, "vid" to 3, "dob" to 2
            )
        ),
        Rule(
            categoryId = "financial",
            subcategoryName = "Tax Documents",
            documentType = "PAN Card",
            strongRegexes = listOf(panPattern),
            keywords = mapOf(
                "permanent account number" to 10, "income tax department" to 10,
                "pan" to 5, "govt of india" to 2
            )
        ),
        Rule(
            categoryId = "identity",
            subcategoryName = "Government ID",
            documentType = "Driving Licence",
            keywords = mapOf(
                "driving licence" to 10, "driving license" to 10,
                "dl no" to 8, "motor vehicles" to 6, "transport department" to 6,
                "valid till" to 3, "lmv" to 4, "mcwg" to 4
            )
        ),
        Rule(
            categoryId = "identity",
            subcategoryName = "Government ID",
            documentType = "Voter ID",
            keywords = mapOf(
                "election commission" to 10, "elector" to 8,
                "epic" to 7, "voter" to 8, "electoral" to 7
            )
        ),
        Rule(
            categoryId = "identity",
            subcategoryName = "Passport & Visas",
            documentType = "Passport",
            keywords = mapOf(
                "passport" to 10, "republic of india" to 4,
                "nationality" to 4, "place of issue" to 5, "p<ind" to 10
            )
        ),
        Rule(
            categoryId = "financial",
            subcategoryName = "Tax Documents",
            documentType = "Tax Return",
            keywords = mapOf(
                "income tax return" to 10, "itr" to 7, "assessment year" to 8,
                "form 16" to 9, "tds" to 6, "taxable income" to 7
            )
        ),
        Rule(
            categoryId = "financial",
            subcategoryName = "Banking & Statements",
            documentType = "Bank Passbook",
            strongRegexes = listOf(ifscPattern),
            keywords = mapOf(
                "passbook" to 12, "bank passbook" to 12, "account holder" to 5,
                "branch" to 4, "ifsc" to 6, "cif" to 5, "micr" to 5
            )
        ),
        Rule(
            categoryId = "financial",
            subcategoryName = "Banking & Statements",
            documentType = "Bank Statement",
            strongRegexes = listOf(ifscPattern),
            keywords = mapOf(
                "account statement" to 10, "bank statement" to 10,
                "ifsc" to 6, "account number" to 5, "opening balance" to 7,
                "closing balance" to 7, "debit" to 3, "credit" to 3
            )
        ),
        Rule(
            categoryId = "education",
            subcategoryName = "Certificates & Degrees",
            documentType = "Educational Certificate",
            keywords = mapOf(
                "university" to 6, "degree" to 7, "bachelor" to 7, "master" to 6,
                "diploma" to 8, "certificate" to 5, "convocation" to 8,
                "institute of technology" to 7, "graduated" to 6
            )
        ),
        Rule(
            categoryId = "education",
            subcategoryName = "Marksheets & Transcripts",
            documentType = "Marksheet",
            keywords = mapOf(
                "marksheet" to 10, "marks sheet" to 10, "transcript" to 9,
                "cgpa" to 8, "sgpa" to 8, "grade" to 4, "semester" to 6, "examination" to 5
            )
        ),
        Rule(
            categoryId = "medical",
            subcategoryName = "Prescriptions",
            documentType = "Medical Prescription",
            keywords = mapOf(
                "prescription" to 10, "rx" to 7, "tablet" to 5, "capsule" to 5,
                "dosage" to 6, "clinic" to 5, "hospital" to 4, "dr." to 5, "patient" to 5
            )
        ),
        Rule(
            categoryId = "medical",
            subcategoryName = "Lab Reports & Records",
            documentType = "Lab Report",
            keywords = mapOf(
                "pathology" to 9, "diagnostic" to 8, "lab report" to 10,
                "hemoglobin" to 8, "blood test" to 9, "reference range" to 8,
                "specimen" to 7, "radiology" to 8, "mri" to 6, "x-ray" to 6
            )
        ),
        Rule(
            categoryId = "bills_receipts",
            subcategoryName = "Utility Bills",
            documentType = "Electricity Bill",
            keywords = mapOf(
                "electricity" to 10, "power" to 4, "kwh" to 9, "units consumed" to 9,
                "meter no" to 8, "consumer no" to 7, "billing period" to 5,
                "bescom" to 10, "tata power" to 10, "msedcl" to 10
            )
        ),
        Rule(
            categoryId = "bills_receipts",
            subcategoryName = "Utility Bills",
            documentType = "Utility Bill",
            keywords = mapOf(
                "water bill" to 10, "gas bill" to 10, "broadband" to 8,
                "internet bill" to 9, "mobile bill" to 9, "postpaid" to 7,
                "due date" to 4, "bill amount" to 5
            )
        ),
        Rule(
            categoryId = "bills_receipts",
            subcategoryName = "Shopping",
            documentType = "Electronics Receipt",
            strongRegexes = listOf(gstinPattern),
            keywords = mapOf(
                "electronics" to 7, "laptop" to 6, "smartphone" to 6, "warranty" to 6,
                "serial no" to 6, "tax invoice" to 7, "receipt" to 5, "gstin" to 5
            )
        ),
        Rule(
            categoryId = "bills_receipts",
            subcategoryName = "Shopping",
            documentType = "Shopping Receipt",
            strongRegexes = listOf(gstinPattern),
            keywords = mapOf(
                "receipt" to 8, "invoice" to 8, "subtotal" to 7, "grand total" to 7,
                "total" to 3, "gst" to 4, "cgst" to 5, "sgst" to 5, "paid" to 3, "shopping" to 8
            )
        ),
        Rule(
            categoryId = "insurance",
            subcategoryName = "Health & Life",
            documentType = "Insurance Document",
            keywords = mapOf(
                "insurance" to 9, "policy no" to 9, "policy number" to 9,
                "sum assured" to 9, "premium" to 7, "nominee" to 5,
                "health insurance" to 10, "life insurance" to 10, "lic" to 6
            )
        ),
        Rule(
            categoryId = "insurance",
            subcategoryName = "Vehicle & Asset",
            documentType = "Vehicle Insurance",
            keywords = mapOf(
                "motor insurance" to 10, "vehicle insurance" to 10,
                "chassis no" to 8, "engine no" to 8, "idv" to 7, "third party" to 6
            )
        ),
        Rule(
            categoryId = "property",
            subcategoryName = "Deeds & Agreements",
            documentType = "Property Document",
            keywords = mapOf(
                "sale deed" to 10, "lease agreement" to 10, "rental agreement" to 10,
                "rent agreement" to 10, "stamp duty" to 8, "registration" to 5,
                "landlord" to 7, "tenant" to 7, "property" to 5
            )
        ),
        Rule(
            categoryId = "travel",
            subcategoryName = "Tickets & Boarding",
            documentType = "Travel Document",
            keywords = mapOf(
                "boarding pass" to 10, "pnr" to 9, "flight" to 7, "itinerary" to 8,
                "departure" to 6, "arrival" to 6, "irctc" to 9, "airline" to 7, "visa" to 7
            )
        )
    )

    fun classify(ocrText: String, originalFileName: String = ""): ClassificationResult {
        val combined = buildString {
            append(ocrText)
            if (originalFileName.isNotBlank()) {
                append(' ')
                append(originalFileName.replace('_', ' ').replace('-', ' '))
            }
        }
        val lower = combined.lowercase()

        var bestRule: Rule? = null
        var bestScore = 0

        for (rule in rules) {
            var score = 0
            for (regex in rule.strongRegexes) {
                if (regex.containsMatchIn(combined)) {
                    score += 8
                }
            }
            for ((keyword, weight) in rule.keywords) {
                if (lower.contains(keyword)) {
                    score += weight
                }
            }
            if (score > bestScore) {
                bestScore = score
                bestRule = rule
            }
        }

        if (bestRule == null || bestScore < 6) {
            return ClassificationResult(
                categoryId = "others",
                subcategoryName = "Uncategorized",
                documentType = "Document",
                confidence = 0.25f
            )
        }

        val confidence = (bestScore.toFloat() / 22f).coerceIn(0.45f, 0.99f)
        return ClassificationResult(
            categoryId = bestRule.categoryId,
            subcategoryName = bestRule.subcategoryName,
            documentType = bestRule.documentType,
            confidence = confidence
        )
    }
}
