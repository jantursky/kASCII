package com.jantursky.kascii.gallery.q

import com.jantursky.kascii.core.AsciiPiece

/** A piece under test: its file-safe [name], whether a seed changes it, and a builder for a seed. */
internal class PieceCase(
    val name: String,
    val seeded: Boolean,
    val create: (seed: Int) -> AsciiPiece,
)

internal val pieceCases: List<PieceCase> =
    listOf(
        PieceCase("cyberpunk-alley", true) { cyberpunkAlleyPiece(it) },
        PieceCase("spaceport-arrival", true) { spaceportArrivalPiece(it) },
        PieceCase("haunted-house-storm", true) { hauntedHouseStormPiece(it) },
        PieceCase("barn-sunrise", true) { barnSunrisePiece(it) },
        PieceCase("mountain-cable-car", true) { mountainCableCarPiece(it) },
        PieceCase("pagoda-moon-garden", true) { pagodaMoonGardenPiece(it) },
    )
