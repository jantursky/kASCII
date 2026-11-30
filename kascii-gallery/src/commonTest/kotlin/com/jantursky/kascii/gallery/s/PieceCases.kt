package com.jantursky.kascii.gallery.s

import com.jantursky.kascii.core.AsciiPiece

/** A piece under test: its file-safe [name], whether a seed changes it, and a builder for a seed. */
internal class PieceCase(
    val name: String,
    val seeded: Boolean,
    val create: (seed: Int) -> AsciiPiece,
)

internal val pieceCases: List<PieceCase> =
    listOf(
        PieceCase("hummingbird", true) { hummingbirdPiece(it) },
        PieceCase("bat-cave", true) { batCavePiece(it) },
        PieceCase("octopus", true) { octopusPiece(it) },
        PieceCase("waterfall-mist", true) { waterfallMistPiece(it) },
        PieceCase("prairie-thunderstorm", true) { prairieStormPiece(it) },
        PieceCase("autumn-leaves", true) { autumnLeavesPiece(it) },
    )
