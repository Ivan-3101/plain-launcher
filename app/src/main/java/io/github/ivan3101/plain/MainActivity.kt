package io.github.ivan3101.plain

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.github.ivan3101.plain.data.AppInfo
import io.github.ivan3101.plain.data.AppRepository
import io.github.ivan3101.plain.ui.theme.PlainTheme

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalTvMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = AppRepository(this)
        setContent {
            PlainTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RectangleShape
                ) {
                    // remember: load the list once, not every time the screen redraws.
                    val apps = remember { repository.loadApps() }
                    AppList(apps)
                }
            }
        }
    }
}

/** A plain text list of apps, with a count on top. */
@Composable
fun AppList(apps: List<AppInfo>, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 48.dp, vertical = 27.dp)
    ) {
        item {
            Text(
                text = "${apps.size} apps found",
                style = MaterialTheme.typography.headlineSmall
            )
        }
        items(apps) { app ->
            Text(text = "${app.label}  ·  ${app.packageName}")
        }
    }
}

@Preview(showBackground = true, widthDp = 960, heightDp = 540)
@Composable
fun AppListPreview() {
    PlainTheme {
        AppList(
            listOf(
                AppInfo("com.netflix.ninja", "Netflix"),
                AppInfo("com.google.android.youtube.tv", "YouTube"),
            )
        )
    }
}
