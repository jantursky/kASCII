package com.jantursky.kascii.compose

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class ImageAdjustTest {
    private val ramp = floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f)

    @Test
    fun noneMapsEveryToneToItself() {
        assertSame(ramp, adjustTones(ramp, ImageAdjust.None))
        for (t in ramp) assertEquals(t, adjustTone(t, ImageAdjust.None))
        assertEquals(ImageAdjust(), ImageAdjust.None)
    }

    @Test
    fun invalidGammaAndThresholdAreRejected() {
        assertFailsWith<IllegalArgumentException> { ImageAdjust(gamma = 0f) }
        assertFailsWith<IllegalArgumentException> { ImageAdjust(gamma = -1f) }
        assertFailsWith<IllegalArgumentException> { ImageAdjust(threshold = 1.5f) }
        assertFailsWith<IllegalArgumentException> { ImageAdjust(threshold = -0.1f) }
    }

    @Test
    fun brightnessRaisesTonesAndClamps() {
        val out = adjustTones(ramp, ImageAdjust(brightness = 0.3f))
        assertContentEquals(
            floatArrayOf(0.3f, 0.55f, 0.8f, 1f, 1f),
            out.map { (it * 100).toInt() / 100f }.toFloatArray(),
        )
        assertEquals(0f, adjustTone(0.1f, ImageAdjust(brightness = -0.5f)))
    }

    @Test
    fun contrastSpreadsTonesAroundTheMiddle() {
        val a = ImageAdjust(contrast = 2f)
        assertEquals(0.5f, adjustTone(0.5f, a))
        assertEquals(0f, adjustTone(0.25f, a))
        assertEquals(1f, adjustTone(0.75f, a))
        assertEquals(0.4f, adjustTone(0.3f, ImageAdjust(contrast = 0.5f)), 0.001f)
    }

    @Test
    fun gammaBelowOneBrightensMidtones() {
        assertEquals(0.5f, adjustTone(0.25f, ImageAdjust(gamma = 0.5f)), 0.0001f)
        assertEquals(0.0625f, adjustTone(0.25f, ImageAdjust(gamma = 2f)), 0.0001f)
    }

    @Test
    fun invertFlipsAfterTheOtherAdjustments() {
        assertEquals(0.75f, adjustTone(0.25f, ImageAdjust(invert = true)))
        assertEquals(0.5f, adjustTone(0.25f, ImageAdjust(gamma = 0.5f, invert = true)), 0.0001f)
    }

    @Test
    fun thresholdMakesABinaryImage() {
        val a = ImageAdjust(threshold = 0.5f)
        assertEquals(0f, adjustTone(0.49f, a))
        assertEquals(1f, adjustTone(0.5f, a))
        assertEquals(1f, adjustTone(0.9f, a))
        // Threshold runs last, so invert applies before it.
        assertEquals(1f, adjustTone(0.1f, ImageAdjust(invert = true, threshold = 0.5f)))
    }

    @Test
    fun theOrderIsContrastGammaInvertThreshold() {
        // contrast 2: 0.4 -> 0.3; gamma 0.5: 0.3 -> 0.5477; invert: 0.4523; threshold 0.45 -> 1.
        val a = ImageAdjust(contrast = 2f, gamma = 0.5f, invert = true, threshold = 0.45f)
        assertEquals(1f, adjustTone(0.4f, a))
        assertEquals(0f, adjustTone(0.4f, a.copy(threshold = 0.46f)))
    }
}
