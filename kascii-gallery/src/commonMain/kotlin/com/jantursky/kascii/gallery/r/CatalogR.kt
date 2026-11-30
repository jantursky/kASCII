package com.jantursky.kascii.gallery.r

import com.jantursky.kascii.gallery.GalleryEntry

/** The night and weather scenes of this set, all originals, one entry per piece, each built for a seed. */
public val galleryPiecesR: List<GalleryEntry> =
    listOf(
        GalleryEntry("beach-bonfire", "Beach bonfire", "scenes", null) { beachBonfirePiece(it) },
        GalleryEntry("ice-fishing-night", "Ice fishing at night", "scenes", null) { iceFishingNightPiece(it) },
        GalleryEntry("blacksmith-forge", "Blacksmith forge", "scenes", null) { blacksmithForgePiece(it) },
        GalleryEntry("greenhouse-rain", "Greenhouse in rain", "scenes", null) { greenhouseRainPiece(it) },
        GalleryEntry("dock-thunderstorm", "Dock in a thunderstorm", "scenes", null) { dockThunderstormPiece(it) },
        GalleryEntry("camping-milky-way", "Camping under the Milky Way", "scenes", null) { campingMilkyWayPiece(it) },
    )
