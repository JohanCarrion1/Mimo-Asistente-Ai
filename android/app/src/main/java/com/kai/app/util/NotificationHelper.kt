package com.kai.app.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.kai.app.MainActivity
import com.kai.app.R

/**
 * Posts a system notification whenever Kai answers, so the reply is visible even
 * when the chat screen is not in the foreground. Firebase Cloud Messaging needs a
 * server that the app does not have, so notifications are generated locally when
 * the Gemini response arrives.
 */
class NotificationHelper(private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)

    init {
        createChannel()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Respuestas de Mimo",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Notifica cuando Mimo responde un mensaje"
        }
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }

    fun notifyAiResponse(text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Mimo")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        runCatching { manager.notify(nextId(), notification) }
    }

    private var counter = 0
    private fun nextId(): Int = (System.currentTimeMillis() % Int.MAX_VALUE).toInt().let { counter++ ; it + counter }

    companion object {
        const val CHANNEL_ID = "kai_responses"
    }
}
