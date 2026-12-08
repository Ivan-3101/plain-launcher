package io.github.ivan3101.plain.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.alpha
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import kotlin.math.abs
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

        val icon = iconBitmap(result.loadIcon(packageManager))
        return AppInfo(
            packageName = activity.packageName,
            label = result.loadLabel(packageManager).toString(),
            icon = icon.asImageBitmap(),
            banner = banner
                ?.toBitmap(BANNER_WIDTH, BANNER_HEIGHT)
                ?.asImageBitmap(),
            // Worked out once here (on a background thread), never while drawing.
            tileColor = if (hasSeeThroughEdges(icon)) tileTint(icon) else null,
            // flags is a set of yes/no switches packed into one number; "and" picks out one switch.
            // FLAG_SYSTEM = built into the TV's software (TCL's and Google's apps): can't be uninstalled.
            canUninstall = (activity.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) == 0,
        )
    }

    /**
     * Whether the icon is a small logo with see-through space around it, rather than a picture
     * that fills its square. Checks 8 points just inside the edges (corners and middles of the
     * sides): if at least half are see-through, it's a logo. A round icon counts (its corners are).
     */
    private fun hasSeeThroughEdges(icon: Bitmap): Boolean {
        val near = EDGE_INSET
        val far = icon.width - 1 - EDGE_INSET
        val mid = icon.width / 2
        val points = listOf(
            near to near, mid to near, far to near,
            near to mid, far to mid,
            near to far, mid to far, far to far,
        )
        // alpha: how opaque a pixel is, 0 (see-through) to 255 (solid).
        val seeThrough = points.count { (x, y) -> icon.getPixel(x, y).alpha < 128 }
        return seeThrough >= points.size / 2
    }

    /**
     * A dark, calm version of the logo's main colour, for the tile behind it: same hue, less
     * saturation, low lightness. Null (keep the plain grey tile) if the logo has no real colour
     * (e.g. white or grey only), or several very different ones (e.g. Play Store's four colours),
     * where picking one would look random and muddy.
     */
    private fun tileTint(icon: Bitmap): Color? {
        // Palette looks at the picture's pixels and groups them into a few main colours ("swatches").
        // It skips near-black and near-white by default, so a white logo gives no swatch.
        val palette = Palette.from(icon).generate()
        if (isMultiColour(palette)) return null
        val swatch = palette.vibrantSwatch ?: palette.dominantSwatch ?: return null
        // HSL = hue (which colour), saturation (how strong), lightness (how bright).
        val hsl = swatch.hsl.copyOf()
        hsl[1] = hsl[1].coerceAtMost(TINT_MAX_SATURATION)
        hsl[2] = TINT_LIGHTNESS
        return Color(ColorUtils.HSLToColor(hsl))
    }

    /**
     * Whether the logo has two or more strong colours far apart on the colour wheel. "Strong" =
     * clearly coloured (not greyish, not nearly black or white) and covering a fair share of the
     * logo's coloured pixels, so a few stray pixels don't count.
     */
    private fun isMultiColour(palette: Palette): Boolean {
        // hsl[0] = hue in degrees (0-360), hsl[1] = saturation (0-1), hsl[2] = lightness (0-1).
        val colourful = palette.swatches.filter { it.hsl[1] >= 0.35f && it.hsl[2] in 0.15f..0.85f }
        val total = colourful.sumOf { it.population } // population = how many pixels have that colour
        val hues = colourful.filter { it.population >= total * 0.15f }.map { it.hsl[0] }
        // The hue wheel wraps around (350° is next to 10°), so the distance is the shorter way round.
        return hues.any { a -> hues.any { b -> minOf(abs(a - b), 360f - abs(a - b)) > MULTI_COLOUR_HUE_GAP } }
    }

    /**
     * The app's icon as a square image that fills edge to edge (the dock rounds the corners).
     *
     * Most modern icons are "adaptive": a background and a foreground layer, each drawn larger
     * than what's shown (108 units, of which the middle 72 are visible). Android normally cuts
     * them into its own mask shape. We paint both layers ourselves, enlarged 1.5x and centred,
     * so the visible middle fills the whole image. Older single-picture icons are drawn as-is.
     */
    private fun iconBitmap(drawable: Drawable): Bitmap {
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
        return bitmap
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

        /** How far in from the icon's edge (in pixels) the see-through check looks. */
        const val EDGE_INSET = 4

        /** The tile tint: saturation at most this (0-1), lightness exactly this (0 = black, 1 = white). */
        const val TINT_MAX_SATURATION = 0.55f
        const val TINT_LIGHTNESS = 0.16f

        /** Two strong colours further apart than this (degrees on the colour wheel) = a multi-colour logo. */
        const val MULTI_COLOUR_HUE_GAP = 60f
    }
}
