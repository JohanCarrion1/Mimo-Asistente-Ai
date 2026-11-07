package com.kai.app.screen.capture

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle

/** Requests the MediaProjection consent dialog, then hands the token to
 * [ScreenshotForegroundService] so the screenshot is taken in the background. */
class ScreenCaptureActivity : Activity() {

    companion object {
        private const val REQUEST_CODE = 100
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_CODE)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQUEST_CODE && resultCode == RESULT_OK && data != null) {
            ScreenshotForegroundService.start(this, resultCode, data)
        }
        finish()
        super.onActivityResult(requestCode, resultCode, data)
    }
}