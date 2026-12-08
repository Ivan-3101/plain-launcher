package io.github.ivan3101.plain.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap

/** One app that the launcher can show and open. */
data class AppInfo(
    /** The app's unique ID on the device, e.g. "com.netflix.ninja". */
    val packageName: String,
    /** The name people see, e.g. "Netflix". */
    val label: String,
    /** The square app icon. Every app has one. */
    val icon: ImageBitmap,
    /** The wide 16:9 TV banner, or null if the app doesn't have one. */
    val banner: ImageBitmap?,
    /**
     * For an icon that doesn't fill its square (a small logo with see-through edges): a dark tint
     * of the logo's own colour, for the tile behind it. Null for icons that fill the square.
     */
    val tileColor: Color? = null,
    /**
     * Whether the app can be uninstalled: true for apps you installed, false for apps built into
     * the TV (TCL's and Google's), which Android won't remove.
     */
    val canUninstall: Boolean = false,
)
