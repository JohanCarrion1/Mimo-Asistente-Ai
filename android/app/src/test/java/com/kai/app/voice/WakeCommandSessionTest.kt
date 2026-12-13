package com.kai.app.voice

import com.kai.app.voice.WakeCommandSession.Update
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WakeCommandSessionTest {
    @Test fun opensOnPartialAndSendsOnlyTheFinalCommand() {
        val session = WakeCommandSession()
        assertNull(session.transcript("Abre mi agenda", final = false))
        assertEquals(Update.Preview(""), session.transcript("Mimo", final = false))
        assertEquals(Update.Preview("abre"), session.transcript("Mimo, abre", final = false))
        assertEquals(Update.Send("abre la agenda"), session.transcript("Mimo, abre la agenda", final = true))
        assertNull(session.transcript("abre la agenda", final = true))
    }

    @Test fun acceptsAFollowUpOnlyAfterTheNameWasConfirmed() {
        val session = WakeCommandSession()
        assertEquals(Update.AwaitCommand, session.transcript("Mimo", final = true))
        assertEquals(Update.Preview("busca"), session.transcript("busca", final = false))
        assertEquals(Update.Send("busca jazz"), session.transcript("busca jazz", final = true))
        assertNull(session.transcript("abre la agenda", final = true))
    }

    @Test fun discardsFalseWakeAndExpiredFollowUp() {
        val session = WakeCommandSession()
        assertEquals(Update.Preview(""), session.transcript("Mimo", final = false))
        assertEquals(Update.Dismiss, session.transcript("mimosa", final = true))
        assertNull(session.transcript("saluda", final = true))
        assertEquals(Update.AwaitCommand, session.transcript("Mimo", final = true))
        session.reset()
        assertNull(session.transcript("abre otra aplicación", final = true))
    }
}
