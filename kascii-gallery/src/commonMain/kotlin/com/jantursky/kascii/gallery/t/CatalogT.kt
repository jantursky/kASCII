package com.jantursky.kascii.gallery.t

import com.jantursky.kascii.gallery.GalleryEntry

/** The effect and shader pieces of this set, all originals, one entry per piece, each built for a seed. */
public val galleryPiecesT: List<GalleryEntry> =
    listOf(
        GalleryEntry("plasma-ball", "Plasma ball", "effects", null) { plasmaBallPiece(it) },
        GalleryEntry("window-rain", "Window rain", "effects", null) { windowRainPiece(it) },
        GalleryEntry("smoke-rings", "Smoke rings", "effects", null) { smokeRingsPiece(it) },
        GalleryEntry("kaleidoscope", "Kaleidoscope", "shaders", null) { kaleidoscopePiece(it) },
        GalleryEntry("julia-morph", "Julia morph", "shaders", null) { juliaMorphPiece(it) },
        GalleryEntry("warp-tunnel-plasma", "Warp tunnel plasma", "shaders", null) { warpTunnelPlasmaPiece(it) },
    )
