package com.kai.app.ui.overlay

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.kai.app.MainActivity
import com.kai.app.R
import com.kai.app.voice.WakeWordService
import kotlinx.coroutines.delay

/** Keeps the voice panel ready without displaying a window until the wake phrase. */
class FloatingBubbleService : LifecycleService(), SavedStateRegistryOwner, ViewModelStoreOwner {
    companion object {
        private var active: FloatingBubbleService? = null
        private const val CHANNEL_ID = "kai_bubble"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, FloatingBubbleService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingBubbleService::class.java))
        }

        fun showWake(text: String, submit: Boolean): Boolean =
            active?.presentWake(text, submit) ?: false

        fun dismissWakePreview() {
            active?.controller?.dismissWakePreview()
        }
    }

    private val savedState = SavedStateRegistryController.create(this)
    override val savedStateRegistry get() = savedState.savedStateRegistry
    override val viewModelStore = ViewModelStore()

    private lateinit var controller: OverlayController
    private val manager get() = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var overlayView: ComposeView? = null
    private var layout: WindowManager.LayoutParams? = null

    override fun onCreate() {
        savedState.performAttach()
        savedState.performRestore(null)
        super.onCreate()
        controller = OverlayController(applicationContext)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Panel de voz de Mimo", NotificationManager.IMPORTANCE_LOW),
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (!WakeWordService.listening.value || !Settings.canDrawOverlays(this) ||
            (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                this, android.Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED)
        ) {
            stopSelf()
            return START_NOT_STICKY
        }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        startForeground(NOTIFICATION_ID, NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Panel de voz de Mimo")
            .setContentText("El panel aparece cuando dices «Mimo».")
            .setContentIntent(open)
            .setOngoing(true)
            .build())
        active = this
        return START_NOT_STICKY
    }

    private fun presentWake(text: String, submit: Boolean): Boolean {
        if (!Settings.canDrawOverlays(this)) return false
        if (overlayView == null && !attachPanel()) return false
        val accepted = controller.showWake(text, submit)
        refreshPanel()
        return accepted
    }

    private fun attachPanel(): Boolean {
        val density = resources.displayMetrics.density
        val params = WindowManager.LayoutParams(
            minOf((resources.displayMetrics.widthPixels * 0.94f).toInt(), (380 * density).toInt()),
            (150 * density).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = (24 * density).toInt()
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        val view = ComposeView(this).apply {
            visibility = View.INVISIBLE
            setViewTreeLifecycleOwner(this@FloatingBubbleService)
            setViewTreeSavedStateRegistryOwner(this@FloatingBubbleService)
            setViewTreeViewModelStoreOwner(this@FloatingBubbleService)
            setContent {
                val open by controller.isOpen.collectAsState()
                val input by controller.input.collectAsState()
                val messages by controller.messages.collectAsState()
                val thinking by controller.isThinking.collectAsState()
                val controlling by controller.isControllingScreen.collectAsState()
                val listening by controller.isListening.collectAsState()
                val wakeListening by WakeWordService.listening.collectAsState()
                LaunchedEffect(open, thinking, controlling, messages.size, wakeListening) {
                    refreshPanel()
                    if (!open && !wakeListening) stopSelf()
                }
                LaunchedEffect(open, thinking, listening, input) {
                    if (open && !thinking && !listening) {
                        delay(15_000)
                        controller.setOpen(false)
                    }
                }
                OverlayRoot(controller)
            }
        }
        return runCatching {
            manager.addView(view, params)
            overlayView = view
            layout = params
        }.onFailure { view.disposeComposition() }.isSuccess
    }

    private fun refreshPanel() {
        val view = overlayView ?: return
        val params = layout ?: return
        val show = controller.isOpen.value && !controller.isControllingScreen.value
        view.visibility = if (show) View.VISIBLE else View.INVISIBLE
        val display = resources.displayMetrics
        val expanded = controller.messages.value.isNotEmpty() || controller.isThinking.value
        params.height = minOf((display.heightPixels * 0.48f).toInt(), ((if (expanded) 340 else 150) * display.density).toInt())
        params.flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (!show) params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        runCatching { manager.updateViewLayout(view, params) }
    }

    override fun onDestroy() {
        if (active === this) active = null
        overlayView?.let {
            it.disposeComposition()
            runCatching { manager.removeView(it) }
        }
        overlayView = null
        controller.destroy()
        viewModelStore.clear()
        super.onDestroy()
    }
}
