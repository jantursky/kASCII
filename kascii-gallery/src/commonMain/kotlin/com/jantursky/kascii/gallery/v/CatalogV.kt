package com.jantursky.kascii.gallery.v

import com.jantursky.kascii.gallery.GalleryEntry

/** The shape and space pieces of this set, all originals, one entry per piece, each built for a seed. */
public val galleryPiecesV: List<GalleryEntry> =
    listOf(
        GalleryEntry("dodecahedron", "Dodecahedron", "shapes", null) { dodecahedronPiece(it) },
        GalleryEntry("wireframe-globe", "Wireframe globe", "shapes", null) { wireframeGlobePiece(it) },
        GalleryEntry("helix-staircase", "Helix staircase", "shapes", null) { helixStaircasePiece(it) },
        GalleryEntry("black-hole", "Black hole", "space", null) { blackHolePiece(it) },
        GalleryEntry("comet-pass", "Comet pass", "space", null) { cometPassPiece(it) },
        GalleryEntry("binary-stars", "Binary stars", "space", null) { binaryStarsPiece(it) },
    )
