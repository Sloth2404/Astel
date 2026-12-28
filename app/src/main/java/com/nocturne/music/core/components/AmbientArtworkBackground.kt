package com.nocturne.music.core.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.PowerManager
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.nocturne.music.core.artwork.ArtworkKey
import com.nocturne.music.core.data.repository.DownloadRepository
import com.nocturne.music.core.playback.boundedLruMap
import com.nocturne.music.core.utils.NocturneLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The ambient background is a very soft, low-frequency gradient. Rendering its shader at half
 * resolution (then bilinearly upscaling 2x) is visually indistinguishable while cutting fragment
 * work by ~4x, keeping the player and swipe animations smooth on low-end GPUs.
 */
private const val AMBIENT_RENDER_SCALE = 0.4f

/**
 * Artwork-colour ambient background shared by the Now Playing and Lyrics surfaces.
 *
 * Design contract:
 *  - 3–5 representative colours (dominant, secondary, accent and supporting tones) are extracted
 *    from the current album artwork asynchronously off the main thread and transformed into a
 *    rich, atmospheric 5-stop gradient (dark tinted base + four distinct colour regions).
 *  - Palettes are cached in memory (LRU) and on disk so repeated screens / launches never decode
 *    or quantize the same artwork twice.
 *  - Only independently generated colour gradients are rendered: the artwork bitmap is never
 *    enlarged, blurred, cropped or drawn as the background.
 *  - One persistent composable draws the background for both Now Playing and Lyrics; switching
 *    between them never restarts the animation or resets the palette.
 *  - Track changes interpolate every stop smoothly (~380 ms, matching the 300 ms horizontal
 *    artwork slide) while the slow ambient drift clock keeps its phase.
 *  - Low-end friendly: AGSL runtime shader on Android 13+, lightweight radial-gradient fallback
 *    below, advanced on every display frame (VSYNC-driven: 120 Hz on 120 Hz panels), paced down
 *    only under thermal pressure, paused when backgrounded / paused / occluded, and a frozen
 *    static gradient when reduced motion is requested.
 */
@Immutable
data class AmbientPalette(
    val base: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val accent: Color,
) {
    companion object {
        /** Neutral cinematic deep-ocean fallback used while artwork is missing or resolving. */
        val Fallback = AmbientPalette(
            base = Color(0xFF05070C),
            primary = Color(0xFF12344E),
            secondary = Color(0xFF1B4B55),
            tertiary = Color(0xFF342A4D),
            accent = Color(0xFF8A5A34),
        )
    }
}

internal data class AmbientHsl(
    val hue: Float,
    val saturation: Float,
    val lightness: Float,
)

