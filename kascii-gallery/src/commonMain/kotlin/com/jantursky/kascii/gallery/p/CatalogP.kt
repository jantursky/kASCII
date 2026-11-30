package com.jantursky.kascii.gallery.p

import com.jantursky.kascii.gallery.GalleryEntry

/** The animated scenes of this set, all originals, one entry per piece, each built for a seed. */
public val galleryPiecesP: List<GalleryEntry> =
    listOf(
        GalleryEntry(
            "hot-air-balloon-festival",
            "Hot air balloon festival",
            "scenes",
            null,
        ) { hotAirBalloonFestivalPiece(it) },
        GalleryEntry("monorail-city-night", "Monorail city at night", "scenes", null) { monorailCityNightPiece(it) },
        GalleryEntry("shrine-in-snow", "Japanese shrine in snow", "scenes", null) { shrineInSnowPiece(it) },
        GalleryEntry("fishing-village-dusk", "Fishing village at dusk", "scenes", null) { fishingVillageDuskPiece(it) },
        GalleryEntry("desert-oasis-night", "Desert oasis at night", "scenes", null) { desertOasisNightPiece(it) },
        GalleryEntry("castle-fireworks", "Castle with fireworks", "scenes", null) { castleFireworksPiece(it) },
    )
