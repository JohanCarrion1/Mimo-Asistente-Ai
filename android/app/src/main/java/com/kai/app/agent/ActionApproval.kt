package com.kai.app.agent

import java.text.Normalizer
import java.util.Locale

/** Android permissions and transaction approvals are different. Routine navigation uses the task's authorization. */
object ActionApproval {
    private val sensitive = Regex("\\b(enviar|envia|enviado|send|submit|forward|reenviar|publicar|publish|post|comprar|buy|purchase|pagar|pay|transferir|transfer|borrar|eliminar|descartar|discard|delete|remove|suscribir|subscribe|unsubscribe|cancelar suscripcion|permitir|allow|grant|autorizar|confirmar|confirm|aceptar|instalar|install|desinstalar|uninstall|restablecer|reset|guardar cambios|save changes|contrasena|password|pin|otp|autenticar)\\b")
    fun required(step: AgentStep, target: String, packageName: String): Boolean {
        if (step.action in setOf("open", "back", "home", "scroll", "scrollBack", "scrollLeft", "scrollRight", "wait", "time", "flashlight")) return false
        if (step.risk != "routine") return true
        if (target.isBlank()) return true
        if (packageName.contains("permissioncontroller") || packageName.contains("packageinstaller")) return true
        val text = normalize(target)
        if (sensitive.containsMatchIn(text)) return true
        if (step.action == "enter" && !Regex("\\b(buscar|search)\\b").containsMatchIn(text)) return true
        return false
    }

    private fun normalize(text: String): String =
        Normalizer.normalize(text.replace(Regex("([a-z])([A-Z])"), "$1 $2"), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace('_', ' ')
            .lowercase(Locale.ROOT)

    fun exploration(task: String): Boolean = Regex("^\\s*(explora|explorar|explore|inspecciona)\\b")
        .containsMatchIn(normalize(task))

    fun allowedWhileExploring(step: AgentStep, target: String, packageName: String): Boolean {
        if (step.action == "flashlight" || step.action == "type" || step.action == "longClick" || step.action == "enter") return false
        return !required(step, target, packageName)
    }
}