/** Pure sRGB ARGB encoding (safe on JVM unit tests and matches android.graphics.Color layout). */
internal fun ambientColorToArgb(color: Color): Int {
    val a = (color.alpha.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
    val r = (color.red.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
    val g = (color.green.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
    val b = (color.blue.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}

/** Perceived brightness of an sRGB colour (0 = black, 1 = white), used to bound stop luminance. */
internal fun ambientLuma(color: Color): Float =
    0.2126f * color.red.coerceIn(0f, 1f) +
        0.7152f * color.green.coerceIn(0f, 1f) +
        0.0722f * color.blue.coerceIn(0f, 1f)

internal fun ambientColorToHsl(color: Color): AmbientHsl {
    val r = color.red.coerceIn(0f, 1f)
    val g = color.green.coerceIn(0f, 1f)
    val b = color.blue.coerceIn(0f, 1f)
    val maxC = maxOf(r, g, b)
    val minC = minOf(r, g, b)
    val lightness = (maxC + minC) * 0.5f
    val delta = maxC - minC
    if (delta <= 1e-5f) return AmbientHsl(hue = 0f, saturation = 0f, lightness = lightness)
    val saturation = if (lightness > 0.5f) {
        delta / (2f - maxC - minC)
    } else {
        delta / (maxC + minC)
    }
    val hue = when (maxC) {
        r -> ((g - b) / delta) + (if (g < b) 6f else 0f)
        g -> ((b - r) / delta) + 2f
        else -> ((r - g) / delta) + 4f
    } * 60f
    return AmbientHsl(
        hue = ((hue % 360f) + 360f) % 360f,
        saturation = saturation.coerceIn(0f, 1f),
        lightness = lightness.coerceIn(0f, 1f),
    )
}

internal fun ambientHslToColor(hue: Float, saturation: Float, lightness: Float): Color {
    val h = (((hue % 360f) + 360f) % 360f) / 360f
    val s = saturation.coerceIn(0f, 1f)
    val l = lightness.coerceIn(0f, 1f)
    if (s <= 1e-5f) return Color(l, l, l, 1f)
    val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
    val p = 2f * l - q
    fun channel(tIn: Float): Float {
        var t = tIn
        if (t < 0f) t += 1f
        if (t > 1f) t -= 1f
        return when {
            t < 1f / 6f -> p + (q - p) * 6f * t
            t < 0.5f -> q
            t < 2f / 3f -> p + (q - p) * (2f / 3f - t) * 6f
            else -> p
        }
    }
    return Color(
        red = channel(h + 1f / 3f),
        green = channel(h),
        blue = channel(h - 1f / 3f),
        alpha = 1f,
    )
}

internal fun ambientHueDistance(hueA: Float, hueB: Float): Float {
    val diff = abs(hueA - hueB) % 360f
    return if (diff > 180f) 360f - diff else diff
}

/**
 * Builds an atmospheric colour from HSL inputs while capping perceived brightness so white
 * controls/lyrics always stay legible, even for very bright yellow/green artworks.
 */
internal fun atmosphericStop(hue: Float, saturation: Float, lightness: Float, maxLuma: Float): Color {
    val limit = maxLuma.coerceIn(0.01f, 0.60f)
    var l = lightness.coerceIn(0.04f, 0.60f)
    var color = ambientHslToColor(hue, saturation, l)
    var guard = 0
    while (ambientLuma(color) > limit && guard < 48) {
        l = if (l > 0.06f) l * 0.90f else (l - 0.005f).coerceAtLeast(0.02f)
        color = ambientHslToColor(hue, saturation, l)
        guard++
    }
    return color
}

/**
 * Transforms 3-5 extracted artwork colours into a vivid but balanced 5-stop ambient palette:
 * near-black tinted base, dominant primary, distinct secondary/tertiary regions (real artwork
 * colours when available, complementary harmonics otherwise) and a bright accent. Guarantees
 * multiple hue-separated regions so the background can never collapse into a single flat colour,
 * including for grayscale or single-colour covers.
 */
internal fun buildAmbientPalette(extracted: List<Color>): AmbientPalette {
    val colors = extracted.take(5)
    if (colors.isEmpty()) return AmbientPalette.Fallback
    val hsls = colors.map(::ambientColorToHsl)
    val dominant = hsls.first()
    val avgSaturation = hsls.map { it.saturation }.average().toFloat()
    val monochrome = avgSaturation < 0.12f

    val base = atmosphericStop(
        hue = dominant.hue,
        saturation = if (monochrome) 0.22f else (dominant.saturation * 0.55f + 0.18f).coerceIn(0.22f, 0.55f),
        lightness = 0.06f,
        maxLuma = 0.075f,
    )

    if (monochrome) {
        // Grayscale artwork: five distinct tonal regions with subtle warm/cool atmospheric tinting
        // so the background still has depth and never turns into a flat grey field.
        val primary = atmosphericStop(dominant.hue + 205f, 0.16f, 0.36f, maxLuma = 0.34f)
        val secondary = atmosphericStop(dominant.hue + 175f, 0.20f, 0.28f, maxLuma = 0.29f)
        val tertiary = atmosphericStop(dominant.hue + 285f, 0.14f, 0.24f, maxLuma = 0.26f)
        val accent = atmosphericStop(dominant.hue + 32f, 0.12f, 0.46f, maxLuma = 0.42f)
        return AmbientPalette(base, primary, secondary, tertiary, accent)
    }

    val primary = atmosphericStop(
        hue = dominant.hue,
        saturation = (dominant.saturation.coerceAtLeast(0.46f) * 1.05f).coerceIn(0.42f, 0.86f),
        lightness = (dominant.lightness * 0.38f + 0.20f).coerceIn(0.26f, 0.42f),
        maxLuma = 0.34f,
    )

    // Distinct artwork colours ranked by chromatic separation from the dominant hue.
    val others = hsls.drop(1).filter { it.saturation >= 0.12f }
    val distinctOthers = others
        .sortedByDescending { candidate ->
            candidate.saturation * 0.7f + ambientHueDistance(candidate.hue, dominant.hue) / 180f -
                abs(candidate.lightness - 0.5f) * 0.35f
        }
        .filter { ambientHueDistance(it.hue, dominant.hue) >= 24f || it.saturation >= 0.25f }
    val fairHue = ambientHueDistance(dominant.hue, 32f) > 30f

    fun pickDistinct(vararg takenHues: Float): AmbientHsl? = distinctOthers.firstOrNull { candidate ->
        takenHues.all { used -> ambientHueDistance(candidate.hue, used) >= 26f }
    }

    val secondSource = pickDistinct(dominant.hue)
    val secondary = if (secondSource != null) {
        atmosphericStop(
            hue = secondSource.hue,
            saturation = (secondSource.saturation * 1.05f).coerceIn(0.40f, 0.82f),
            lightness = (secondSource.lightness * 0.35f + 0.20f).coerceIn(0.24f, 0.40f),
            maxLuma = 0.30f,
        )
    } else {
        atmosphericStop(
            hue = dominant.hue + 150f,
            saturation = (dominant.saturation * 0.9f + 0.10f).coerceIn(0.38f, 0.64f),
            lightness = 0.28f,
            maxLuma = 0.29f,
        )
    }
    val secondaryHue = ambientColorToHsl(secondary).hue

    val thirdSource = pickDistinct(dominant.hue, secondaryHue)
    val tertiary = if (thirdSource != null) {
        atmosphericStop(
            hue = thirdSource.hue,
            saturation = (thirdSource.saturation * 0.95f).coerceIn(0.35f, 0.78f),
            lightness = (thirdSource.lightness * 0.32f + 0.18f).coerceIn(0.22f, 0.38f),
            maxLuma = 0.28f,
        )
    } else {
        val harmonicHue = if (fairHue) dominant.hue + 210f else dominant.hue - 120f
        atmosphericStop(
            hue = harmonicHue,
            saturation = (dominant.saturation * 0.8f + 0.08f).coerceIn(0.32f, 0.60f),
            lightness = 0.25f,
            maxLuma = 0.27f,
        )
    }
    val tertiaryHue = ambientColorToHsl(tertiary).hue

    // Accent: a bright, chromatic tone far from the primary hue — real artwork accent when present,
    // otherwise a warm/cool complement derived from the dominant hue.
    val accentSource = hsls
        .filter { ambientHueDistance(it.hue, dominant.hue) >= 35f && it.saturation >= 0.22f }
        .maxByOrNull { it.saturation * (1f - abs(it.lightness - 0.55f)) }
        ?: hsls
            .filter { ambientHueDistance(it.hue, dominant.hue) >= 20f }
            .maxByOrNull { it.saturation }
    val accent = if (accentSource != null) {
        atmosphericStop(
            hue = accentSource.hue,
            saturation = (accentSource.saturation * 1.1f).coerceIn(0.45f, 0.90f),
            lightness = (accentSource.lightness * 0.30f + 0.34f).coerceIn(0.38f, 0.50f),
            maxLuma = 0.42f,
        )
    } else {
        atmosphericStop(
            hue = if (secondSource == null) dominant.hue + 300f else dominant.hue + 165f,
            saturation = (dominant.saturation * 0.9f + 0.18f).coerceIn(0.45f, 0.72f),
            lightness = 0.44f,
            maxLuma = 0.40f,
        )
    }

    return AmbientPalette(
        base = base,
        primary = primary,
        secondary = secondary,
        tertiary = tertiary,
        accent = accent,
    )
}

/**
 * Picks up to five representative colours from a decoded artwork bitmap: the dominant colour
 * first, then vibrant, light, muted and dark swatches that add genuinely different hues, so the
 * resulting palette includes secondary and accent colours rather than a single dominant tone.
 * Must be called off the main thread.
 */
internal fun extractRepresentativeArtworkColors(bitmap: Bitmap): List<Color> {
    val palette = try {
        Palette.from(bitmap)
            .maximumColorCount(32)
            .clearFilters()
            .generate()
    } catch (_: Exception) {
        return emptyList()
    }
    val swatches = palette.swatches.filter { it.population > 0 }
    if (swatches.isEmpty()) return emptyList()

    fun score(swatch: androidx.palette.graphics.Palette.Swatch): Float {
        val hsl = ambientColorToHsl(Color(swatch.rgb))
        val population = swatch.population.toFloat().coerceAtLeast(1f)
        val saturationWeight = 0.45f + hsl.saturation
        val lightnessWeight = when {
            hsl.lightness < 0.035f -> 0.28f
            hsl.lightness > 0.965f -> 0.30f
            hsl.lightness in 0.18f..0.82f -> 1f
            else -> 0.72f
        }
        return population * saturationWeight * lightnessWeight
    }

    val ranked = (swatches.sortedByDescending { score(it) } + swatches.sortedByDescending { it.population }).distinctBy { it.rgb }
    val chosen = ArrayList<Color>(5)

    fun isDistinct(candidate: Color, existing: Color): Boolean {
        val a = ambientColorToHsl(candidate)
        val b = ambientColorToHsl(existing)
        return ambientHueDistance(a.hue, b.hue) >= 26f ||
            abs(a.lightness - b.lightness) >= 0.20f ||
            abs(a.saturation - b.saturation) >= 0.30f
    }

    fun consider(rgb: Int?) {
        if (rgb == null || chosen.size >= 5) return
        val candidate = Color(rgb)
        if (chosen.isEmpty() || chosen.all { isDistinct(candidate, it) }) {
            chosen.add(candidate)
        }
    }

    // Lead with the most representative dominant swatch, then explicitly include vibrant /
    // accent / light / muted / dark roles before filling any remaining slots by score.
    consider(palette.dominantSwatch?.rgb)
    consider(palette.vibrantSwatch?.rgb)
    consider(palette.lightVibrantSwatch?.rgb)
    consider(palette.mutedSwatch?.rgb)
    consider(palette.darkVibrantSwatch?.rgb)
    consider(palette.lightMutedSwatch?.rgb)
    consider(palette.darkMutedSwatch?.rgb)
    for (swatch in ranked) {
        consider(swatch.rgb)
        if (chosen.size >= 5) break
    }
    return chosen
}

/**
 * Two-tier palette cache: process LRU + bounded SharedPreferences persistence keyed by
 * canonical artwork identity (size variants share one palette).
 */
internal object AmbientPaletteStore {
    private const val PREFS_NAME = "nocturne_ambient_palettes"
    private const val MAX_MEMORY_ENTRIES = 64
    private const val MAX_DISK_ENTRIES = 96
    private const val FIELD_SEPARATOR = '|'
    private const val COLOR_SEPARATOR = ','

    private val memory: MutableMap<String, AmbientPalette> = boundedLruMap(MAX_MEMORY_ENTRIES)

    /** Canonical cache key for an artwork URI (resolution variants collapse to one key). */
    internal fun cacheKey(artworkUri: String?): String? {
        val trimmed = artworkUri?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return ArtworkKey.parse(trimmed)?.value ?: trimmed
    }

    internal fun peekMemory(artworkUri: String?): AmbientPalette? =
        cacheKey(artworkUri)?.let { memory[it] }

    internal fun putMemory(artworkUri: String?, palette: AmbientPalette) {
        val key = cacheKey(artworkUri) ?: return
        memory[key] = palette
    }

    internal fun clearMemoryForTest() {
        memory.clear()
    }

    private fun diskKey(key: String): String = try {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        digest.take(12).joinToString("") { "%02x".format(it) }
    } catch (_: Exception) {
        key.hashCode().toUInt().toString(16)
    }

    internal fun serializePalette(palette: AmbientPalette, timestampMs: Long): String =
        timestampMs.toString() + FIELD_SEPARATOR + listOf(
            ambientColorToArgb(palette.base),
            ambientColorToArgb(palette.primary),
            ambientColorToArgb(palette.secondary),
            ambientColorToArgb(palette.tertiary),
            ambientColorToArgb(palette.accent),
        ).joinToString(COLOR_SEPARATOR.toString())

    internal fun deserializePalette(value: String?): AmbientPalette? {
        if (value.isNullOrBlank()) return null
        return try {
            val payload = value.substringAfter(FIELD_SEPARATOR, missingDelimiterValue = "")
            if (payload.isBlank()) return null
            val parts = payload.split(COLOR_SEPARATOR)
            if (parts.size != 5) return null
            AmbientPalette(
                base = Color(parts[0].toInt()),
                primary = Color(parts[1].toInt()),
                secondary = Color(parts[2].toInt()),
                tertiary = Color(parts[3].toInt()),
                accent = Color(parts[4].toInt()),
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun readDisk(context: Context, key: String): AmbientPalette? = try {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        deserializePalette(prefs.getString(diskKey(key), null))
    } catch (_: Exception) {
        null
    }

    private fun writeDisk(context: Context, key: String, palette: AmbientPalette) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val dKey = diskKey(key)
            prefs.edit().putString(dKey, serializePalette(palette, System.currentTimeMillis())).apply()
            val all = prefs.all
            if (all.size > MAX_DISK_ENTRIES) {
                val editor = prefs.edit()
                all.entries
                    .asSequence()
                    .filter { it.key != dKey }
                    .mapNotNull { entry ->
                        val raw = entry.value as? String ?: return@mapNotNull null
                        val ts = raw.substringBefore(FIELD_SEPARATOR).toLongOrNull() ?: return@mapNotNull null
                        ts to entry.key
                    }
                    .sortedBy { it.first }
                    .take(all.size - MAX_DISK_ENTRIES)
                    .forEach { (_, evictKey) -> editor.remove(evictKey) }
                editor.apply()
            }
        } catch (_: Exception) {
        }
    }

    private suspend fun extractRawColors(context: Context, artworkUri: String): List<Color>? {
        return try {
            val loader = context.imageLoader
            var result = loader.execute(
                ImageRequest.Builder(context)
                    .data(artworkUri)
                    .allowHardware(false)
                    .size(128)
                    .build()
            )
            if (result !is SuccessResult) {
                val localFallback = DownloadRepository.resolveLocalArtworkFallback(artworkUri)
                if (!localFallback.isNullOrBlank()) {
                    result = loader.execute(
                        ImageRequest.Builder(context)
                            .data(localFallback)
                            .allowHardware(false)
                            .size(128)
                            .build()
                    )
                }
            }
            if (result !is SuccessResult) return null
            val drawable = result.drawable
            val bitmap = (drawable as? BitmapDrawable)?.bitmap ?: drawable.toBitmap(96, 96)
            if (bitmap.width <= 0 || bitmap.height <= 0) return null
            extractRepresentativeArtworkColors(bitmap).takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            NocturneLog.w("AmbientBackground", "Artwork palette extraction failed: ${NocturneLog.describe(e)}")
            null
        }
    }

    /** Returns a cached palette or extracts it asynchronously (off the main thread). */
    suspend fun get(context: Context, artworkUri: String): AmbientPalette? = withContext(Dispatchers.IO) {
        val key = cacheKey(artworkUri) ?: return@withContext null
        memory[key]?.let { return@withContext it }
        readDisk(context, key)?.let { cached ->
            memory[key] = cached
            return@withContext cached
        }
        var colors = extractRawColors(context, artworkUri)
        if (colors == null) {
            delay(300L)
            colors = extractRawColors(context, artworkUri)
        }
        if (colors == null) return@withContext null
        val palette = buildAmbientPalette(colors)
        memory[key] = palette
        writeDisk(context, key, palette)
        palette
    }
}

/** Whether the ambient drift should advance right now. */
internal fun shouldAnimateAmbientBackground(
    isAnimating: Boolean,
    isLifecycleStarted: Boolean,
    isReducedMotion: Boolean,
    thermalStatus: Int,
    isOccludedByOpaqueCanvas: Boolean = false,
): Boolean = isAnimating &&
    isLifecycleStarted &&
    !isReducedMotion &&
    !isOccludedByOpaqueCanvas &&
    thermalStatus < PowerManager.THERMAL_STATUS_SEVERE

/**
 * Frame pacing for the slow ambient drift: 0 = advance on every display frame (VSYNC-driven, so it
 * matches the panel refresh rate - 120 Hz on a 120 Hz screen); paced down only when the device
 * reports thermal pressure.
 */
internal fun ambientFrameIntervalMs(thermalStatus: Int): Long = when {
    thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE -> 66L
    else -> 0L
}

/** Palette interpolation duration (ms): matched to the 300 ms artwork swipe transition. */
internal const val AMBIENT_PALETTE_TRANSITION_MS = 320

/**
 * Shared artwork-colour ambient background for Now Playing and Lyrics.
 *
 * Mount this once at the player surface level (above the base black backdrop, below the artwork /
 * lyrics / controls) so both screens share the same animation clock and palette.
 */
@Composable
fun AmbientArtworkBackground(
    artworkUri: String?,
    modifier: Modifier = Modifier,
    isAnimating: Boolean = true,
    isReducedMotion: Boolean = false,
    thermalStatus: Int = 0,
    isOccludedByOpaqueCanvas: Boolean = false,
    driftPausedProvider: () -> Boolean = { false },
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var targetPalette by remember {
        mutableStateOf(AmbientPaletteStore.peekMemory(artworkUri) ?: AmbientPalette.Fallback)
    }
    LaunchedEffect(artworkUri) {
        val uri = artworkUri?.trim().orEmpty()
        if (uri.isEmpty()) {
            targetPalette = AmbientPalette.Fallback
            return@LaunchedEffect
        }
        val cached = AmbientPaletteStore.peekMemory(uri)
        if (cached != null) {
            targetPalette = cached
            return@LaunchedEffect
        }
        val loaded = AmbientPaletteStore.get(context.applicationContext, uri)
        targetPalette = loaded ?: AmbientPalette.Fallback
    }

    val paletteTransition = tween<Color>(
        durationMillis = AMBIENT_PALETTE_TRANSITION_MS,
        easing = FastOutSlowInEasing,
    )
    // Kept as State<Color> objects and read only inside the draw lambdas below: reading them in
    // composition (with `by`) recomposed this composable on every frame of the 320 ms palette
    // crossfade, adding main-thread work right after every track change.
    val baseColorState = animateColorAsState(targetPalette.base, paletteTransition, label = "ambient_base")
    val primaryColorState = animateColorAsState(targetPalette.primary, paletteTransition, label = "ambient_primary")
    val secondaryColorState = animateColorAsState(targetPalette.secondary, paletteTransition, label = "ambient_secondary")
    val tertiaryColorState = animateColorAsState(targetPalette.tertiary, paletteTransition, label = "ambient_tertiary")
    val accentColorState = animateColorAsState(targetPalette.accent, paletteTransition, label = "ambient_accent")

    var lifecycleStarted by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> lifecycleStarted = true
                Lifecycle.Event.ON_STOP -> lifecycleStarted = false
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val shouldAnimate = shouldAnimateAmbientBackground(
        isAnimating = isAnimating,
        isLifecycleStarted = lifecycleStarted,
        isReducedMotion = isReducedMotion,
        thermalStatus = thermalStatus,
        isOccludedByOpaqueCanvas = isOccludedByOpaqueCanvas,
    )

    // Monotonic drift clock in seconds. Starts at a pleasing asymmetric phase for the static
    // fallback and never resets when the animation pauses/resumes (backgrounding, pause/play) or
    // when navigating between Now Playing and Lyrics.
    val timeState = remember { mutableFloatStateOf(4.2f) }
    LaunchedEffect(shouldAnimate, thermalStatus) {
        if (!shouldAnimate) return@LaunchedEffect
        val intervalMs = ambientFrameIntervalMs(thermalStatus)
        var lastFrameMs = -1L
        while (true) {
            withInfiniteAnimationFrameMillis { frameMs ->
                if (lastFrameMs < 0L) lastFrameMs = frameMs
                if (driftPausedProvider()) {
                    // Freeze the drift phase during artwork drag/transition frames so the
                    // full-screen shader does not redraw while the cover is being translated.
                    // Palette colour tweens still animate via animateColorAsState when a track
                    // changes, so background colour sync is preserved.
                    lastFrameMs = frameMs
                    return@withInfiniteAnimationFrameMillis
                }
                val elapsed = frameMs - lastFrameMs
                if (intervalMs <= 0L || elapsed >= intervalMs - 1L) {
                    timeState.floatValue += elapsed.coerceAtMost(120L) / 1000f
                    lastFrameMs = frameMs
                }
            }
        }
    }

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            AmbientShaderApi33.createShader(AMBIENT_SHADER)
        } else null
    }

    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    var hostSize by remember {
        mutableStateOf(
            IntSize(
                with(density) { configuration.screenWidthDp.dp.roundToPx() },
                with(density) { configuration.screenHeightDp.dp.roundToPx() },
            )
        )
    }

    Box(modifier = modifier.fillMaxSize().onSizeChanged { hostSize = it }) {
        val renderModifier = if (hostSize.width > 1 && hostSize.height > 1) {
            val renderWpx = (hostSize.width * AMBIENT_RENDER_SCALE).roundToInt().coerceAtLeast(1)
            val renderHpx = (hostSize.height * AMBIENT_RENDER_SCALE).roundToInt().coerceAtLeast(1)
            val layerScaleX = hostSize.width.toFloat() / renderWpx.toFloat()
            val layerScaleY = hostSize.height.toFloat() / renderHpx.toFloat()
            Modifier
                .requiredSize(
                    with(density) { renderWpx.toDp() },
                    with(density) { renderHpx.toDp() },
                )
                .graphicsLayer {
                    scaleX = layerScaleX
                    scaleY = layerScaleY
                    transformOrigin = TransformOrigin(0f, 0f)
                }
        } else Modifier
        if (shader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val shaderBrush = remember(shader) { ShaderBrush(shader) }
            Spacer(
                modifier = renderModifier
                    .drawBehind {
                        AmbientShaderApi33.updateUniforms(
                            shader = shader,
                            width = size.width,
                            height = size.height,
                            time = timeState.floatValue,
                            baseColor = ambientColorToArgb(baseColorState.value),
                            primaryColor = ambientColorToArgb(primaryColorState.value),
                            secondaryColor = ambientColorToArgb(secondaryColorState.value),
                            tertiaryColor = ambientColorToArgb(tertiaryColorState.value),
                            accentColor = ambientColorToArgb(accentColorState.value),
                        )
                        drawRect(brush = shaderBrush)
                    }
            )
        } else {
            Spacer(
                modifier = renderModifier
                    .drawBehind {
                        drawAmbientGradientFallback(
                            time = timeState.floatValue,
                            base = baseColorState.value,
                            primary = primaryColorState.value,
                            secondary = secondaryColorState.value,
                            tertiary = tertiaryColorState.value,
                            accent = accentColorState.value,
                            width = size.width,
                            height = size.height,
                        )
                    }
            )
        }
        // Static readability scrim: light at the top/middle so the colours breathe, deeper toward
        // the title, progress bar and transport controls at the bottom.
        val scrimBrush = remember {
            Brush.verticalGradient(
                0.00f to Color.Black.copy(alpha = 0.12f),
                0.22f to Color.Black.copy(alpha = 0.02f),
                0.52f to Color.Black.copy(alpha = 0.10f),
                0.78f to Color.Black.copy(alpha = 0.42f),
                1.00f to Color.Black.copy(alpha = 0.66f),
            )
        }
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(brush = scrimBrush)
                }
        )
    }
}

/**
 * Lightweight gradient fallback (no AGSL, no blur): overlapping soft radial colour regions over
 * a base wash. Also serves as the static gradient when motion is paused.
 */
internal fun DrawScope.drawAmbientGradientFallback(
    time: Float,
    base: Color,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    accent: Color,
    width: Float,
    height: Float,
) {
    val w = width.coerceAtLeast(1f)
    val h = height.coerceAtLeast(1f)
    val maxDim = max(w, h)
    drawRect(base)
    drawRect(
        brush = Brush.linearGradient(
            0.0f to primary.copy(alpha = 0.62f),
            0.40f to secondary.copy(alpha = 0.46f),
            0.75f to tertiary.copy(alpha = 0.40f),
            1.0f to Color.Transparent,
            start = Offset(0f, 0f),
            end = Offset(w, h),
        )
    )
    fun blob(color: Color, centerX: Float, centerY: Float, radiusFraction: Float, alpha: Float) {
        val radius = maxDim * radiusFraction
        if (radius <= 0f) return
        val center = Offset(
            centerX.coerceIn(-radius * 0.25f, w + radius * 0.25f),
            centerY.coerceIn(-radius * 0.25f, h + radius * 0.25f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                0.00f to color.copy(alpha = alpha),
                0.32f to color.copy(alpha = alpha * 0.80f),
                0.66f to color.copy(alpha = alpha * 0.36f),
                1.00f to Color.Transparent,
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
    }
    // Five overlapping, slowly drifting colour regions (periods ~19-30 s).
    blob(primary, w * (0.20f + 0.08f * sin(time * 0.30f)), h * (0.20f + 0.07f * cos(time * 0.24f)), 0.95f, 0.90f)
    blob(secondary, w * (0.82f + 0.07f * cos(time * 0.26f)), h * (0.26f + 0.08f * sin(time * 0.31f)), 0.90f, 0.84f)
    blob(tertiary, w * (0.24f + 0.09f * cos(time * 0.22f)), h * (0.66f + 0.07f * sin(time * 0.28f)), 0.86f, 0.76f)
    blob(accent, w * (0.78f + 0.08f * sin(time * 0.33f)), h * (0.58f + 0.06f * cos(time * 0.21f)), 0.62f, 0.58f)
    blob(primary, w * (0.52f + 0.10f * sin(time * 0.27f)), h * (0.06f + 0.05f * cos(time * 0.29f)), 0.78f, 0.60f)
    // Vertical depth: richer colours in the upper/middle band, deeper into the controls area.
    drawRect(
        brush = Brush.verticalGradient(
            0.00f to Color.Transparent,
            0.48f to base.copy(alpha = 0.06f),
            0.78f to base.copy(alpha = 0.46f),
            1.00f to base.copy(alpha = 0.80f),
        )
    )
}

/**
 * AGSL fluid gradient (Android 13+). Five overlapping, softly blended colour regions drift with
 * angular speeds 0.21-0.33 rad/s (periods ~19-30 s) so the movement is slow and almost
 * imperceptible. Kernels use exp(-d²) for wide, soft falloffs — no hard boundaries or banding.
 */
private const val AMBIENT_SHADER = """
    uniform float2 resolution;
    uniform float2 c1;
    uniform float2 c2;
    uniform float2 c3;
    uniform float2 c4;
    uniform float2 c5;
    layout(color) uniform half4 baseColor;
    layout(color) uniform half4 primaryColor;
    layout(color) uniform half4 secondaryColor;
    layout(color) uniform half4 tertiaryColor;
    layout(color) uniform half4 accentColor;

    half4 main(in float2 fragCoord) {
        float2 res = max(resolution, float2(1.0, 1.0));
        float2 uv = fragCoord / res;
        float aspect = res.x / res.y;
        float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.5);

        // The five drifting cloud centres are computed once per frame on the CPU (in
        // updateUniforms) and passed as uniforms; the fragment shader only evaluates the soft
        // Gaussian falloffs - zero trigonometry per pixel for the 120 fps full-screen pass.

        // Soft base wash so the middle of the screen is never a flat dark block: primary on the
        // left blends into secondary on the right, fading into the dark base toward the bottom.
        half4 topWash = mix(primaryColor, secondaryColor, clamp(uv.x, 0.0, 1.0));
        float washAmount = (1.0 - smoothstep(0.0, 0.92, uv.y)) * 0.52 + 0.10;
        half4 col = mix(baseColor, topWash, washAmount);

        // Five overlapping, softly blended colour regions (wide Gaussian falloffs, no hard edges).
        float a1 = exp(-dot(p - c1, p - c1) * 5.0);
        col = mix(col, primaryColor, a1 * 0.86);

        float a2 = exp(-dot(p - c2, p - c2) * 4.6);
        col = mix(col, secondaryColor, a2 * 0.86);

        float a3 = exp(-dot(p - c3, p - c3) * 5.2);
        col = mix(col, tertiaryColor, a3 * 0.80);

        float a4 = exp(-dot(p - c4, p - c4) * 5.0);
        col = mix(col, accentColor, a4 * 0.66);

        float a5 = exp(-dot(p - c5, p - c5) * 6.6);
        col = mix(col, mix(primaryColor, secondaryColor, 0.5), a5 * 0.50);

        // Vertical depth: keep the colours visible behind the cover, deepen toward the controls.
        float vertical = smoothstep(0.32, 1.02, uv.y);
        col = mix(col, baseColor, vertical * 0.56);

        // Soft vignette so edges never show a harsh boundary.
        float2 vp = float2(uv.x - 0.5, uv.y - 0.5);
        float vignette = smoothstep(0.50, 0.95, length(vp));
        return mix(col, baseColor, vignette * 0.34);
    }
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object AmbientShaderApi33 {
    fun createShader(agsl: String): android.graphics.Shader? =
        runCatching<android.graphics.Shader> { android.graphics.RuntimeShader(agsl) }.getOrNull()

    fun updateUniforms(
        shader: android.graphics.Shader,
        width: Float,
        height: Float,
        time: Float,
        baseColor: Int,
        primaryColor: Int,
        secondaryColor: Int,
        tertiaryColor: Int,
        accentColor: Int,
    ) {
        val rt = shader as? android.graphics.RuntimeShader ?: return
        val aspect = width.coerceAtLeast(1f) / height.coerceAtLeast(1f)
        val t = time
        rt.setFloatUniform("resolution", width, height)
        rt.setFloatUniform("c1", (-0.34f + 0.10f * sin(t * 0.30f)) * aspect, -0.24f + 0.08f * cos(t * 0.24f))
        rt.setFloatUniform("c2", (0.34f + 0.09f * cos(t * 0.26f)) * aspect, -0.10f + 0.09f * sin(t * 0.31f))
        rt.setFloatUniform("c3", (-0.28f + 0.11f * cos(t * 0.22f)) * aspect, 0.20f + 0.08f * sin(t * 0.28f))
        rt.setFloatUniform("c4", (0.32f + 0.10f * sin(t * 0.33f)) * aspect, 0.26f + 0.07f * cos(t * 0.21f))
        rt.setFloatUniform("c5", (0.02f + 0.14f * sin(t * 0.27f)) * aspect, -0.34f + 0.06f * cos(t * 0.29f))
        rt.setColorUniform("baseColor", baseColor)
        rt.setColorUniform("primaryColor", primaryColor)
        rt.setColorUniform("secondaryColor", secondaryColor)
        rt.setColorUniform("tertiaryColor", tertiaryColor)
        rt.setColorUniform("accentColor", accentColor)
    }
}
