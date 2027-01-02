package com.kai.app.voice

import android.os.Bundle
import android.speech.SpeechRecognizer
import java.text.Normalizer

data class WakePhrase(val detected: Boolean, val command: String) {
    companion object {
        private val prefix = Regex(
            """^[\s¿¡"'“”«»]*(?:(?:oye|hola|hey|ey|eh)[\s,;:¿¡]+)?m[ií]\s*m[oó](?![\p{L}\p{N}_])""",
            RegexOption.IGNORE_CASE,
        )

        fun parse(text: String): WakePhrase {
            val composed = Normalizer.normalize(text, Normalizer.Form.NFC)
            val match = prefix.find(composed) ?: return WakePhrase(false, "")
            val command = composed.substring(match.range.last + 1)
                .trimStart { it.isWhitespace() || it in ",:.;!?¿¡“”«»\"—-" }
            return WakePhrase(true, command)
        }
    }
}

internal fun Bundle?.wakeTranscript(awaitingCommand: Boolean): String {
    val alternatives = this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
    val first = alternatives.firstOrNull().orEmpty()
    if (awaitingCommand || WakePhrase.parse(first).detected) return first
    return alternatives.drop(1).firstOrNull { WakePhrase.parse(it).detected } ?: first
}
