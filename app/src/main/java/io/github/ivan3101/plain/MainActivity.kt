package io.github.ivan3101.plain

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import io.github.ivan3101.plain.data.AppRepository
import io.github.ivan3101.plain.ui.HomeScreen
import io.github.ivan3101.plain.ui.theme.PlainTheme

/** Plain's only screen. Android opens it when you press Home (once Plain is the default). */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = AppRepository(this)
        setContent {
            PlainTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RectangleShape,
                    colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.background)
                ) {
                    // remember: load the list once, not every time the screen redraws.
                    val apps = remember { repository.loadApps() }
                    HomeScreen(apps)
                }
            }
        }
    }
}
