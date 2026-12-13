package com.kai.app.util

import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.Geocoder
import android.location.LocationManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import com.kai.app.screen.capture.ScreenCaptureActivity
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/** The result of parsing/executing a command typed in the floating bubble. */
sealed class CommandResult {
    data class Reply(val text: String) : CommandResult()
    data object Screenshot : CommandResult()
    data object Unhandled : CommandResult()
}

/**
 * Natural-language commands for the floating bubble. Returns [CommandResult.Reply]
 * for device/info commands, [CommandResult.Screenshot] for the screen-capture
 * flow, or [CommandResult.Unhandled] so the caller can fall back to Gemini.
 */
object DeviceCommands {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun handle(input: String, context: Context): CommandResult {
        val norm = input.trim().removeAccents().lowercase(Locale.ROOT)
        if (norm.isEmpty()) return CommandResult.Unhandled
        return when {
            norm.contains("lintern") || norm.contains("linterna") || norm.contains("flash") ->
                torch(context, norm)
            norm.contains("volumen") || norm.contains("silenc") || norm.contains("mudo") ->
                volume(context, norm)
            norm.contains("wifi") -> wifi(context, norm)
            norm.contains("bluetooth") -> bluetooth(context, norm)
            norm.contains("avion") -> CommandResult.Reply(NativeActions.toggleAirplaneMode(context))
            norm.contains("captur") || norm.contains("screenshot") -> screenshot(context)
            norm.contains("brillo") -> brightness(context, norm)
            norm.contains("clima") || norm.contains("tiempo") -> weather(context)
            norm.contains("bater") -> CommandResult.Reply(battery(context))
            norm.contains("hora") -> CommandResult.Reply(time())
            norm.contains("dia") || norm.contains("fecha") -> CommandResult.Reply(date())
            norm.startsWith("busca en youtube ") ||
                norm.startsWith("busca en google ") ||
                norm.startsWith("busca en la web ") -> search(norm, context)
            norm.startsWith("abre ") || norm.startsWith("abrir ") ||
                norm.startsWith("vaya a ") || norm.startsWith("abre la app ") -> openApp(context, norm)
            else -> CommandResult.Unhandled
        }
    }

    // --- Device control ----------------------------------------------------

    private fun torch(context: Context, norm: String): CommandResult {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return CommandResult.Reply("No hay cámara disponible")
        val cameraId = manager.cameraIdList.firstOrNull { id ->
            val chars = runCatching { manager.getCameraCharacteristics(id) }.getOrNull()
            chars != null &&
                chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        } ?: return CommandResult.Reply("No se encontró la linterna")
        val wantOn = !norm.contains("apag")
        return try {
            manager.setTorchMode(cameraId, wantOn)
            CommandResult.Reply(if (wantOn) "Linterna encendida" else "Linterna apagada")
        } catch (_: SecurityException) {
            CommandResult.Reply("Necesitas el permiso de cámara. Ábrelo en Ajustes de Mimo")
        } catch (_: Exception) {
            CommandResult.Reply("No pude cambiar la linterna")
        }
    }

    private fun volume(context: Context, norm: String): CommandResult {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        return try {
            when {
                norm.contains("silenc") || norm.contains("mudo") -> {
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
                    CommandResult.Reply("Silencio activado")
                }
                norm.contains("sube") || norm.contains("max") || norm.contains("tope") ||
                    norm.contains("mas") || norm.contains("arriba") || norm.contains("alto") -> {
                    val target = if (norm.contains("max") || norm.contains("tope")) max
                    else (am.getStreamVolume(AudioManager.STREAM_MUSIC) + 1).coerceAtMost(max)
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                    CommandResult.Reply("Volumen ${target * 100 / max}%")
                }
                else -> {
                    val target = (am.getStreamVolume(AudioManager.STREAM_MUSIC) - 1).coerceAtLeast(0)
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                    CommandResult.Reply("Volumen ${target * 100 / max}%")
                }
            }
        } catch (e: Exception) {
            CommandResult.Reply("No pude cambiar el volumen")
        }
    }

