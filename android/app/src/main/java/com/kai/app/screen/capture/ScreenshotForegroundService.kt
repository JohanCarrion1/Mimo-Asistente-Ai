package com.kai.app.screen.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.kai.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Captures one screenshot via MediaProjection and saves it to Pictures/Mimo,
 * then stops itself. The projection token is received in [ScreenCaptureActivity]. */
class ScreenshotForegroundService : Service() {

    companion object {
        private const val CHANNEL_ID = "kai_screenshot"
        private const val NOTIFICATION_ID = 1002

        private var pendingResult: Pair<Int, Intent>? = null

        fun start(context: Context, resultCode: Int, data: Intent) {
            if (resultCode != android.app.Activity.RESULT_OK) {
                return
            }
            pendingResult = resultCode to data
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, ScreenshotForegroundService::class.java),
                )
            } catch (e: Throwable) {
                pendingResult = null
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val result = pendingResult ?: run {
            stopSelf()
            return START_NOT_STICKY
        }
        pendingResult = null
        try {
            startAsForeground()
        } catch (e: Throwable) {
            stopSelf()
            return START_NOT_STICKY
        }
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                try {
                    val projection = createProjection(result.first, result.second)
                    if (projection == null) {
                        "No se pudo capturar la pantalla."
                    } else {
                        try {
                            val bitmap = grabFrame(projection)
                            if (bitmap == null) {
                                "No se pudo capturar la pantalla."
                            } else {
                                saveToGallery(bitmap)
                            }
                        } finally {
                            runCatching { projection.stop() }
                        }
                    }
                } catch (e: Throwable) {
                    "No se pudo capturar la pantalla."
                }
            }
            runCatching { notifyOutcome(outcome) }
            runCatching { stopSelf() }
        }
        return START_NOT_STICKY
    }

    private fun startAsForeground() {
        createChannel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
        }
        val notification: Notification = try {
            NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Mimo")
                .setContentText("Capturando la pantalla…")
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()
        } catch (e: Throwable) {
            return
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Throwable) {
            // Degrade gracefully
        }
    }

    private fun createProjection(resultCode: Int, data: Intent): MediaProjection? {
        return try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            if (resultCode != android.app.Activity.RESULT_OK) {
                return null
            }
            manager.getMediaProjection(resultCode, data)
        } catch (e: Throwable) {
            null
        }
    }

    /** Reads a single RGBA frame from the virtual display. */
    private fun grabFrame(projection: MediaProjection): Bitmap? {
        val metrics = resources.displayMetrics
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi

        val imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        val display: VirtualDisplay = projection.createVirtualDisplay(
            "MimoScreenshot",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader.surface,
            null,
            null,
        )

        val deadline = System.currentTimeMillis() + 1500L
        var bitmap: Bitmap? = null
        try {
            var image: Image?
            do {
                image = runCatching { imageReader.acquireLatestImage() }.getOrNull()
                if (image == null && System.currentTimeMillis() < deadline) {
                    Thread.sleep(40)
                }
            } while (image == null && System.currentTimeMillis() < deadline)

            if (image != null) {
                val plane = image.planes[0]
                val buffer = plane.buffer
                val pixelStride = plane.pixelStride
                val rowStride = plane.rowStride
                val rowPadding = rowStride - pixelStride * width
                val padded = try {
                    Bitmap.createBitmap(width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888)
                } catch (_: Throwable) {
                    null
                }
                if (padded != null) {
                    padded.copyPixelsFromBuffer(buffer)
                    bitmap = Bitmap.createBitmap(padded, 0, 0, width, height)
                }
                image.close()
            }
        } catch (_: Throwable) {
            bitmap = null
        } finally {
            runCatching { display.release() }
            runCatching { imageReader.close() }
        }
        return bitmap
    }

    private fun saveToGallery(bitmap: Bitmap): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val hasPermission = ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPermission) return "Captura lista, pero faltó el permiso de almacenamiento."
        }
        return runCatching {
            val resolver = contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "mimo_${System.currentTimeMillis()}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Mimo")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("No se pudo guardar la captura.")
            val out = resolver.openOutputStream(uri)
                ?: error("No se pudo escribir la captura.")
            out.use { outStream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, outStream)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            }
            "Captura guardada en Pictures/Mimo."
        }.getOrElse { "No se pudo guardar la captura." }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Captura de Mimo", NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun notifyOutcome(text: String) {
        val notification = runCatching {
            NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Mimo")
                .setContentText(text)
                .setAutoCancel(true)
                .build()
        }.getOrNull()
        if (notification != null) {
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID + 1, notification)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}