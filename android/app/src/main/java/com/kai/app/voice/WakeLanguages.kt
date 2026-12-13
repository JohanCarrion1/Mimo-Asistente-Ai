package com.kai.app.voice

import java.util.Locale

/** Android recognition uses BCP 47 tags independently of the text-to-speech voice. */
internal object WakeLanguages {
    private val defaults = listOf("es-MX", "es-US", "es-ES", "es-419", "es")

    fun spanishTag(tag: String): String? =
        Locale.forLanguageTag(tag.trim().replace('_', '-'))
            .takeIf { it.language == "es" }
            ?.toLanguageTag()

    fun candidates(device: Locale, lastWorking: String?): List<String> =
        (listOfNotNull(lastWorking?.let(::spanishTag), spanishTag(device.toLanguageTag())) + defaults).distinct()

    fun installedFirst(available: List<String>, preferred: List<String>): List<String> {
        val spanish = available.mapNotNull(::spanishTag).distinct()
        return preferred.filter { it in spanish } + spanish.filterNot { it in preferred }
    }
}
