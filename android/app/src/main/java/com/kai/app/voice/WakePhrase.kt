package com.kai.app.voice

import java.text.Normalizer
import java.util.Locale

data class WakePhrase(val detected: Boolean, val command: String) {
    companion object {
        fun parse(text: String): WakePhrase {
            val normalized = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
            val match = Regex("^\\s*(?:(?:oye|hola)\\s+)?(?:mimo|mi\\s+mo)(?=\\b|[,:.!?])").find(normalized)
                ?: return WakePhrase(false, "")
            // Accented characters may occupy different normalized offsets. Consume words in original text.
            val original = Regex("^\\s*(?:(?:oye|hola)\\s+)?(?:m[ií]m[oó]|mi\\s+mo)(?=\\b|[,:.!?])", RegexOption.IGNORE_CASE).find(text)
                ?: return WakePhrase(false, "")
            return WakePhrase(match.range.first == 0, text.substring(original.range.last + 1).trimStart(' ', ',', ':', '.', '!', '?'))
        }
    }
}
