package io.github.ivan3101.plain.data

import android.content.Context
import android.content.Intent
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager

/** One TV input the launcher can switch to: an HDMI port or the tuner (Live TV). */
data class TvInput(
    /** The system's ID for it, e.g. "com.tcl.tvinput/.TvPassThroughService/HW15" (HDMI 1). */
    val id: String,
    /** The name the TV gives it, e.g. "HDMI 1", or your own name if you renamed it in settings. */
    val label: String,
    val kind: Kind,
) {
    /** Declared in order: HDMI ports are listed first, then the tuner. */
    enum class Kind { Hdmi, Tuner }
}

/** Finds the TV's inputs and builds the requests that switch to them. */
class InputRepository(private val context: Context) {

    // A system service: Android's register of every input on this TV. Null on non-TV devices.
    private val tvInputManager: TvInputManager? = context.getSystemService(TvInputManager::class.java)

    /** The HDMI ports and the tuner, HDMI first, in port order. */
    fun loadInputs(): List<TvInput> =
        tvInputManager?.tvInputList.orEmpty()
            .filter { it.parentId == null }    // skip devices hanging off a port (HDMI-CEC)
            .filter { !it.isHidden(context) }  // skip inputs hidden in the TV's settings
            .mapNotNull { info ->
                val kind = when (info.type) {
                    TvInputInfo.TYPE_HDMI -> TvInput.Kind.Hdmi
                    TvInputInfo.TYPE_TUNER -> TvInput.Kind.Tuner
                    else -> return@mapNotNull null // e.g. AirPlay: not a physical input
                }
                TvInput(id = info.id, label = labelOf(info), kind = kind)
            }
            // Kind first (HDMI before tuner), then ID, which follows the port order (HW15, HW16, ...).
            .sortedWith(compareBy<TvInput> { it.kind }.thenBy { it.id })

    /**
     * The request that switches the TV to [input]. The type label matters: without it,
     * TCL's web browser claims the request; with it, TCL's TV app (com.tcl.tv) handles it.
     */
    fun launchIntentFor(input: TvInput): Intent = when (input.kind) {
        TvInput.Kind.Hdmi -> Intent(Intent.ACTION_VIEW).setDataAndType(
            TvContract.buildChannelUriForPassthroughInput(input.id),
            TvContract.Channels.CONTENT_ITEM_TYPE, // "vnd.android.cursor.item/channel"
        )
        TvInput.Kind.Tuner -> Intent(Intent.ACTION_VIEW).setDataAndType(
            TvContract.buildChannelsUriForInput(input.id),
            TvContract.Channels.CONTENT_TYPE, // "vnd.android.cursor.dir/channel": its channel list
        )
    }

    /** Your custom name for the input if you set one in the TV's settings, else the TV's name. */
    private fun labelOf(info: TvInputInfo): String =
        info.loadCustomLabel(context)?.toString()?.takeIf { it.isNotBlank() }
            ?: info.loadLabel(context).toString()
}
