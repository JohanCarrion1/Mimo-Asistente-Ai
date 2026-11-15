package com.kai.app.agent

import java.text.Normalizer
import java.util.Locale

/** Android permissions and transaction approvals are different. Routine navigation uses the task's authorization. */
object ActionApproval {
    private val sensitive = Regex("\\b(enviar|send|publicar|publish|comprar|buy|purchase|pagar|pay|transferir|transfer|borrar|eliminar|descartar|discard|delete|remove|suscribir|subscribe|unsubscribe|cancelar suscripcion|permitir|allow|grant|autorizar|confirmar|confirm|aceptar|instalar|install|desinstalar|uninstall|restablecer|reset|guardar cambios|save changes|contrasena|password|pin|otp|autenticar)\\b")
    fun required(step: AgentStep, target: String, packageName: String): Boolean {
        if (step.action in setOf("open", "back", "home", "scroll", "scrollBack", "scrollLeft", "scrollRight", "wait", "time", "flashlight")) return false
        if (step.risk != "routine") return true
        if (target.isBlank()) return true
        if (packageName.contains("permissioncontroller") || packageName.contains("packageinstaller")) return true
        val text = Normalizer.normalize(target, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
        if (sensitive.containsMatchIn(text)) return true
        if (step.action == "enter" && !Regex("buscar|search").containsMatchIn(text)) return true
        return false
    }
}
