package io.github.ivan3101.plain.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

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
     * Emits every time an app is installed, removed, updated, or enabled/disabled.
     *
     * Android announces these with system-wide broadcasts. callbackFlow turns "Android calls
     * our receiver" into a stream: the receiver is registered when someone starts collecting,
     * and awaitClose unregisters it when they stop, so it can't leak.
     */
    fun packageChanges(): Flow<Unit> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(Unit) // "something changed": the listener reloads everything anyway
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)  // enabled/disabled (e.g. TCL's updater)
            addAction(Intent.ACTION_PACKAGE_REPLACED) // updated
            addDataScheme("package")                  // these broadcasts carry "package:<name>"
        }
        // NOT_EXPORTED: other apps can't send us fake broadcasts; the system's still arrive.
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        awaitClose { context.unregisterReceiver(receiver) }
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
            icon = iconBitmap(result.loadIcon(packageManager)),
            banner = banner
                ?.toBitmap(BANNER_WIDTH, BANNER_HEIGHT)
                ?.asImageBitmap(),
        )
    }

    /**
     * The app's icon as a square image that fills edge to edge (the dock rounds the corners).
     *
     * Most modern icons are "adaptive": a background and a foreground layer, each drawn larger
     * than what's shown (108 units, of which the middle 72 are visible). Android normally cuts
     * them into its own mask shape. We paint both layers ourselves, enlarged 1.5x and centred,
     * so the visible middle fills the whole image. Older single-picture icons are drawn as-is.
     */
    private fun iconBitmap(drawable: Drawable): ImageBitmap {
        val size = ICON_SIZE
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        if (drawable is AdaptiveIconDrawable) {
            val inset = size / 4 // (108 - 72) / 2 of each 72 visible units, scaled to our size
            listOfNotNull(drawable.background, drawable.foreground).forEach { layer ->
                layer.mutate().setBounds(-inset, -inset, size + inset, size + inset)
                layer.draw(canvas)
            }
        } else {
            drawable.mutate().setBounds(0, 0, size, size)
            drawable.draw(canvas)
        }
        return bitmap.asImageBitmap()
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
        const val ICON_SIZE = 192 // sharp at the dock's 84 dp tile (168 px on this TV)
        const val BANNER_WIDTH = 320
        const val BANNER_HEIGHT = 180
    }
}
