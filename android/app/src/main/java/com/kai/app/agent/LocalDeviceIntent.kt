package com.kai.app.agent

import java.text.Normalizer
import java.util.Locale

/** A narrow offline path for explicit, immediate torch requests; everything else stays with the AI. */
object LocalDeviceIntent {
    private val lamp = Regex("\\b(linterna|flashlight)\\b")
    private val on = Regex("\\b(enciende|encienda|enciendas|enciendan|enciendela|encende|encender|encenderla|prende|prenda|prender|prendela|activa|active|activar|activala|turn on|switch on)\\b")
    private val off = Regex("\\b(apaga|apague|apagues|apaguen|apagar|apagarla|apagala|desactiva|desactive|desactivar|desactivala|turn off|switch off)\\b")
    private val guarded = Regex("\\b(no|not|don't|never|nunca|jamas|evita|evitar|sin|tampoco|como|explica\\w*|tutorial|ejemplo|significa|traduce\\w*|traducir|puedo|podria|copia\\w*|escrib\\w*|redact\\w*|recuerda\\w*|recordar|dijo|dice|cuando|si|luego|despues|antes|program\\w*|manana|minuto\\w*|hora\\w*|ademas|tambien|y|and|then|es|son|funciona|gasta|consume|peligroso|seguro|how|explain|translate|if|when|later)\\b")
    fun parse(task: String): AgentStep? {
        if (task.length > 220 || task.any { it in "\"'«»“”;" }) return null
        val text = Normalizer.normalize(task, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
        if (!lamp.containsMatchIn(text) || guarded.containsMatchIn(text)) return null
        val wantOn = on.containsMatchIn(text)
        val wantOff = off.containsMatchIn(text)
        if (wantOn == wantOff) return null
        return AgentStep("flashlight", -1, if (wantOn) "on" else "off",
            if (wantOn) "Encender la linterna" else "Apagar la linterna", risk = "routine")
    }
}
