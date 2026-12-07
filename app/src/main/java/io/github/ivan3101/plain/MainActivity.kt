package io.github.ivan3101.plain

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.graphics.RectangleShape
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import io.github.ivan3101.plain.data.AppInfo
import io.github.ivan3101.plain.data.TvInput
import io.github.ivan3101.plain.ui.DockHome
import io.github.ivan3101.plain.ui.HomeViewModel
import io.github.ivan3101.plain.ui.theme.PlainTheme

/** Plain's only screen. Android opens it when you press Home (once Plain is the default). */
class MainActivity : ComponentActivity() {

    // by viewModels(): Android creates the ViewModel the first time, and hands back
    // the same one if this Activity is recreated (e.g. after a configuration change).
    private val viewModel: HomeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PlainTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RectangleShape,
                    colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.background)
                ) {
                    // Watch the ViewModel's state; this screen redraws whenever it changes.
                    val state by viewModel.uiState.collectAsStateWithLifecycle()
                    DockHome(
                        state = state,
                        onAppClick = ::openApp,
                        onToggleFavourite = viewModel::toggleFavourite,
                        onSaveFavouriteOrder = viewModel::saveFavouriteOrder,
                        onAppInfo = ::openAppInfo,
                        onOpenInputs = {},  // D3: the Inputs panel (openInput is kept for it)
                        onOpenAllApps = {}, // D2: the All apps screen
                        onOpenSettings = ::openSettings,
                    )
                }
            }
        }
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
