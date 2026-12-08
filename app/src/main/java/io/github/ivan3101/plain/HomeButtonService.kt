package io.github.ivan3101.plain

import android.accessibilityservice.AccessibilityService
import android.content.ActivityNotFoundException
import android.content.Intent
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

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        // Android gives these names as general text (CharSequence): turn them into Strings to compare.
        if (event.packageName?.toString() != GOOGLE_TV_LAUNCHER) return
        // Only the home screen itself, not other windows the Google TV launcher may show.
        if (event.className?.toString() != GOOGLE_TV_HOME_SCREEN) return

        // A Home request, sent to Plain: MainActivity treats it like a Home press (fresh dock).
        val home = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .setClass(this, MainActivity::class.java)
            // Needed when starting a screen from a service (there's no screen to start it from).
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(home)
        } catch (e: ActivityNotFoundException) {
            // Can't happen for our own screen; if it ever did, Google TV's home simply stays.
        }
    }

    /** Android calls this to interrupt feedback (speech, sounds); this service gives none. */
    override fun onInterrupt() = Unit

    private companion object {
        const val GOOGLE_TV_LAUNCHER = "com.google.android.apps.tv.launcherx"
        const val GOOGLE_TV_HOME_SCREEN = "com.google.android.apps.tv.launcherx.home.HomeActivity"
    }
}
