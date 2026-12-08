package io.github.ivan3101.plain

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.edit
import kotlinx.coroutines.delay

/**
 * Keeps the Home-button service working after Plain is force-stopped.
 *
 * Force-stopping Plain (Settings > Apps > Force stop, or a "memory cleaner") makes Android stop
 * HomeButtonService AND switch it off in Settings, so Home would show Google TV's screen. When
 * Plain next opens, this switches it back on, but only after a force-stop: if you switched it off
 * yourself in Settings (the way back to Google TV's home screen), it stays off.
 *
 * It needs WRITE_SECURE_SETTINGS (the accessibility switches are "secure" settings). Apps can't ask
 * for it; it's granted once from a computer:
 *   adb shell pm grant io.github.ivan3101.plain android.permission.WRITE_SECURE_SETTINGS
 * Without it, this does nothing.
 */
internal object HomeButtonRepair {

    /** Waits between switching off and on, so Android sees two separate changes. */
    private const val SWITCH_PAUSE_MILLIS = 300L

    /** Plain's small settings file, remembering which force-stop was already dealt with. */
    private const val PREFS = "home_button_repair"
    private const val KEY_HANDLED_FORCE_STOP = "handled_force_stop_at"

    suspend fun repairIfStopped(context: Context) {
        if (context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) != PackageManager.PERMISSION_GRANTED) {
            return // not granted: can't change the setting
        }
        val resolver = context.contentResolver
        val ours = ComponentName(context, HomeButtonService::class.java)

        // The switched-on services, as one text: "package/Service:package/Service:..."
        val entries = Settings.Secure.getString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            .orEmpty()
            .split(':')
            .filter { it.isNotBlank() }
        val others = entries.filterNot { ComponentName.unflattenFromString(it) == ours }
        val switchedOn = others.size < entries.size

        if (!switchedOn) {
            // Off. Was that a force-stop (Android switches it off then)? Put it back, once per force-stop.
            // Otherwise you switched it off in Settings: leave it off.
            val forceStoppedAt = lastForceStopTime(context) ?: return
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (prefs.getLong(KEY_HANDLED_FORCE_STOP, 0L) >= forceStoppedAt) return // already dealt with
            prefs.edit { putLong(KEY_HANDLED_FORCE_STOP, forceStoppedAt) }
            switchOn(resolver, others, ours)
            return
        }

        // On. Is Android actually running it? (Its list of enabled services only has the running ones.)
        val running = context.getSystemService(AccessibilityManager::class.java)
            .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { it.resolveInfo.serviceInfo.packageName == ours.packageName && it.resolveInfo.serviceInfo.name == ours.className }
        if (running) return

        // On but not running: switch it off, then on again, which makes Android start it.
        Settings.Secure.putString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, others.joinToString(":"))
        delay(SWITCH_PAUSE_MILLIS)
        switchOn(resolver, others, ours)
    }

    /** Adds our service to the switched-on ones (keeping the others) and makes sure accessibility is on. */
    private fun switchOn(resolver: ContentResolver, others: List<String>, ours: ComponentName) {
        Settings.Secure.putString(
            resolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            (others + ours.flattenToShortString()).joinToString(":"),
        )
        Settings.Secure.putInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
    }

    /**
     * When Plain was last force-stopped, if that's the most recent way its process ended; else null.
     * Android keeps this record (Android 11+); "user requested" covers Force stop.
     */
    private fun lastForceStopTime(context: Context): Long? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val last = context.getSystemService(ActivityManager::class.java)
            .getHistoricalProcessExitReasons(context.packageName, 0, 1)
            .firstOrNull() ?: return null
        return if (last.reason == ApplicationExitInfo.REASON_USER_REQUESTED) last.timestamp else null
    }
}
