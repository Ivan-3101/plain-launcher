package io.github.ivan3101.plain.data

/** One app that the launcher can show and open. */
data class AppInfo(
    /** The app's unique ID on the device, e.g. "com.netflix.ninja". */
    val packageName: String,
    /** The name people see, e.g. "Netflix". */
    val label: String,
)
