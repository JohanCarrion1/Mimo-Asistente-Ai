package com.kai.app.agent

import android.app.Application
import android.content.pm.ApplicationInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28])
class AgentAppsTest {
    @Test
    @Suppress("DEPRECATION")
    fun excludesBothModernAndLegacyAndroidGameClassifications() {
        val apps = AgentApps(RuntimeEnvironment.getApplication())
        assertTrue(apps.isGame(ApplicationInfo().apply { category = ApplicationInfo.CATEGORY_GAME }))
        assertTrue(apps.isGame(ApplicationInfo().apply { flags = ApplicationInfo.FLAG_IS_GAME }))
        assertFalse(apps.isGame(ApplicationInfo().apply { category = ApplicationInfo.CATEGORY_SOCIAL }))
    }
}
