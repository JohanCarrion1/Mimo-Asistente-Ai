package com.kai.app.agent

import android.accessibilityservice.AccessibilityService
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

class ScreenAccessService : AccessibilityService() {
    companion object { var active: ScreenAccessService? = null; private set }
    private val nodes = mutableListOf<AccessibilityNodeInfo>()
    override fun onServiceConnected() { active = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() { active = null }
    override fun onDestroy() { active = null; super.onDestroy() }

    fun observe(): String {
        nodes.clear()
        val root = rootInActiveWindow ?: return "Pantalla no disponible"
        val result = JsonObject()
        result.addProperty("package", root.packageName?.toString())
        val list = JsonArray()
        fun walk(node: AccessibilityNodeInfo, depth: Int) {
            if (depth > 30 || nodes.size >= 160 || node.isPassword || !node.isVisibleToUser) return
            val id = nodes.size
            nodes.add(node)
            list.add(JsonObject().apply {
                addProperty("id", id)
                addProperty("text", node.text?.toString()?.take(200))
                addProperty("description", node.contentDescription?.toString()?.take(200))
                addProperty("clickable", node.isClickable)
                addProperty("editable", node.isEditable)
                addProperty("scrollable", node.isScrollable)
            })
            for (i in 0 until node.childCount) node.getChild(i)?.let { walk(it, depth + 1) }
        }
        walk(root, 0)
        result.add("nodes", list)
        return result.toString()
    }

    suspend fun confirm(description: String): Boolean = withTimeoutOrNull(60_000) {
        suspendCancellableCoroutine<Boolean> { continuation ->
        val dialog = AlertDialog.Builder(this@ScreenAccessService)
            .setTitle("Mimo solicita tu confirmación")
            .setMessage(description.take(1200))
            .setPositiveButton("Permitir este paso") { _, _ -> if (continuation.isActive) continuation.resume(true) { _, _, _ -> } }
            .setNegativeButton("Detener tarea") { _, _ -> if (continuation.isActive) continuation.resume(false) { _, _, _ -> } }
            .setOnCancelListener { if (continuation.isActive) continuation.resume(false) { _, _, _ -> } }
            .create()
        dialog.window?.setType(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
        dialog.show()
        continuation.invokeOnCancellation { dialog.dismiss() }
        }
    } ?: false

    fun describeTarget(id: Int): String {
        val node = nodes.getOrNull(id)
        return "App: ${rootInActiveWindow?.packageName}\nElemento real: ${node?.text ?: node?.contentDescription ?: node?.className ?: "navegación del sistema"}"
    }

    fun act(action: String, id: Int, value: String): Boolean {
        return when (action) {
            "back" -> performGlobalAction(GLOBAL_ACTION_BACK)
            "home" -> performGlobalAction(GLOBAL_ACTION_HOME)
            "open" -> {
                val intent = packageManager.getLaunchIntentForPackage(value) ?: return false
                startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
            }
            else -> {
                val node = nodes.getOrNull(id) ?: return false
                if (node.isPassword || !node.isEnabled || !node.refresh()) return false
                when (action) {
                    "click" -> node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    "scroll" -> node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                    "scrollBack" -> node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
                    "type" -> node.isEditable && node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
                        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
                    })
                    else -> false
                }
            }
        }
    }
}
