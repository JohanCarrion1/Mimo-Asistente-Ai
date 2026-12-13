package com.kai.app.agent

import android.accessibilityservice.AccessibilityService
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.graphics.Rect
import kotlinx.coroutines.delay
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

class ScreenAccessService : AccessibilityService() {
    companion object {
        const val UNAVAILABLE = "Pantalla no disponible"
        const val GAME = "La pantalla muestra un juego"
        const val PROTECTED = "La pantalla requiere intervención del usuario"
        var active: ScreenAccessService? = null
            private set
    }
    private val apps by lazy { AgentApps(this) }
    private var observedPackage = ""
    private val nodes = mutableListOf<AccessibilityNodeInfo>()
    override fun onServiceConnected() { active = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() { /* Feedback interruption does not revoke accessibility access. */ }
    override fun onDestroy() { if (active === this) active = null; super.onDestroy() }

    fun observe(): String {
        nodes.clear()
        observedPackage = ""
        val root = rootInActiveWindow ?: return UNAVAILABLE
        val name = root.packageName?.toString() ?: return UNAVAILABLE
        if (apps.isGame(name)) return GAME
        if (name.contains("permissioncontroller") || name.contains("packageinstaller")) return PROTECTED
        val result = JsonObject()
        result.addProperty("package", name)
        val list = JsonArray()
        var passwordVisible = false
        fun walk(node: AccessibilityNodeInfo, depth: Int) {
            if (depth > 30 || nodes.size >= 160 || !node.isVisibleToUser) return
            if (node.isPassword) {
                passwordVisible = true
                return
            }
            val id = nodes.size
            nodes.add(node)
            val bounds = Rect().also { node.getBoundsInScreen(it) }
            list.add(JsonObject().apply {
                addProperty("id", id)
                addProperty("text", node.text?.toString()?.take(200))
                addProperty("description", node.contentDescription?.toString()?.take(200))
                addProperty("resourceId", node.viewIdResourceName)
                addProperty("class", node.className?.toString())
                addProperty("bounds", bounds.toShortString())
                addProperty("enabled", node.isEnabled)
                addProperty("selected", node.isSelected)
                addProperty("checked", if (node.isCheckable) node.isChecked.toString() else "")
                addProperty("focused", node.isFocused)
                addProperty("longClickable", node.isLongClickable)
                addProperty("clickable", node.isClickable)
                addProperty("editable", node.isEditable)
                addProperty("scrollable", node.isScrollable)
            })
            for (i in 0 until node.childCount) node.getChild(i)?.let { walk(it, depth + 1) }
        }
        if (name != packageName) walk(root, 0)
        if (passwordVisible) {
            nodes.clear()
            return PROTECTED
        }
        observedPackage = name
        result.add("nodes", list)
        return result.toString()
    }

    suspend fun observeSettled(): String {
        var previous = observe()
        repeat(6) {
            delay(180)
            val current = observe()
            if (current == previous && current != UNAVAILABLE) return current
            previous = current
        }
        return previous
    }

    suspend fun confirm(description: String): Boolean = withTimeoutOrNull(60_000) {
        suspendCancellableCoroutine<Boolean> { continuation ->
        val dialog = AlertDialog.Builder(android.view.ContextThemeWrapper(this@ScreenAccessService, android.R.style.Theme_Material_Dialog_Alert))
            .setTitle("Confirmar acción")
            .setMessage(description.take(1200))
            .setPositiveButton("Continuar") { _, _ -> if (continuation.isActive) continuation.resume(true) { _, _, _ -> } }
            .setNegativeButton("Cancelar tarea") { _, _ -> if (continuation.isActive) continuation.resume(false) { _, _, _ -> } }
            .setOnCancelListener { if (continuation.isActive) continuation.resume(false) { _, _, _ -> } }
            .create()
        dialog.window?.setType(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
        dialog.show()
        val density = resources.displayMetrics.density
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.GradientDrawable().apply {
            setColor(android.graphics.Color.rgb(30, 32, 36))
            cornerRadius = 24 * density
        })
        dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.92f).toInt(), WindowManager.LayoutParams.WRAP_CONTENT)
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(android.graphics.Color.rgb(96, 165, 250))
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(android.graphics.Color.LTGRAY)
        continuation.invokeOnCancellation { dialog.dismiss() }
        }
    } ?: false

    fun currentPackage(): String = rootInActiveWindow?.packageName?.toString().orEmpty()

    fun targetText(id: Int, action: String): String {
        val node = nodes.getOrNull(id) ?: return ""
        val target = NodeActions.target(node, action) ?: return ""
        return listOf(node, target).distinct()
            .flatMap { listOfNotNull(it.text, it.contentDescription, it.hintText, it.viewIdResourceName?.substringAfterLast('/')) }
            .joinToString(" · ").take(600)
    }

    fun describeTarget(id: Int, action: String): String {
        val pkg = currentPackage()
        val label = runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault("la app actual")
        val target = targetText(id, action)
        return "En $label" + if (target.isNotBlank()) "\nElemento: $target" else ""
    }

    fun act(action: String, id: Int, value: String): Boolean {
        if (observedPackage.isBlank() || currentPackage() != observedPackage || apps.isGame(observedPackage)) return false
        return when (action) {
            "back" -> performGlobalAction(GLOBAL_ACTION_BACK)
            "home" -> performGlobalAction(GLOBAL_ACTION_HOME)
            "open" -> {
                if (apps.isGame(value) || value == packageName) return false
                val intent = packageManager.getLaunchIntentForPackage(value) ?: return false
                runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
            }
            else -> {
                val node = nodes.getOrNull(id) ?: return false
                NodeActions.perform(node, action, value)
            }
        }
    }
}
