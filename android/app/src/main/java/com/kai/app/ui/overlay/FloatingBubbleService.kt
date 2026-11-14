package com.kai.app.ui.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.kai.app.MainActivity
import com.kai.app.R
import com.kai.app.kaiContainer
import kotlinx.coroutines.delay

/**
 * Bixby-style floating bubble overlay. A [TYPE_APPLICATION_OVERLAY] window hosts
 * a tiny draggable bubble that expands into a chat panel (text + voice + Gemini
 * fallback). Runs as a foreground service so the bubble survives leaving Mimo.
 */
class FloatingBubbleService : androidx.lifecycle.LifecycleService(),
    androidx.savedstate.SavedStateRegistryOwner, androidx.lifecycle.ViewModelStoreOwner {

    private val savedStateController = androidx.savedstate.SavedStateRegistryController.create(this)
    override val savedStateRegistry get() = savedStateController.savedStateRegistry
    override val viewModelStore = androidx.lifecycle.ViewModelStore()


    companion object {
        const val ACTION_SHOW = "com.kai.app.SHOW_VOICE_PANEL"
        fun show(context: Context, text: String, submit: Boolean): Boolean {
            if (!Settings.canDrawOverlays(context)) return false
            return runCatching {
                ContextCompat.startForegroundService(context, Intent(context, FloatingBubbleService::class.java)
                    .setAction(ACTION_SHOW).putExtra("text", text).putExtra("submit", submit))
            }.isSuccess
        }
        const val BUBBLE_DP = 64f
        const val PANEL_WIDTH_DP = 332f
        const val PANEL_HEIGHT_DP = 540f
        private const val CHANNEL_ID = "kai_bubble"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) {
                return
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ContextCompat.checkSelfPermission(
                        context,
                        android.Manifest.permission.POST_NOTIFICATIONS
                    ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    return
                }
            }
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, FloatingBubbleService::class.java),
                )
            } catch (e: Throwable) {
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingBubbleService::class.java))
        }
    }

    private lateinit var params: WindowManager.LayoutParams
    private var overlayView: ComposeView? = null
    private lateinit var controller: OverlayController
    private var screenW = 0
    private var screenH = 0

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    override fun onCreate() {
        savedStateController.performAttach()
        savedStateController.performRestore(null)
        super.onCreate()
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val dm = resources.displayMetrics
        screenW = dm.widthPixels
        screenH = dm.heightPixels
        controller = OverlayController(applicationContext)
        createChannel()
        if (applicationContext.kaiContainer.prefs.bubbleEnabled) main().post { ensureOverlay(wm) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (androidx.core.content.ContextCompat.checkSelfPermission(
                        this,
                        android.Manifest.permission.POST_NOTIFICATIONS
                    ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    stopSelf()
                    return START_NOT_STICKY
                }
            }
            startForeground(NOTIFICATION_ID, buildNotification())
        } catch (e: Throwable) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_SHOW) {
            controller.setOpen(true)
            controller.setInput(intent.getStringExtra("text").orEmpty())
            ensureOverlay(getSystemService(Context.WINDOW_SERVICE) as WindowManager)
            resizeWindow(true)
            if (intent.getBooleanExtra("submit", false)) controller.submit()
        } else if (!applicationContext.kaiContainer.prefs.bubbleEnabled) {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun ensureOverlay(wm: WindowManager) {
        if (lifecycle.currentState == androidx.lifecycle.Lifecycle.State.DESTROYED) return
        if (overlayView != null) return
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        val density = resources.displayMetrics.density
        val bubblePx = (BUBBLE_DP * density).toInt()

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@FloatingBubbleService)
            setViewTreeSavedStateRegistryOwner(this@FloatingBubbleService)
            setViewTreeViewModelStoreOwner(this@FloatingBubbleService)
            setContent {
                val isOpen by controller.isOpen.collectAsState()
                val thinking by controller.isThinking.collectAsState()
                val input by controller.input.collectAsState()
                val messages by controller.messages.collectAsState()
                LaunchedEffect(isOpen, messages.size, thinking) {
                    if (!isOpen && !applicationContext.kaiContainer.prefs.bubbleEnabled) stopSelf()
                    else resizeWindow(isOpen)
                }
                LaunchedEffect(isOpen, thinking, input) {
                    if (isOpen && !thinking && !applicationContext.kaiContainer.prefs.bubbleEnabled) {
                        delay(60_000)
                        stopSelf()
                    }
                }
                LaunchedEffect(thinking) {
                    val hidden = thinking && applicationContext.kaiContainer.prefs.screenAgentEnabled
                    overlayView?.visibility = if (hidden) android.view.View.INVISIBLE else android.view.View.VISIBLE
                    if (::params.isInitialized) {
                        resizeWindow(isOpen)
                        if (hidden) {
                            params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            runCatching { wm.updateViewLayout(overlayView, params) }
                        }
                    }
                }
                OverlayRoot(
                    controller = controller,
                    onDragBy = { dx, dy -> moveWindowBy(wm, dx, dy) },
                    onDragEnd = { persistPosition() },
                )
            }
        }
        overlayView = view
        params = WindowManager.LayoutParams(
            bubblePx,
            bubblePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (controller.bubbleX * (screenW - bubblePx).coerceAtLeast(0)).toInt()
            y = (controller.bubbleY * (screenH - bubblePx).coerceAtLeast(0)).toInt()
        }
        try {
            wm.addView(view, params)
        } catch (e: Throwable) {
            overlayView = null
            runCatching { stopSelf() }
        }
    }

    private fun moveWindowBy(wm: WindowManager, dx: Float, dy: Float) {
        val view = overlayView ?: return
        params.x = (params.x + dx.toInt())
            .coerceIn(0, (screenW - params.width).coerceAtLeast(0))
        params.y = (params.y + dy.toInt())
            .coerceIn(0, (screenH - params.height).coerceAtLeast(0))
        runCatching { wm.updateViewLayout(view, params) }
    }

    private fun persistPosition() {
        val w = params.width
        val h = params.height
        val nx = params.x.toFloat() / (screenW - w).coerceAtLeast(1)
        val ny = params.y.toFloat() / (screenH - h).coerceAtLeast(1)
        controller.onDragFinished(nx, ny)
    }

    private fun resizeWindow(open: Boolean) {
        val view = overlayView ?: return
        val density = resources.displayMetrics.density
        params.width = (if (open) PANEL_WIDTH_DP * density else BUBBLE_DP * density).toInt()
        params.height = (if (open) PANEL_HEIGHT_DP * density else BUBBLE_DP * density).toInt()
        params.x = params.x.coerceIn(0, (screenW - params.width).coerceAtLeast(0))
        params.y = params.y.coerceIn(0, (screenH - params.height).coerceAtLeast(0))
        params.gravity = Gravity.TOP or Gravity.START
        if (open && !applicationContext.kaiContainer.prefs.bubbleEnabled) {
            params.width = minOf((screenW * 0.94f).toInt(), (380 * density).toInt())
            params.height = minOf((screenH * 0.48f).toInt(), ((if (controller.messages.value.isEmpty() && !controller.isThinking.value) 132 else 340) * density).toInt())
            params.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            params.x = 0
            params.y = (24 * density).toInt()
        }
        params.flags = if (open) {
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        } else {
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        if (controller.isThinking.value && applicationContext.kaiContainer.prefs.screenAgentEnabled) {
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        params.softInputMode = if (open) {
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        } else {
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_UNSPECIFIED
        }
        runCatching { (getSystemService(Context.WINDOW_SERVICE) as WindowManager).updateViewLayout(view, params) }
    }

    // --- Notification -------------------------------------------------------

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Mimo flotante", NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Mimo")
            .setContentText("Botón flotante activo. Tócalo o arrástralo.")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentIntent)
            .build()
    }

    private fun main() = Handler(Looper.getMainLooper())

    override fun onDestroy() {
        overlayView?.let { view ->
            view.disposeComposition()
            runCatching { (getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(view) }
        }
        overlayView = null
        if (::controller.isInitialized) controller.destroy()
        com.kai.app.voice.WakeWordService.resume()
        viewModelStore.clear()
        super.onDestroy()
    }
}
