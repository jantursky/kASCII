package com.jantursky.kascii.gallery.q

import com.jantursky.kascii.gallery.GalleryEntry

/** The animated scenes of this set, all originals, one entry per piece, each built for a seed. */
public val galleryPiecesQ: List<GalleryEntry> =
    listOf(
        GalleryEntry("cyberpunk-alley", "Cyberpunk alley", "scenes", null) { cyberpunkAlleyPiece(it) },
        GalleryEntry("spaceport-arrival", "Spaceport arrival", "scenes", null) { spaceportArrivalPiece(it) },
        GalleryEntry("haunted-house-storm", "Haunted house storm", "scenes", null) { hauntedHouseStormPiece(it) },
        GalleryEntry("barn-sunrise", "Barn at sunrise", "scenes", null) { barnSunrisePiece(it) },
        GalleryEntry("mountain-cable-car", "Mountain cable car", "scenes", null) { mountainCableCarPiece(it) },
        GalleryEntry("pagoda-moon-garden", "Pagoda moon garden", "scenes", null) { pagodaMoonGardenPiece(it) },
    )
