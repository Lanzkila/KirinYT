package com.kirinyt.app.database.repository

/**
 * Custom Home feed sources are stored as one source per line.
 * Keeping the existing preference key and accepting a single line preserves old settings.
 */
internal object CustomHomeFeedSources {
    fun parse(rawValue: String?): List<String> =
        rawValue.orEmpty()
            .lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .distinct()
            .toList()

    fun signature(rawValue: String?): String =
        parse(rawValue).joinToString("\n")
}
