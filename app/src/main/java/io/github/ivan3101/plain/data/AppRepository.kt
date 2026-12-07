package io.github.ivan3101.plain.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build

/** Finds the apps installed on the TV that can be opened. */
class AppRepository(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager

    /** Every openable app except Plain itself, sorted by name. */
    fun loadApps(): List<AppInfo> {
        // TV apps declare LEANBACK_LAUNCHER; phone-style apps (e.g. Vyla TV) only declare LAUNCHER.
        val tvApps = findAppsAnswering(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val phoneApps = findAppsAnswering(Intent.CATEGORY_LAUNCHER)

        return (tvApps + phoneApps)
            .distinctBy { it.packageName }                    // many apps declare both: keep one
            .filter { it.packageName != context.packageName } // don't list ourselves
            .sortedBy { it.label.lowercase() }
    }

    /** Asks Android which apps would open for "MAIN + [category]". */
    private fun findAppsAnswering(category: String): List<AppInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(category)
        return queryActivities(intent).map { result ->
            AppInfo(
                packageName = result.activityInfo.packageName,
                label = result.loadLabel(packageManager).toString(),
            )
        }
    }

    private fun queryActivities(intent: Intent): List<ResolveInfo> =
        // Android 13 (API 33) replaced the old way of calling this with a new one.
        // Our minSdk is 26, so we need both: the new call on 33+, the old one below.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }
}