    private fun wifi(context: Context, norm: String): CommandResult {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            ?: return CommandResult.Reply("No hay Wi-Fi disponible")
        if (wifi.isWifiEnabled && norm.contains("activa")) {
            return CommandResult.Reply("El Wi-Fi ya está activado")
        }
        val wantOn = !norm.contains("apag")
        return try {
            @Suppress("DEPRECATION")
            val ok = wifi.setWifiEnabled(wantOn)
            if (ok) CommandResult.Reply(if (wantOn) "Wi-Fi activado" else "Wi-Fi desactivado")
            else fallbackToSettings(context, Settings.ACTION_WIFI_SETTINGS,
                if (wantOn) "Abre el panel de Wi-Fi para activarlo" else "Abre el panel de Wi-Fi para desactivarlo")
        } catch (_: Exception) {
            fallbackToSettings(context, Settings.ACTION_WIFI_SETTINGS,
                if (wantOn) "Abre el panel de Wi-Fi para activarlo" else "Abre el panel de Wi-Fi para desactivarlo")
        }
    }

    private fun bluetooth(context: Context, norm: String): CommandResult {
        val adapter = BluetoothAdapter.getDefaultAdapter()
            ?: return CommandResult.Reply("Este dispositivo no tiene Bluetooth")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ActivityCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return CommandResult.Reply("Necesitas el permiso de Bluetooth. Ábrelo en Ajustes de Mimo")
        }
        val wantOn = !norm.contains("apag")
        return try {
            @Suppress("DEPRECATION")
            val ok = if (wantOn) adapter.enable() else adapter.disable()
            if (ok) CommandResult.Reply(if (wantOn) "Bluetooth activado" else "Bluetooth desactivado")
            else fallbackToSettings(context, Settings.ACTION_BLUETOOTH_SETTINGS,
                "Abre los ajustes de Bluetooth para cambiarlo")
        } catch (_: Exception) {
            fallbackToSettings(context, Settings.ACTION_BLUETOOTH_SETTINGS,
                "Abre los ajustes de Bluetooth para cambiarlo")
        }
    }

    private fun brightness(context: Context, norm: String): CommandResult {
        val max = if (norm.contains("max") || norm.contains("tope") || norm.contains("sube")) 255
        else if (norm.contains("baja") || norm.contains("min")) 30
        else 150
        return if (Settings.System.canWrite(context)) {
            runCatching {
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
                )
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS,
                    max,
                )
            }
            CommandResult.Reply("Brillo ajustado al ${max * 100 / 255}%")
        } else {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:${context.packageName}"),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            CommandResult.Reply("Concede el permiso de ajustes del sistema para cambiar el brillo")
        }
    }

    private fun screenshot(context: Context): CommandResult {
        context.startActivity(
            Intent(context, ScreenCaptureActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return CommandResult.Screenshot
    }

    // --- Open apps & search -----------------------------------------------

    private fun openApp(context: Context, norm: String): CommandResult {
        val name = norm.removePrefix("abre la app ").removePrefix("abre ")
            .removePrefix("abrir ").removePrefix("vaya a ").trim()
        if (name.isEmpty()) return CommandResult.Unhandled
        val packageName = when {
            name.contains("youtube") && !name.contains(" not ") -> "com.google.android.youtube"
            name.contains("whatsapp") -> "com.whatsapp"
            name.contains("instagram") -> "com.instagram.android"
            name.contains("twitter") || name.contains(" x ") || name == "x" -> "com.twitter.android"
            name.contains("facebook") && !name.contains("messenger") -> "com.facebook.katana"
            name.contains(" messenger") || name.contains("messenger") -> "com.facebook.orca"
            name.contains("spotify") -> "com.spotify.music"
            name.contains("maps") || name.contains("mapas") -> "com.google.android.apps.maps"
            name.contains("chrome") -> "com.android.chrome"
            name.contains("camera") || name.contains("camara") -> resolveCamera(context)
            else -> null
        }

        if (packageName != null) {
            return launchPackage(context, packageName, name)
        }

        // Fallback: search launcher intents by app label / package name.
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val candidates = runCatching { pm.queryIntentActivities(mainIntent, 0) }.getOrElse { emptyList() }
        val match = candidates.firstOrNull { ri ->
            val label = ri.loadLabel(pm).toString().removeAccents().lowercase(Locale.ROOT)
            label == name || label.contains(name) || ri.activityInfo.packageName.contains(name)
        }
        return if (match != null) {
            launchPackage(context, match.activityInfo.packageName, name)
        } else {
            CommandResult.Reply("No encontré la app «$name». ¿Está instalada?")
        }
    }

    private fun launchPackage(context: Context, pkg: String, name: String): CommandResult {
        if (com.kai.app.agent.AgentApps(context).isGame(pkg)) {
            return CommandResult.Reply("Mimo excluye los juegos.")
        }
        val launch = context.packageManager.getLaunchIntentForPackage(pkg)
        return if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val opened = runCatching { context.startActivity(launch) }.isSuccess
            CommandResult.Reply(if (opened) "Abriendo $name" else "Android no pudo abrir $name.")
        } else {
            CommandResult.Reply("No encontré la app «$name». ¿Está instalada?")
        }
    }

    private fun resolveCamera(context: Context): String =
        runCatching {
            val i = Intent("android.media.action.STILL_IMAGE_CAMERA")
            context.packageManager.queryIntentActivities(i, 0)
                .firstOrNull()?.activityInfo?.packageName
        }.getOrNull() ?: "com.android.camera2"

    private fun search(norm: String, context: Context): CommandResult {
        return when {
            norm.startsWith("busca en youtube ") -> {
                val q = norm.removePrefix("busca en youtube ")
                val url = "https://www.youtube.com/results?search_query=${Uri.encode(q)}"
                openUrl(url, context)
                CommandResult.Reply("Busqué en YouTube: $q")
            }
            else -> {
                val prefix = listOf("busca en google ", "busca en la web ")
                    .firstOrNull { norm.startsWith(it) }
                val q = prefix?.let { norm.removePrefix(it) } ?: norm
                openUrl("https://www.google.com/search?q=${Uri.encode(q)}", context)
                CommandResult.Reply("Busqué en Google: $q")
            }
        }
    }

    // --- Info ----------------------------------------------------------------

    private fun time(): String {
        val now = Calendar.getInstance()
        val hour = now.get(Calendar.HOUR_OF_DAY).let { if (it < 10) "0$it" else "$it" }
        val minute = now.get(Calendar.MINUTE).let { if (it < 10) "0$it" else "$it" }
        return "Son las $hour:$minute."
    }

    private fun date(): String {
        val d = SimpleDateFormat("EEEE d 'de' MMMM 'de' yyyy", Locale.getDefault()).format(Date())
        return "Hoy es $d."
    }

    private fun battery(context: Context): String {
        val pct = NativeActions.batteryPct(context)
        return if (pct >= 0) "La batería está al $pct%." else "No puedo leer la batería ahora."
    }

    private suspend fun weather(context: Context): CommandResult =
        withContext(Dispatchers.IO) {
            val fallback = "Ciudad de México"
            val result = runCatching {
                val location = bestKnownLocation(context)
                val (lat, lon) = location ?: (19.4326 to -99.1332)
                val city = if (location == null) fallback else cityName(context, lat, lon) ?: fallback
                val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,apparent_temperature,weather_code,windspeed_10m&timezone=auto"
                val req = Request.Builder().url(url).build()
                val body = client.newCall(req).execute().use { it.body?.string().orEmpty() }
                val root = JsonParser.parseString(body).asJsonObject
                val cur = root.getAsJsonObject("current")
                val temp = cur.get("temperature_2m").asDouble
                val feels = cur.get("apparent_temperature").asDouble
                val code = cur.get("weather_code").asInt
                val wind = cur.get("windspeed_10m").asDouble
                "En $city: ${temp}°C, ${weatherText(code)} (sensación $feels°C, viento $wind km/h)."
            }.getOrElse { e ->
                "No pude consultar el clima: ${e.message.orEmpty().take(60)}. Intenta de nuevo."
            }
            CommandResult.Reply(result)
        }

    private fun bestKnownLocation(context: Context): Pair<Double, Double>? {
        if (ActivityCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        @Suppress("MissingPermission")
        val loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
        return loc?.let { it.latitude to it.longitude }
    }

    private fun cityName(context: Context, lat: Double, lon: Double): String? = runCatching {
        val geo = Geocoder(context, Locale.getDefault())
        val list = geo.getFromLocation(lat, lon, 1).orEmpty()
        list.firstOrNull()?.let { listOf(it.locality, it.subAdminArea, it.adminArea).firstOrNull { a -> !a.isNullOrBlank() } }
    }.getOrNull()

    private fun weatherText(code: Int): String = when (code) {
        0 -> "despejado"
        1, 2 -> "parcialmente nublado"
        3 -> "nublado"
        45, 48 -> "con niebla"
        51, 53, 55, 56, 57 -> "con llovizna"
        61, 63, 65, 66, 67 -> "con lluvia"
        71, 73, 75, 77 -> "con nieve"
        80, 81, 82 -> "con chubascos"
        95, 96, 99 -> "con tormenta"
        else -> "variable"
    }

    // --- helpers -------------------------------------------------------------

    private fun fallbackToSettings(context: Context, action: String, text: String): CommandResult {
        runCatching { context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        return CommandResult.Reply(text)
    }

    private fun openUrl(url: String, context: Context) {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private fun String.removeAccents(): String =
        Normalizer.normalize(this, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
}