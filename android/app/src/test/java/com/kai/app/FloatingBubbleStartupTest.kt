package com.kai.app

import android.os.Looper
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import com.kai.app.ui.overlay.FloatingBubbleService
import com.kai.app.voice.WakeWordService
import org.robolectric.RuntimeEnvironment
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings

@RunWith(RobolectricTestRunner::class)
@Config(application = KaiApplication::class, sdk = [28])
class FloatingBubbleStartupTest {
    @Test fun voiceActivationAttachesPanelWithComposeOwners() {
        val app = RuntimeEnvironment.getApplication()
        WakeWordService.start(app)
        ShadowSettings.setCanDrawOverlays(true)
        val controller = Robolectric.buildService(FloatingBubbleService::class.java).create()
        try {
            controller.startCommand(0, 1)
            assertTrue(FloatingBubbleService.showWake("consulta", submit = false))
            shadowOf(Looper.getMainLooper()).idle()
            val service = controller.get()
            val field = FloatingBubbleService::class.java.getDeclaredField("overlayView").apply { isAccessible = true }
            val view = field.get(service) as? ComposeView
            assertNotNull("La burbuja debe adjuntarse sin cerrar el proceso", view)
            assertSame(service, view!!.findViewTreeLifecycleOwner())
            assertSame(service, view.findViewTreeSavedStateRegistryOwner())
            assertSame(service, view.findViewTreeViewModelStoreOwner())
            assertEquals(android.view.View.VISIBLE, view.visibility)
            FloatingBubbleService.dismissWakePreview()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(android.view.View.INVISIBLE, view.visibility)
        } finally {
            WakeWordService.stop(app)
            controller.destroy()
            ShadowSettings.setCanDrawOverlays(false)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }
    @Test fun serviceDoesNotAddAnOverlayByDefault() {
        val app = RuntimeEnvironment.getApplication()
        WakeWordService.start(app)
        ShadowSettings.setCanDrawOverlays(true)
        val controller = Robolectric.buildService(FloatingBubbleService::class.java).create()
        try {
            controller.startCommand(0, 1)
            shadowOf(Looper.getMainLooper()).idle()
            val field = FloatingBubbleService::class.java.getDeclaredField("overlayView").apply { isAccessible = true }
            assertNull(field.get(controller.get()))
        } finally {
            WakeWordService.stop(app)
            controller.destroy()
            ShadowSettings.setCanDrawOverlays(false)
        }
    }
}
