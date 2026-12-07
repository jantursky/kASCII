package com.jantursky.kascii.compose

import com.jantursky.kascii.core.Field
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class ImageFitTest {
    /** The tone is the x coordinate, so a crop shows which part of the image reached the field. */
    private val ramp = Field { x, _, _, _ -> x }

    /** Always 1: tells the image from the paper around it. */
    private val solid = Field { _, _, _, _ -> 1f }

    @Test
    fun stretchIsTheBaseField() {
        assertSame(solid, fitField(solid, ImageFit.Stretch, 2f))
    }

    @Test
    fun fitLeavesPaperBandsAroundAWideImageInASquare() {
        val f = fitField(solid, ImageFit.Fit, 2f)
        assertEquals(0f, f.tone(0.5f, 0.1f, 0f, 1f))
        assertEquals(0f, f.tone(0.5f, 0.9f, 0f, 1f))
        assertEquals(1f, f.tone(0.5f, 0.5f, 0f, 1f))
        // A 2:1 image in a square covers the middle half of the height.
        assertEquals(1f, f.tone(0.5f, 0.26f, 0f, 1f))
        assertEquals(0f, f.tone(0.5f, 0.24f, 0f, 1f))
    }

    @Test
    fun fitLeavesPaperBesideATallImage() {
        val f = fitField(solid, ImageFit.Fit, 0.5f)
        assertEquals(0f, f.tone(0.1f, 0.5f, 0f, 1f))
        assertEquals(1f, f.tone(0.5f, 0.5f, 0f, 1f))
    }

    @Test
    fun fitFillsTheViewWhenTheAspectsMatch() {
        val f = fitField(solid, ImageFit.Fit, 1f)
        assertEquals(1f, f.tone(0.01f, 0.01f, 0f, 1f))
        assertEquals(1f, f.tone(0.99f, 0.99f, 0f, 1f))
    }

    @Test
    fun cropKeepsTheCentreOfAWideImageInASquare() {
        val f = fitField(ramp, ImageFit.Crop, 2f)
        // The square shows the middle half of the width, 0.25..0.75 of the image.
        assertEquals(0.25f, f.tone(0f, 0.5f, 0f, 1f), 0.0001f)
        assertEquals(0.5f, f.tone(0.5f, 0.5f, 0f, 1f), 0.0001f)
        assertEquals(0.75f, f.tone(1f, 0.5f, 0f, 1f), 0.0001f)
    }

    @Test
    fun cropOfATallImageCutsTopAndBottom() {
        val tall = Field { _, y, _, _ -> y }
        val f = fitField(tall, ImageFit.Crop, 0.5f)
        assertEquals(0.25f, f.tone(0.5f, 0f, 0f, 1f), 0.0001f)
        assertEquals(0.75f, f.tone(0.5f, 1f, 0f, 1f), 0.0001f)
    }

    @Test
    fun theViewAspectDecidesWhichAxisIsTrimmed() {
        // A 2:1 image in a 4:1 view is the narrower one, so it is centred horizontally.
        val f = fitField(solid, ImageFit.Fit, 2f)
        assertEquals(0f, f.tone(0.1f, 0.5f, 0f, 4f))
        assertEquals(1f, f.tone(0.5f, 0.5f, 0f, 4f))
    }
}
