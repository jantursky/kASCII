package com.jantursky.kascii.compose

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jantursky.kascii.compose.internal.AsciiView
import com.jantursky.kascii.compose.internal.ClockSpec
import com.jantursky.kascii.compose.internal.FieldSource
import com.jantursky.kascii.compose.internal.asciiSemantics
import com.jantursky.kascii.core.Charset
import com.jantursky.kascii.core.Charsets
import com.jantursky.kascii.core.ColorMode
import com.jantursky.kascii.core.Fields
import com.jantursky.kascii.core.KasciiTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/** The longest side the image is sampled at: enough for Braille at small cells, cheap to sample. */
private const val MAX_SAMPLES = 512

/**
 * Draws [bitmap] as glyphs, stretched to fill [modifier]'s size. The image is sampled once per bitmap on a
 * background thread; nothing is drawn until that is done. Pass [SampledColors] as [colorMode] to color each glyph
 * like the pixels under it.
 *
 * [adjust] changes the tones before glyphs are chosen, without sampling the bitmap again and without changing
 * [SampledColors]. [fit] says how an image with another aspect ratio sits in the modifier: stretched (the default),
 * whole with paper around it, or cropped to cover it.
 */
@Composable
public fun AsciiImage(
    bitmap: ImageBitmap,
    modifier: Modifier = Modifier,
    charset: Charset = Charsets.Standard,
    cell: Dp = 8.dp,
    colorMode: ColorMode = ColorMode.Theme,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    theme: KasciiTheme = LocalKasciiTheme.current,
    contentDescription: String? = null,
    adjust: ImageAdjust = ImageAdjust.None,
    fit: ImageFit = ImageFit.Stretch,
) {
    var tones by remember(bitmap) { mutableStateOf<ImageTones?>(null) }
    var viewAspect by remember { mutableFloatStateOf(1f) }
    val sized =
        modifier.onSizeChanged { if (it.height > 0) viewAspect = it.width.toFloat() / it.height }
    val paper = theme.paper.toColor()
    LaunchedEffect(bitmap, paper) {
        val (w, h) = sampleSize(bitmap.width, bitmap.height)
        tones = withContext(Dispatchers.Default) { bitmap.toTones(w, h, paper) }
    }
    val sampled = tones
    if (sampled == null) {
        Spacer(sized.asciiSemantics(contentDescription, isText = false))
        return
    }
    // Adjusting maps the sampled tones only: the bitmap is not read again, and the colors stay as sampled.
    val adjusted = remember(sampled, adjust) { adjustTones(sampled.tones, adjust) }
    val imageAspect = bitmap.width.toFloat() / bitmap.height
    // Stretch ignores the view's shape, so a resize must not rebuild its source.
    val placeAspect = if (fit == ImageFit.Stretch) 0f else viewAspect
    val source =
        remember(sampled, adjusted, charset, colorMode, fit, imageAspect, placeAspect) {
            val field = Fields.fromTones(adjusted, sampled.width, sampled.height)
            FieldSource(
                fitField(field, fit, imageAspect, placeAspect),
                charset,
                colorMode.withSamples(sampled) { fitColors(it, fit, imageAspect, placeAspect) },
            )
        }
    AsciiView(source, cell, ClockSpec(running = false), renderer, theme, contentDescription, sized)
}

/** The image's own size, scaled down so the longer side is at most [MAX_SAMPLES]. */
internal fun sampleSize(
    width: Int,
    height: Int,
): Pair<Int, Int> {
    val scale = minOf(1f, MAX_SAMPLES.toFloat() / max(width, height))
    return max(1, (width * scale).roundToInt()) to max(1, (height * scale).roundToInt())
}
