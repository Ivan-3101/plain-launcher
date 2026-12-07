package io.github.ivan3101.plain.ui

import io.github.ivan3101.plain.data.AppInfo

/** Everything the home screen needs to draw, in one snapshot. */
data class HomeUiState(
    /** True until the app list has loaded for the first time. */
    val isLoading: Boolean = true,
    /** Every openable app, sorted by name. */
    val allApps: List<AppInfo> = emptyList(),
)
