package io.github.ivan3101.plain.ui

import io.github.ivan3101.plain.data.AppInfo
import io.github.ivan3101.plain.data.TvInput

/** Everything the home screen needs to draw, in one snapshot. */
data class HomeUiState(
    /** True until the app list has loaded for the first time. */
    val isLoading: Boolean = true,
    /** The favourite apps, in the order chosen. Only apps that are actually installed. */
    val favourites: List<AppInfo> = emptyList(),
    /** The TV's HDMI ports and tuner, HDMI first. */
    val inputs: List<TvInput> = emptyList(),
    /** Every openable app, sorted by name. */
    val allApps: List<AppInfo> = emptyList(),
)
