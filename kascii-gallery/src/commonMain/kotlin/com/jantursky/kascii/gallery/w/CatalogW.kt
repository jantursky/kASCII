package com.jantursky.kascii.gallery.w

import com.jantursky.kascii.gallery.GalleryEntry

/** The handcrafted object pieces of this set, all originals, one entry per piece, each built for a seed. */
public val galleryPiecesW: List<GalleryEntry> =
    listOf(
        GalleryEntry("pocket-watch", "Pocket watch", "objects", null) { pocketWatchPiece(it) },
        GalleryEntry("music-box", "Music box", "objects", null) { musicBoxPiece(it) },
        GalleryEntry("brass-telescope", "Brass telescope", "objects", null) { brassTelescopePiece(it) },
    )
