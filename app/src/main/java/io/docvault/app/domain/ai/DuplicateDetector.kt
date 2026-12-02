package io.docvault.app.domain.ai

import io.docvault.app.data.db.DocumentSimHashTuple

/**
 * Computes 64-bit SimHash over normalized OCR tokens for near-duplicate document detection,
 * complementing exact SHA-256 byte-level duplicate detection.
 */
object DuplicateDetector {
    private const val NEAR_DUPLICATE_MAX_HAMMING_DISTANCE = 5

    fun computeTextSimHash(text: String): Long {
        val tokens = text.lowercase()
            .split(Regex("""[^a-z0-9]+"""))
            .filter { it.length >= 2 }
        if (tokens.size < 4) return 0L

        val bitWeights = IntArray(64)
        for (token in tokens) {
            val h = fnv1a64(token)
            for (bit in 0 until 64) {
                if (((h ushr bit) and 1L) == 1L) {
                    bitWeights[bit]++
                } else {
                    bitWeights[bit]--
                }
            }
        }

        var simHash = 0L
        for (bit in 0 until 64) {
            if (bitWeights[bit] > 0) {
                simHash = simHash or (1L shl bit)
            }
        }
        return simHash
    }

    fun hammingDistance(a: Long, b: Long): Int {
        return java.lang.Long.bitCount(a xor b)
    }

    fun findNearDuplicate(
        candidateSimHash: Long,
        existing: List<DocumentSimHashTuple>
    ): DocumentSimHashTuple? {
        if (candidateSimHash == 0L) return null
        return existing
            .filter { it.textSimHash != 0L }
            .minByOrNull { hammingDistance(candidateSimHash, it.textSimHash) }
            ?.takeIf { hammingDistance(candidateSimHash, it.textSimHash) <= NEAR_DUPLICATE_MAX_HAMMING_DISTANCE }
    }

    private fun fnv1a64(input: String): Long {
        var hash = -3750763034362895579L // 0xcbf29ce484222325
        val prime = 1099511628211L
        for (ch in input) {
            hash = hash xor ch.code.toLong()
            hash *= prime
        }
        return hash
    }
}
