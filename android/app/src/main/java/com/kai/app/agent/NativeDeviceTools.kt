package com.kai.app.agent

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import com.kai.app.util.NativeActions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resumeWithException

object NativeDeviceTools {
    suspend fun run(context: Context, step: AgentStep): String? = when (step.action) {
        "time" -> NativeActions.currentTimeText()
        "flashlight" -> flashlight(context, step.value == "on")
        else -> null
    }
    private suspend fun flashlight(context: Context, enabled: Boolean): String {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return "Este teléfono no ofrece control de linterna."
        try {
            val id = manager.cameraIdList.firstOrNull { id ->
                val info = manager.getCameraCharacteristics(id)
                info.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    info.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: return "No encontré una cámara trasera con linterna disponible."
            val confirmed = withTimeoutOrNull(3000) {
                suspendCancellableCoroutine<Boolean> { continuation ->
                    val callback = object : CameraManager.TorchCallback() {
                        override fun onTorchModeChanged(cameraId: String, state: Boolean) {
                            if (cameraId == id && state == enabled && continuation.isActive) {
                                manager.unregisterTorchCallback(this)
                                continuation.resume(true) { _, _, _ -> }
                            }
                        }
                    }
                    continuation.invokeOnCancellation { manager.unregisterTorchCallback(callback) }
                    try {
                        manager.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
                        manager.setTorchMode(id, enabled)
                    } catch (e: Exception) {
                        manager.unregisterTorchCallback(callback)
                        continuation.resumeWithException(e)
                    }
                }
            }
            return if (confirmed == true) { if (enabled) "Linterna encendida." else "Linterna apagada." }
            else "Envié la solicitud a la linterna, pero el teléfono no confirmó el cambio."
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: SecurityException) {
            return "Android necesita el permiso de cámara para la linterna. Revísalo en los permisos de Mimo."
        } catch (_: Exception) {
            return "La cámara está ocupada o Android no permitió cambiar la linterna."
        }
    }
}
