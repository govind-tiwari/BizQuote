package com.example.data

/** Next quotation or invoice number, based on the numbers that exist and not on how many there are. */
object DocumentNumbering {
    private val TRAILING_NUMBER_REGEX = Regex("^(.*?)(\\d+)$")
    private val YEARLY_STEM_REGEX = Regex("\\d{4}-$")

    private fun split(number: String): Pair<String, String>? =
        TRAILING_NUMBER_REGEX.find(number.trim())?.destructured?.let { (stem, digits) -> stem to digits }

    fun next(existingNewestFirst: List<String>, prefix: String, year: Int): String {
        val defaultStem = "$prefix$year-"
        val newestStem = existingNewestFirst.firstOrNull { it.isNotBlank() }?.let { split(it) }?.first.orEmpty()
        // A stem such as "2026-27/" is the user's own series, so continue it
        val stem = if (newestStem.isNotBlank() && !YEARLY_STEM_REGEX.containsMatchIn(newestStem)) newestStem else defaultStem
        val highest = existingNewestFirst.mapNotNull { split(it) }
            .filter { (existingStem, digits) ->
                existingStem.equals(stem, ignoreCase = true) && digits.toLongOrNull()?.let { it < Long.MAX_VALUE } == true
            }
            .maxByOrNull { (_, digits) -> digits.toLong() }
            ?.second
            ?: return "${stem}001"
        return stem + (highest.toLong() + 1).toString().padStart(highest.length, '0')
    }

    fun isDuplicate(number: String, existing: List<String>): Boolean =
        number.isNotBlank() && existing.any { it.trim().equals(number.trim(), ignoreCase = true) }
}
