package com.kai.app.voice

import org.junit.Assert.*
import org.junit.Test

class WakePhraseTest {
    @Test fun activatesOnNameAndPreservesTheNaturalTask() {
        assertEquals(WakePhrase(true, ""), WakePhrase.parse("Mimo"))
        assertEquals(WakePhrase(true, "Abre la música y busca jazz"), WakePhrase.parse("Mimo, Abre la música y busca jazz"))
        assertEquals(WakePhrase(true, "escribe un mensaje"), WakePhrase.parse("oye Mimo: escribe un mensaje"))
        assertEquals(WakePhrase(true, "ayúdame"), WakePhrase.parse("  Mímo, ayúdame"))
    }
    @Test fun acceptsSplitTranscriptionAndAccents() {
        assertEquals(WakePhrase(true, "busca una canción"), WakePhrase.parse("mi mo busca una canción"))
        assertTrue(WakePhrase.parse("Mimó").detected)
        assertEquals(WakePhrase(true, "Abre Fotos"), WakePhrase.parse("¿Oye, Mimo? Abre Fotos"))
        assertEquals(WakePhrase(true, "Abre Fotos"), WakePhrase.parse("¿Hey, mi mo? Abre Fotos"))
    }
    @Test fun ignoresOtherWordsAndSpeechWithoutTheWakeName() {
        for (text in listOf("mimosa", "mimos", "abrir correo", "necesito mimo", "")) assertFalse(text, WakePhrase.parse(text).detected)
    }
}
