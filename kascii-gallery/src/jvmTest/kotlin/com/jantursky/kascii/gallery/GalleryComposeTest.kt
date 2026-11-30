package com.jantursky.kascii.gallery

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.jantursky.kascii.compose.AsciiPieceView
import com.jantursky.kascii.core.Motion
import com.jantursky.kascii.gallery.g.galleryPiecesG
import com.jantursky.kascii.gallery.h.galleryPiecesH
import com.jantursky.kascii.gallery.i.galleryPiecesI
import com.jantursky.kascii.gallery.j.galleryPiecesJ
import com.jantursky.kascii.gallery.k.galleryPiecesK
import com.jantursky.kascii.gallery.l.galleryPiecesL
import com.jantursky.kascii.gallery.m.galleryPiecesM
import com.jantursky.kascii.gallery.n.galleryPiecesN
import com.jantursky.kascii.gallery.o.galleryPiecesO
import com.jantursky.kascii.gallery.p.galleryPiecesP
import com.jantursky.kascii.gallery.q.galleryPiecesQ
import com.jantursky.kascii.gallery.r.galleryPiecesR
import com.jantursky.kascii.gallery.s.galleryPiecesS
import com.jantursky.kascii.gallery.t.galleryPiecesT
import com.jantursky.kascii.gallery.u.galleryPiecesU
import com.jantursky.kascii.gallery.v.galleryPiecesV
import com.jantursky.kascii.gallery.w.galleryPiecesW
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Composes every catalog piece through the real view, so a piece that cannot be drawn fails here. */
@OptIn(ExperimentalTestApi::class)
class GalleryComposeTest {
    private val entries =
        galleryPiecesA + galleryPiecesB + galleryPiecesC + galleryPiecesD + galleryPiecesE +
            galleryPiecesF + galleryPiecesG + galleryPiecesH + galleryPiecesI + galleryPiecesJ + galleryPiecesK +
            galleryPiecesL +
            galleryPiecesM +
            galleryPiecesN +
            galleryPiecesO +
            galleryPiecesP +
            galleryPiecesQ +
            galleryPiecesR +
            galleryPiecesS +
            galleryPiecesT +
            galleryPiecesU +
            galleryPiecesV +
            galleryPiecesW

    @Test
    fun catalogIsNotEmpty() {
        assertTrue(entries.size >= 26)
    }

    @Test
    fun everyPieceDrawsUnderReducedMotion() {
        for (entry in entries) {
            runDesktopComposeUiTest(640, 480) {
                setContent {
                    AsciiPieceView(
                        piece = entry.create(0),
                        modifier = Modifier.size(640.dp, 480.dp),
                        motion = Motion.Reduced,
                        contentDescription = entry.title,
                    )
                }
                onNodeWithContentDescription(entry.title).assertIsDisplayed()
            }
        }
    }

    @Test
    fun aPieceWithAGroundIsPaintedOnIt() {
        val entry = entries.first { it.create(0).meta.ground != null }
        val ground = entry.create(0).meta.ground!!
        runDesktopComposeUiTest(640, 480) {
            setContent {
                AsciiPieceView(
                    piece = entry.create(0),
                    modifier = Modifier.size(640.dp, 480.dp),
                    motion = Motion.Reduced,
                    contentDescription = entry.title,
                )
            }
            val pixels = onRoot().captureToImage().toPixelMap()
            assertEquals(ground.argb, pixels[2, 2].toArgb(), "backdrop of ${entry.id}")
        }
    }
}
