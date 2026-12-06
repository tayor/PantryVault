package app.pantryvault.android.domain

/**
 * Normalizes scanned barcodes and generates lookup candidates to handle
 * UPC-A (12 digits) vs EAN-13 (leading-zero 13 digits) variance across decoders.
 */
object BarcodeNormalizer {

    fun clean(raw: String): String = raw.trim()

    fun lookupCandidates(raw: String): List<String> {
        val cleaned = clean(raw)
        if (cleaned.isEmpty()) return emptyList()
        val candidates = linkedSetOf(cleaned)
        if (cleaned.all { it.isDigit() }) {
            when (cleaned.length) {
                12 -> candidates.add("0$cleaned")
                13 -> if (cleaned.startsWith("0")) {
                    candidates.add(cleaned.substring(1))
                }
            }
        }
        return candidates.toList()
    }
}
