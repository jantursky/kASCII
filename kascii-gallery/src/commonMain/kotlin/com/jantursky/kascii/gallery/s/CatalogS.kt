package com.jantursky.kascii.gallery.s

import com.jantursky.kascii.gallery.GalleryEntry

/** The creature and nature pieces of this set, all originals, one entry per piece, each built for a seed. */
public val galleryPiecesS: List<GalleryEntry> =
    listOf(
        GalleryEntry("hummingbird", "Hummingbird", "creatures", null) { hummingbirdPiece(it) },
        GalleryEntry("bat-cave", "Bat cave", "creatures", null) { batCavePiece(it) },
        GalleryEntry("octopus", "Octopus", "creatures", null) { octopusPiece(it) },
        GalleryEntry("waterfall-mist", "Waterfall mist", "nature", null) { waterfallMistPiece(it) },
        GalleryEntry("prairie-thunderstorm", "Prairie thunderstorm", "nature", null) { prairieStormPiece(it) },
        GalleryEntry("autumn-leaves", "Autumn leaves", "nature", null) { autumnLeavesPiece(it) },
    )
