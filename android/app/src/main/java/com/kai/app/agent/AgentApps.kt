package com.kai.app.agent

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

class AgentApps(private val context: Context) {
    private val manager = context.packageManager

    fun launchable(): Map<String, String> = manager
        .queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .mapNotNull { result ->
            val info = result.activityInfo.applicationInfo
            val name = info.packageName
            if (name == context.packageName || isGame(info)) null
            else name to result.loadLabel(manager).toString().replace(Regex("[\\r\\n]"), " ").take(80)
        }
        .toMap()

    fun isGame(packageName: String): Boolean = try {
        isGame(manager.getApplicationInfo(packageName, 0))
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    @Suppress("DEPRECATION")
    internal fun isGame(info: ApplicationInfo): Boolean =
        info.category == ApplicationInfo.CATEGORY_GAME || (info.flags and ApplicationInfo.FLAG_IS_GAME) != 0
}
