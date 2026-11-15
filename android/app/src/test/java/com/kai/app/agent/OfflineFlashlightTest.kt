package com.kai.app.agent

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import com.kai.app.KaiApplication
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowCameraCharacteristics
import org.robolectric.shadows.ShadowCameraManager

@RunWith(RobolectricTestRunner::class)
@Config(application = KaiApplication::class, sdk = [28])
class OfflineFlashlightTest {
    @Test fun torchWorksWithNoApiKeyAndAnUnavailableEndpoint() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as KaiApplication
        app.container.prefs.geminiApiKey = ""
        app.container.prefs.providerEndpoint = "https://unavailable.invalid/v1"
        app.container.prefs.screenAgentEnabled = false
        val manager = app.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val shadow = Shadow.extract<ShadowCameraManager>(manager)
        val info = ShadowCameraCharacteristics.newCameraCharacteristics()
        Shadow.extract<ShadowCameraCharacteristics>(info).apply {
            set(CameraCharacteristics.FLASH_INFO_AVAILABLE, true)
            set(CameraCharacteristics.LENS_FACING, CameraCharacteristics.LENS_FACING_BACK)
        }
        shadow.addCamera("test-back-camera", info)
        assertEquals("Linterna encendida.", app.container.screenAgent.respond("enciende linterna"))
        assertTrue(shadow.getTorchMode("test-back-camera"))
        assertEquals("Linterna apagada.", app.container.screenAgent.respond("apaga la linterna, por favor"))
        assertFalse(shadow.getTorchMode("test-back-camera"))
    }
}
