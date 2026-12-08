package io.github.ivan3101.plain

import android.accessibilityservice.AccessibilityService
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Makes the Home button open Plain.
 *
 * On Google TV, Android always sends Home to Google's own launcher, whatever app is chosen as the
 * default. So this does what other launchers (e.g. Projectivy) do: it's an accessibility service,
 * which Android tells whenever a new screen comes to the front. When that screen is Google TV's
 * home screen, it immediately opens Plain instead, as if Home had been pressed.
 *
 * It only receives "a screen came to the front" events, and only from the Google TV launcher
 * (see res/xml/home_button_service.xml); it can't read what's on screen. It's switched on and off
 * in the TV's Settings > Accessibility.
 */
class HomeButtonService : AccessibilityService() {

    /**
     * Android calls this each time the service starts. Right after Plain is updated, the update has
     * closed Plain and Google TV's home screen is already showing, so no "came to the front" event
     * will arrive: open Plain now. Only then, so Plain never jumps in front of something you're
     * watching when Android restarts this service in the background for another reason.
     */
    override fun onServiceConnected() {
        super.onServiceConnected()
        if (justUpdated()) openPlain()
    }

    /** Whether the Home press now in progress was taken by Plain (so its release and repeats are too). */
    private var homeTaken = false

    /**
     * Sees each remote button press before Android acts on it. Home opens Plain straight away and is
     * swallowed, so Google TV's home screen never shows. Every other button passes through (false).
     * If Plain can't be opened, Home isn't swallowed, so it still works the normal way.
     */
    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_HOME) return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) homeTaken = openPlain()
        return homeTaken // also swallows the held repeats and the release of a taken press
    }

    /** Backup: if Google TV's home screen still comes to the front (e.g. at start-up), open Plain. */
    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        // Android gives these names as general text (CharSequence): turn them into Strings to compare.
        if (event.packageName?.toString() != GOOGLE_TV_LAUNCHER) return
        // Only the home screen itself, not other windows the Google TV launcher may show.
        if (event.className?.toString() != GOOGLE_TV_HOME_SCREEN) return
        openPlain()
    }

    /** Android calls this to interrupt feedback (speech, sounds); this service gives none. */
    override fun onInterrupt() = Unit

    /** Opens Plain with a Home request: MainActivity treats it like a Home press (fresh dock). True if it worked. */
    private fun openPlain(): Boolean {
        val home = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .setClass(this, MainActivity::class.java)
            // Needed when starting a screen from a service (there's no screen to start it from).
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            startActivity(home)
            true
        } catch (e: ActivityNotFoundException) {
            false // can't happen for our own screen; if it ever did, Google TV's home simply stays
        }
    }

    /** Whether Plain's last process ended because Plain was updated, within the last few seconds. */
    private fun justUpdated(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false // the record needs Android 11+
        val last = getSystemService(ActivityManager::class.java)
            .getHistoricalProcessExitReasons(packageName, 0, 1)
            .firstOrNull() ?: return false
        return last.reason == ApplicationExitInfo.REASON_PACKAGE_UPDATED &&
            System.currentTimeMillis() - last.timestamp < JUST_UPDATED_MILLIS
    }

    private companion object {
        const val GOOGLE_TV_LAUNCHER = "com.google.android.apps.tv.launcherx"
        const val GOOGLE_TV_HOME_SCREEN = "com.google.android.apps.tv.launcherx.home.HomeActivity"

        /** How recent an update must be for the service to reopen Plain when it starts. */
        const val JUST_UPDATED_MILLIS = 30_000L
    }
}
