package io.github.ivan3101.plain

import android.content.ActivityNotFoundException
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import io.github.ivan3101.plain.data.AppInfo
import io.github.ivan3101.plain.data.AppRepository
import io.github.ivan3101.plain.ui.HomeScreen
import io.github.ivan3101.plain.ui.theme.PlainTheme

/** Plain's only screen. Android opens it when you press Home (once Plain is the default). */
class MainActivity : ComponentActivity() {

    private lateinit var repository: AppRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = AppRepository(this)
        setContent {
            PlainTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RectangleShape,
                    colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.background)
                ) {
                    // remember: load the list once, not every time the screen redraws.
                    val apps = remember { repository.loadApps() }
                    HomeScreen(apps = apps, onAppClick = ::openApp)
                }
            }
        }
    }

    /** Opens [app], or shows a short message if that isn't possible. */
    private fun openApp(app: AppInfo) {
        val intent = repository.launchIntentFor(app.packageName)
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

    private fun showCouldNotOpen(app: AppInfo) {
        Toast.makeText(this, getString(R.string.app_open_failed, app.label), Toast.LENGTH_SHORT).show()
    }
}
