package com.kai.app.agent

import org.junit.Assert.*
import org.junit.Test

class ActionApprovalTest {
    private fun step(action: String, risk: String = "routine") = AgentStep(action, 1, "", "Continuar con la tarea", risk = risk)
    @Test fun appOpeningAndNavigationDoNotRepeatPermissionQuestions() {
        for (action in listOf("open", "back", "home", "scroll", "scrollBack", "scrollLeft", "scrollRight", "time", "flashlight")) {
            assertFalse(action, ActionApproval.required(step(action), "", "com.example.app"))
        }
    }
    @Test fun ordinarySearchAndDraftingProceedWithoutADialog() {
        assertFalse(ActionApproval.required(step("click"), "Buscar una canción", "com.example.music"))
        assertFalse(ActionApproval.required(step("type"), "Buscar", "com.example.music"))
        assertFalse(ActionApproval.required(step("enter"), "Buscar", "com.example.music"))
    }
    @Test fun realSensitiveLabelsOverrideAnIncorrectRoutinePrediction() {
        for (label in listOf("Enviar", "Comprar", "Eliminar conversación", "Transferir", "Publicar", "Guardar cambios", "Descartar borrador", "sendButton", "message_send")) {
            assertTrue(label, ActionApproval.required(step("click"), label, "com.example.app"))
        }
    }
    @Test fun uncertainAndSensitivePlansStillNeedConfirmation() {
        assertTrue(ActionApproval.required(step("click", "unknown"), "Continuar", "com.example.app"))
        assertTrue(ActionApproval.required(step("click", "sensitive"), "Continuar", "com.example.app"))
        assertTrue(ActionApproval.required(step("click"), "", "com.example.app"))
    }
    @Test fun keyboardSendAndSystemPermissionChangesAreNotTreatedAsNavigation() {
        assertTrue(ActionApproval.required(step("enter"), "Mensaje", "com.example.chat"))
        assertTrue(ActionApproval.required(step("click"), "Mientras se usa", "com.google.android.permissioncontroller"))
    }
    @Test fun explorationAllowsReadingAndRejectsSendingOrEditing() {
        assertTrue(ActionApproval.exploration("Explora Fotos"))
        assertFalse(ActionApproval.exploration("Manda un mensaje"))
        assertTrue(ActionApproval.allowedWhileExploring(step("scroll"), "", "com.example.app"))
        assertTrue(ActionApproval.allowedWhileExploring(step("click"), "Álbumes", "com.example.app"))
        assertFalse(ActionApproval.allowedWhileExploring(step("click"), "sendButton", "com.example.chat"))
        assertFalse(ActionApproval.allowedWhileExploring(step("type"), "Mensaje", "com.example.chat"))
    }
}
