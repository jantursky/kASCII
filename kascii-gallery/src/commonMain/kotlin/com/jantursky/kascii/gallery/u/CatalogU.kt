package com.jantursky.kascii.gallery.u

import com.jantursky.kascii.gallery.GalleryEntry

/** The generative and physics pieces of this set, all originals, one entry per piece, each built for a seed. */
public val galleryPiecesU: List<GalleryEntry> =
    listOf(
        GalleryEntry("l-system-fern", "L-system fern", "generative", null) { lSystemFernPiece(it) },
        GalleryEntry("lissajous-weave", "Lissajous weave", "generative", null) { lissajousWeavePiece(it) },
        GalleryEntry(
            "flow-field-particles",
            "Flow field particles",
            "generative",
            null,
        ) { flowFieldParticlesPiece(it) },
        GalleryEntry("newtons-cradle", "Newton's cradle", "physics", null) { newtonsCradlePiece(it) },
        GalleryEntry("pendulum-wave", "Pendulum wave", "physics", null) { pendulumWavePiece(it) },
        GalleryEntry("billiards-break", "Billiards break", "physics", null) { billiardsBreakPiece(it) },
    )
