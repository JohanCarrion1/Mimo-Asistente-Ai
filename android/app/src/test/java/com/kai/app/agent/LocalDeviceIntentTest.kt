package com.kai.app.agent

import org.junit.Assert.*
import org.junit.Test

class LocalDeviceIntentTest {
    @Test fun acceptsDifferentNaturalImmediateRequests() {
        for (task in listOf("enciende linterna", "Mimo, encienda la linterna", "¿Puedes encender la linterna, por favor?", "Quiero que la linterna se encienda", "activa por favor la linterna")) {
            assertEquals(task, "on", LocalDeviceIntent.parse(task)?.value)
        }
        for (task in listOf("apaga la linterna", "¿Podrías apagar mi linterna?", "desactiva la linterna por favor")) {
            assertEquals(task, "off", LocalDeviceIntent.parse(task)?.value)
        }
    }
    @Test fun doesNotActOnNegationsQuotesExplanationsOrCompoundTasks() {
        for (task in listOf("no enciendas la linterna", "explica cómo encender la linterna", "traduce enciende linterna", "¿Puedo encender la linterna?", "cuando llegue enciende la linterna", "enciende la linterna después de abrir el mapa", "enciende y apaga la linterna", "enciende linterna y abre el correo", "encender la linterna es peligroso", "di: \"enciende linterna\"", "la linterna está encendida", "enciende la música")) {
            assertNull(task, LocalDeviceIntent.parse(task))
        }
    }
}
