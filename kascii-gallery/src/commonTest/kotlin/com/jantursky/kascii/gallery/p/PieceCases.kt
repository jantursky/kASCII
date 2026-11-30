package com.jantursky.kascii.gallery.p

import com.jantursky.kascii.core.AsciiPiece

/** A piece under test: its file-safe [name], whether a seed changes it, and a builder for a seed. */
internal class PieceCase(
    val name: String,
    val seeded: Boolean,
    val create: (seed: Int) -> AsciiPiece,
)

internal val pieceCases: List<PieceCase> =
    listOf(
        PieceCase("hot-air-balloon-festival", true) { hotAirBalloonFestivalPiece(it) },
        PieceCase("monorail-city-night", true) { monorailCityNightPiece(it) },
        PieceCase("shrine-in-snow", true) { shrineInSnowPiece(it) },
        PieceCase("fishing-village-dusk", true) { fishingVillageDuskPiece(it) },
        PieceCase("desert-oasis-night", true) { desertOasisNightPiece(it) },
        PieceCase("castle-fireworks", true) { castleFireworksPiece(it) },
    )
