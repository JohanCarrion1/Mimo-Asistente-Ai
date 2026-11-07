package com.kai.app.data.prefs

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Exposes the light/dark preference as observable state so the whole Compose tree
 * recomposes when the user changes it in Settings.
 */
class ThemeController(private val prefs: KaiPreferences) {

    private val _mode = MutableStateFlow(prefs.themeMode)
    val mode: StateFlow<ThemeMode> = _mode.asStateFlow()

    fun set(mode: ThemeMode) {
        prefs.themeMode = mode
        _mode.value = mode
    }

    fun toggle() {
        set(if (prefs.themeMode == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT)
    }
}
