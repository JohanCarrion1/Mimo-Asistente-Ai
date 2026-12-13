package com.kai.app.agent

import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo

/** Labels and icons often delegate their interaction to an enclosing row/card. */
object NodeActions {
    fun target(start: AccessibilityNodeInfo, action: String): AccessibilityNodeInfo? {
        var node: AccessibilityNodeInfo? = start
        repeat(10) {
            val current = node ?: return null
            if (current.isPassword || !current.isVisibleToUser) return null
            if (current.isEnabled && when (action) {
                "click" -> current.isClickable
                "longClick" -> current.isLongClickable
                "type", "enter" -> current.isEditable
                "scroll", "scrollBack", "scrollLeft", "scrollRight" -> current.isScrollable
                else -> false
            }) return current
            node = current.parent
        }
        return null
    }

    fun perform(start: AccessibilityNodeInfo, action: String, value: String): Boolean {
        if (start.isPassword || !start.isEnabled || !start.refresh()) return false
        val node = target(start, action) ?: return false
        if (!node.refresh() || node.isPassword || !node.isEnabled) return false
        return when (action) {
            "click" -> node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            "longClick" -> node.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)
            "scroll" -> node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            "scrollBack" -> node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
            "scrollLeft" -> node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT.id)
            "scrollRight" -> node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT.id)
            "enter" -> Build.VERSION.SDK_INT >= 30 && node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
            "type" -> {
                node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                val accepted = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
                })
                accepted && node.refresh() && node.text?.toString().orEmpty() == value
            }
            else -> false
        }
    }
}
