package com.kai.app.voice

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.ModelDownloadListener
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

internal enum class WakeVoiceModel { INSTALLED, REQUESTED, UNAVAILABLE }

@RequiresApi(33)
internal suspend fun requestSpanishWakeModel(context: Context, tag: String): WakeVoiceModel =
    withTimeoutOrNull(20_000) {
        suspendCancellableCoroutine { continuation ->
            val recognizer = runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context.applicationContext) }.getOrElse {
                continuation.resume(WakeVoiceModel.UNAVAILABLE)
                return@suspendCancellableCoroutine
            }
            val handler = Handler(Looper.getMainLooper())
            fun finish(result: WakeVoiceModel) {
                if (!continuation.isActive) return
                runCatching { recognizer.destroy() }
                continuation.resume(result)
            }
            continuation.invokeOnCancellation { handler.post { runCatching { recognizer.destroy() } } }
            val intent = speechIntent(tag, local = true, partial = true)
            try {
                if (Build.VERSION.SDK_INT >= 34) {
                    recognizer.triggerModelDownload(intent, context.mainExecutor, object : ModelDownloadListener {
                        override fun onProgress(progress: Int) = Unit
                        override fun onSuccess() = finish(WakeVoiceModel.INSTALLED)
                        override fun onScheduled() = finish(WakeVoiceModel.REQUESTED)
                        override fun onError(error: Int) = finish(WakeVoiceModel.UNAVAILABLE)
                    })
                } else {
                    recognizer.triggerModelDownload(intent)
                    // Android 13 queues the request but provides no completion callback.
                    handler.postDelayed({ finish(WakeVoiceModel.REQUESTED) }, 1_500)
                }
            } catch (_: Exception) {
                finish(WakeVoiceModel.UNAVAILABLE)
            }
        }
    } ?: WakeVoiceModel.REQUESTED
