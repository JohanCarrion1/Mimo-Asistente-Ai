package com.kai.app.agent

import android.app.Application
import android.view.accessibility.AccessibilityNodeInfo
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowAccessibilityNodeInfo

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28])
class NodeActionsTest {
    private fun node(): AccessibilityNodeInfo = AccessibilityNodeInfo.obtain().apply {
        isEnabled = true
        isVisibleToUser = true
        Shadow.extract<ShadowAccessibilityNodeInfo>(this).setRefreshReturnValue(true)
    }
    private fun child(parent: AccessibilityNodeInfo, child: AccessibilityNodeInfo) {
        Shadow.extract<ShadowAccessibilityNodeInfo>(parent).addChild(child)
    }
    private fun onAction(node: AccessibilityNodeInfo, action: (Int, android.os.Bundle?) -> Boolean) {
        Shadow.extract<ShadowAccessibilityNodeInfo>(node).setOnPerformActionListener { id, bundle -> action(id, bundle) }
    }

    @Test fun textInsideClickableCardUsesTheCard() {
        val card = node().apply { isClickable = true }
        val label = node().apply { text = "Una conversación" }
        child(card, label)
        var received = 0
        onAction(card) { id, _ -> received = id; true }
        assertTrue(NodeActions.perform(label, "click", ""))
        assertEquals(AccessibilityNodeInfo.ACTION_CLICK, received)
    }
    @Test fun nestedListItemScrollsItsScrollableContainer() {
        val list = node().apply { isScrollable = true }
        val label = node()
        child(list, label)
        var received = 0
        onAction(list) { id, _ -> received = id; true }
        assertTrue(NodeActions.perform(label, "scrollRight", ""))
        assertEquals(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT.id, received)
    }
    @Test fun editableFieldIsFocusedAndReadBackAfterTyping() {
        val edit = node().apply { isEditable = true }
        onAction(edit) { id, bundle ->
            if (id == AccessibilityNodeInfo.ACTION_SET_TEXT) edit.text = bundle?.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE)
            true
        }
        assertTrue(NodeActions.perform(edit, "type", "consulta escrita"))
        assertEquals("consulta escrita", edit.text.toString())
    }
    @Test fun acceptedTypingWithoutAChangedFieldIsNotReportedAsSuccessful() {
        val edit = node().apply { isEditable = true; text = "anterior" }
        onAction(edit) { _, _ -> true }
        assertFalse(NodeActions.perform(edit, "type", "nuevo"))
    }
    @Test fun protectedDisabledAndStaleNodesAreNeverActedOn() {
        for (kind in listOf("password", "disabled", "stale")) {
            val button = node().apply { isClickable = true }
            when (kind) {
                "password" -> button.isPassword = true
                "disabled" -> button.isEnabled = false
                else -> Shadow.extract<ShadowAccessibilityNodeInfo>(button).setRefreshReturnValue(false)
            }
            var actions = 0
            onAction(button) { _, _ -> actions++; true }
            assertFalse(NodeActions.perform(button, "click", ""))
            assertEquals(0, actions)
        }
    }
    @Test fun longPressUsesLongClickRatherThanAnOrdinaryClick() {
        val card = node().apply { isLongClickable = true }
        val label = node()
        child(card, label)
        var received = 0
        onAction(card) { id, _ -> received = id; true }
        assertTrue(NodeActions.perform(label, "longClick", ""))
        assertEquals(AccessibilityNodeInfo.ACTION_LONG_CLICK, received)
    }
    @Test fun keyboardEnterIsNotInventedOnOlderAndroidVersions() {
        assertFalse(NodeActions.perform(node().apply { isEditable = true }, "enter", ""))
    }
}
