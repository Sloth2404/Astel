package com.nocturne.music.core.utils

/**
 * Minimal summary of one display mode, decoupled from `android.view.Display.Mode` so the
 * highest-refresh-rate selection can be unit tested without a device.
 */
internal data class DisplayModeSummary(
    val id: Int,
    val width: Int,
    val height: Int,
    val refreshRate: Float,
)

/**
 * Picks the display mode with the highest refresh rate among the modes that keep the current
 * resolution ([currentWidth] x [currentHeight]).
 *
 * Returning the best mode lets the app window run at the panel's real refresh rate (for example
 * 120 Hz on a 120 Hz phone) so Compose frame-clock animations - the swipe carousel slide, the
 * the ambient background and other UI animations - are sampled on every VSYNC instead of being
 * capped at 60 Hz. Modes with a different resolution are ignored so the display resolution never
 * changes. Returns `null` when no matching mode exists.
 */
internal fun pickHighestRefreshRateMode(
    modes: List<DisplayModeSummary>,
    currentWidth: Int,
    currentHeight: Int,
): DisplayModeSummary? {
    if (modes.isEmpty()) return null
    val sameResolution = modes.filter { mode ->
        (mode.width == currentWidth && mode.height == currentHeight) ||
            (mode.width == currentHeight && mode.height == currentWidth)
    }
    if (sameResolution.isEmpty()) return null
    return sameResolution.maxByOrNull { mode ->
        if (mode.refreshRate.isFinite()) mode.refreshRate else 0f
    }
}
