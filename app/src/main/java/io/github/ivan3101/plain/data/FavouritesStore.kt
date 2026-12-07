package io.github.ivan3101.plain.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Plain's settings file, stored privately on the TV. "by preferencesDataStore" makes sure
 * the whole app shares one instance (two instances writing one file would corrupt it).
 */
private val Context.settings: DataStore<Preferences> by preferencesDataStore(name = "plain_settings")

/** Saves the favourite apps, in the order they're shown, so they survive restarts. */
class FavouritesStore(private val context: Context) {

    /** The favourites' package names, in display order. Emits again whenever they change. */
    val favourites: Flow<List<String>> = context.settings.data.map { prefs ->
        prefs[FAVOURITES]?.let(::decode) ?: DEFAULT_FAVOURITES
    }

    /**
     * Changes the favourites. [change] receives the current list and returns the new one,
     * e.g. `update { it + "com.netflix.ninja" }`. suspend: it writes to storage, so it must
     * run in a coroutine, off the main thread.
     */
    suspend fun update(change: (List<String>) -> List<String>) {
        context.settings.edit { prefs ->
            val current = prefs[FAVOURITES]?.let(::decode) ?: DEFAULT_FAVOURITES
            prefs[FAVOURITES] = encode(change(current))
        }
    }

    private companion object {
        val FAVOURITES = stringPreferencesKey("favourites")

        /** Used until the favourites are changed for the first time. */
        val DEFAULT_FAVOURITES = listOf(
            "com.netflix.ninja",                  // Netflix
            "com.google.android.youtube.tv",      // YouTube
            "org.smarttube.beta",                 // SmartTube
            "in.startv.hotstar",                  // Hotstar
            "com.amazon.amazonvideo.livingroom",  // Prime Video
            "com.spotify.tv.android",             // Spotify
        )

        // Stored as one string, "a,b,c". Package names never contain commas.
        fun encode(packages: List<String>): String = packages.joinToString(",")
        fun decode(stored: String): List<String> = stored.split(",").filter { it.isNotBlank() }
    }
}
