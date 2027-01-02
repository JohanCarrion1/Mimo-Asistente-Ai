package com.kai.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kai.app.ui.navigation.KaiNavHost
import com.kai.app.ui.theme.KaiBackground
import com.kai.app.ui.theme.KaiTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        // Keep the system splash up until the first frame is ready.
        splashScreen.setKeepOnScreenCondition { false }

        setContent {
            val themeMode by application.kaiContainer.themeController.mode.collectAsStateWithLifecycle()
            KaiTheme(themeMode = themeMode) {
                Surface(modifier = Modifier.fillMaxSize(), color = KaiBackground) {
                    KaiNavHost()
                }
            }
        }
    }
}
