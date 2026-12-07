package com.jantursky.kascii.compose

import com.jantursky.kascii.core.ColorField
import com.jantursky.kascii.core.Field
import com.jantursky.kascii.core.Rgb

/** How [AsciiImage] places an image whose aspect ratio differs from its modifier's. */
public enum class ImageFit {
    /** Fills the modifier and ignores the image's aspect ratio. The default. */
    Stretch,

    /** Keeps the aspect ratio and shows the whole image, leaving the rest of the modifier as paper. */
    Fit,

    /** Keeps the aspect ratio and covers the modifier, cropping the overflow equally on both sides. */
    Crop,
}

/**
 * [base] placed by [fit]. [imageAspect] is the image's width over height. [viewAspect] is the view's, or null to
 * read it from each call, which is how the rasteriser passes the size of the grid it draws. Outside the image the
 * tone is 0, paper.
 */
internal fun fitField(
    base: Field,
    fit: ImageFit,
    imageAspect: Float,
    viewAspect: Float? = null,
): Field {
    if (fit == ImageFit.Stretch || imageAspect <= 0f) return base
    return Field { x, y, t, aspect ->
        val at = placeOnImage(fit, imageAspect, viewAspect ?: aspect, x, y)
        if (at == null) 0f else base.tone(at.first, at.second, t, aspect)
    }
}

/** [base] placed by [fit] the same way [fitField] places tones, so each glyph keeps the colour of its pixels. */
internal fun fitColors(
    base: ColorField,
    fit: ImageFit,
    imageAspect: Float,
    viewAspect: Float,
): ColorField {
    if (fit == ImageFit.Stretch || imageAspect <= 0f) return base
    return ColorField { x, y, t ->
        val at = placeOnImage(fit, imageAspect, viewAspect, x, y)
        if (at == null) Rgb(0) else base.color(at.first, at.second, t)
    }
}

/** The image coordinates under the view coordinates [x], [y], or null where the view shows no image. */
private fun placeOnImage(
    fit: ImageFit,
    imageAspect: Float,
    viewAspect: Float,
    x: Float,
    y: Float,
): Pair<Float, Float>? {
    val wider = imageAspect > viewAspect
    // The share of the view the image covers (Fit), or of the image the view shows (Crop), along the shorter axis.
    val share = if (wider) viewAspect / imageAspect else imageAspect / viewAspect
    val fitting = fit == ImageFit.Fit
    val at =
        when {
            fitting && wider -> x to center(y, share)
            fitting -> center(x, share) to y
            wider -> window(x, share) to y
            else -> x to window(y, share)
        }
    return if (at.first < 0f || at.first > 1f || at.second < 0f || at.second > 1f) null else at
}

/** Maps a view coordinate into an image that covers [share] of the axis, centred. Outside 0..1 is off the image. */
private fun center(
    v: Float,
    share: Float,
): Float = (v - (1f - share) / 2f) / share

/** Maps a view coordinate into the middle [share] of the image axis. */
private fun window(
    v: Float,
    share: Float,
): Float = 0.5f + (v - 0.5f) * share
