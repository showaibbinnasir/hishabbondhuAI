package com.example.data.repository

import com.example.platform.normalizeNfc
/**
 * Normalizes customer/supplier names so that "করিম ভাই", "করিম" and "Karim bhai"
 * style variations used in voice entry match the same ledger card.
 */
object NameMatcher {
    private val honorifics = setOf(
        "ভাই", "ভাইয়া", "ভাইয়ের", "ভাইকে", "সাহেব", "সাহেবের", "সাহেবকে",
        "আপা", "আপু", "ভাবী", "ভাবি", "মামা", "চাচা", "খালা", "দাদা", "দিদি", "বাবু",
        "bhai", "vai", "saheb", "sahib", "apa", "apu", "mr", "mrs", "md", "মোঃ", "মো", "মোহাম্মদ"
    )

    fun normalize(name: String): String =
        normalizeNfc(name).lowercase()
            .replace(Regex("[.,।:;'\"()\\-]"), " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() && it !in honorifics }
            .joinToString(" ")
            .trim()
}
