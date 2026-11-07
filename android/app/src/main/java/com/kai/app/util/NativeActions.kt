package com.kai.app.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Native implementations for the drawer's quick actions. */
object NativeActions {

    fun greetingText(): String =
        "¡Hola! Soy Mimo, tu asistente personal. ¿En qué te ayudo?"

    fun currentTimeText(): String {
        val now = Calendar.getInstance()
        val hour = now.get(Calendar.HOUR_OF_DAY).let { if (it < 10) "0$it" else "$it" }
        val minute = now.get(Calendar.MINUTE).let { if (it < 10) "0$it" else "$it" }
        val date = SimpleDateFormat("EEEE d 'de' MMMM", Locale.getDefault()).format(Date())
        return "Son las $hour:$minute del $date."
    }

    fun batteryPct(context: Context): Int {
        val battery = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        if (battery != null) {
            val capacity = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            if (capacity in 0..100) return capacity
        }
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (level >= 0 && scale > 0) level * 100 / scale else -1
    }

    enum class ScreenshotResult { OK, NEEDS_STORAGE_PERMISSION, FAILED }

    /** Captures the current app screen and saves it to the device gallery. */
    fun takeScreenshot(context: Context): ScreenshotResult {
        val activity = context.findActivity() ?: return ScreenshotResult.FAILED
        val view = activity.window.decorView
        val bitmap = runCatching {
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { bmp ->
                view.draw(Canvas(bmp))
            }
        }.getOrNull() ?: return ScreenshotResult.FAILED

        val resolver = activity.contentResolver
        return try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                // Inserting into MediaStore needs a storage permission below API 29.
                if (androidx.core.content.ContextCompat.checkSelfPermission(
                        activity,
                        android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
                    ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    return ScreenshotResult.NEEDS_STORAGE_PERMISSION
                }
            }
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "mimo_${System.currentTimeMillis()}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Mimo")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return ScreenshotResult.FAILED
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: return ScreenshotResult.FAILED
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            }
            ScreenshotResult.OK
        } catch (_: SecurityException) {
            ScreenshotResult.NEEDS_STORAGE_PERMISSION
        } catch (_: Exception) {
            ScreenshotResult.FAILED
        }
    }

    /**
     * Toggles airplane mode. Requires the user to have granted "modify system
     * settings"; otherwise it opens the write-settings screen so the user can.
     */
    fun toggleAirplaneMode(context: Context): String {
        val enabled = Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
        return if (Settings.System.canWrite(context)) {
            runCatching {
                Settings.Global.putInt(
                    context.contentResolver,
                    Settings.Global.AIRPLANE_MODE_ON,
                    if (enabled) 0 else 1,
                )
            }
            context.sendBroadcast(
                Intent(Intent.ACTION_AIRPLANE_MODE_CHANGED).putExtra("state", !enabled),
            )
            if (enabled) "Modo avión desactivado" else "Modo avión activado"
        } else {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:${context.packageName}"),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            "Concede el permiso para cambiar el modo avión"
        }
    }

    fun openAppPermissions(context: Context) {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    fun alarmIntent(hour: Int, minute: Int): Intent =
        Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, minute)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            .putExtra(AlarmClock.EXTRA_MESSAGE, "Alarma de Mimo")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun searchWebIntent(query: String): Intent =
        Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}