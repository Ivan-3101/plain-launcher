package io.github.ivan3101.plain

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import io.github.ivan3101.plain.data.AppInfo
import io.github.ivan3101.plain.data.TvInput
import io.github.ivan3101.plain.ui.PlainApp
import io.github.ivan3101.plain.ui.HomeViewModel
import io.github.ivan3101.plain.ui.theme.PlainTheme

/** Plain's only screen. Android opens it when you press Home (once Plain is the default). */
class MainActivity : ComponentActivity() {

    // by viewModels(): Android creates the ViewModel the first time, and hands back
    // the same one if this Activity is recreated (e.g. after a configuration change).
    private val viewModel: HomeViewModel by viewModels()

    // Counts Home presses while Plain is already open. It's Compose state, so the UI reacts to
    // each change (PlainApp goes back to the dock and starts it fresh).
    private var homePresses by mutableIntStateOf(0)

    /**
     * Android calls this, instead of starting a second Plain, when Plain is asked to open while it's
     * already running (it's launchMode="singleTask"). Pressing Home sends a HOME intent this way.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) homePresses++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // On the home screen, Back does nothing: a home screen has nothing to go back to. Without this,
        // Back closed Plain, showing Google TV's screen underneath (or black while Plain reopened).
        // Added before the screen is built, so the screen's own Back handling (All apps, Move mode,
        // menus), which Compose adds later, always comes first: the newest handler wins.
        onBackPressedDispatcher.addCallback(this) { /* stay on the dock */ }
        setContent {
            PlainTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RectangleShape,
                    colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.background)
                ) {
                    // Watch the ViewModel's state; this screen redraws whenever it changes.
                    val state by viewModel.uiState.collectAsStateWithLifecycle()
                    PlainApp(
                        state = state,
                        onAppClick = ::openApp,
                        onToggleFavourite = viewModel::toggleFavourite,
                        onSaveFavouriteOrder = viewModel::saveFavouriteOrder,
                        onAppInfo = ::openAppInfo,
                        onUninstall = ::uninstallApp,
                        onInputClick = ::openInput,
                        onOpenSettings = ::openSettings,
                        homePresses = homePresses,
                    )
                }
            }
        }
    }

    /**
     * Each time Plain comes to the front: if its Home-button service is switched on but was stopped
     * (e.g. Plain was force-stopped), start it again, so Home keeps opening Plain.
     */
    override fun onResume() {
        super.onResume()
        // lifecycleScope: work tied to this screen. Dispatchers.IO: settings are read off the main thread.
        lifecycleScope.launch(Dispatchers.IO) { HomeButtonRepair.repairIfStopped(applicationContext) }
    }

    /** Opens [app], or shows a short message if that isn't possible. */
    private fun openApp(app: AppInfo) {
        val intent = viewModel.launchIntentFor(app)
        if (intent == null) {
            showCouldNotOpen(app)
            return
        }
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            // The app disappeared between finding the intent and starting it.
            showCouldNotOpen(app)
        }
    }

    /** Opens Android's settings page for [app]: storage, permissions, force stop, uninstall. */
    private fun openAppInfo(app: AppInfo) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", app.packageName, null),
        )
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            showCouldNotOpen(app)
        }
    }

    /**
     * Asks Android to uninstall [app]. Android shows its own "Do you want to uninstall?" dialog, so
     * nothing is removed without that confirmation. If it is removed, Android announces it, and the
     * app list (and the dock) update by themselves (AppRepository.packageChanges).
     */
    private fun uninstallApp(app: AppInfo) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.packageName, null))
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            showCouldNotOpen(app)
        }
    }

    /** Opens Android's own Settings app. */
    private fun openSettings() {
        try {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        } catch (e: ActivityNotFoundException) {
            showCouldNotOpen(getString(R.string.dock_settings))
        }
    }

    /** Switches the TV to [input] (an HDMI port or Live TV), handled by TCL's TV app. */
    private fun openInput(input: TvInput) {
        try {
            startActivity(viewModel.launchIntentFor(input))
        } catch (e: ActivityNotFoundException) {
            showCouldNotOpen(input.label)
        }
    }

    private fun showCouldNotOpen(app: AppInfo) = showCouldNotOpen(app.label)

    private fun showCouldNotOpen(name: String) {
        Toast.makeText(this, getString(R.string.app_open_failed, name), Toast.LENGTH_SHORT).show()
    }
}
