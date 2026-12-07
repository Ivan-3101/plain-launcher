package io.github.ivan3101.plain.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

/** Finds the apps installed on the TV that can be opened. */
class AppRepository(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager

    /** Every openable app except Plain itself, sorted by name. */
    fun loadApps(): List<AppInfo> {
        // TV apps declare LEANBACK_LAUNCHER; phone-style apps (e.g. Vyla TV) only declare LAUNCHER.
        // TV entries come first, so when an app has both, distinctBy keeps the TV one (which has the banner).
        val tvApps = queryActivities(launcherIntent(Intent.CATEGORY_LEANBACK_LAUNCHER))
        val phoneApps = queryActivities(launcherIntent(Intent.CATEGORY_LAUNCHER))

        return (tvApps + phoneApps)
            .distinctBy { it.activityInfo.packageName }                    // one entry per app
            .filter { it.activityInfo.packageName != context.packageName } // don't list ourselves
            .map { toAppInfo(it) }                                         // only now load the images
            .sortedBy { it.label.lowercase() }
    }

    /**
     * The intent that opens [packageName], preferring its TV screen over its phone screen.
     * Null if the app can't be opened (e.g. it was uninstalled or disabled since the list loaded).
     */
    fun launchIntentFor(packageName: String): Intent? =
        packageManager.getLeanbackLaunchIntentForPackage(packageName)
            ?: packageManager.getLaunchIntentForPackage(packageName)

    /** The message an app list sends: "open the main screen of an app in this category". */
    private fun launcherIntent(category: String) =
        Intent(Intent.ACTION_MAIN).addCategory(category)

    /** Turns Android's raw search result into our simple AppInfo, loading its images. */
    private fun toAppInfo(result: ResolveInfo): AppInfo {
        val activity = result.activityInfo
        // A banner can be set on the screen (activity) or on the whole app. Try both.
        val banner = activity.loadBanner(packageManager)
            ?: activity.applicationInfo.loadBanner(packageManager)

        return AppInfo(
            packageName = activity.packageName,
            label = result.loadLabel(packageManager).toString(),
            icon = result.loadIcon(packageManager)
                .toBitmap(ICON_SIZE, ICON_SIZE)
                .asImageBitmap(),
            banner = banner
                ?.toBitmap(BANNER_WIDTH, BANNER_HEIGHT)
                ?.asImageBitmap(),
        )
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

    /** Image sizes in pixels. Banners are 16:9, like the TV screen. */
    private companion object {
        const val ICON_SIZE = 128
        const val BANNER_WIDTH = 320
        const val BANNER_HEIGHT = 180
    }
}
