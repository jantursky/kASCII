package com.jantursky.kascii.gallery.w

import com.jantursky.kascii.core.AsciiPiece

/** A piece under test: its file-safe [name], whether a seed changes it, and a builder for a seed. */
internal class PieceCase(
    val name: String,
    val seeded: Boolean,
    val create: (seed: Int) -> AsciiPiece,
)

internal val pieceCases: List<PieceCase> =
    listOf(
        PieceCase("pocket-watch", true) { pocketWatchPiece(it) },
        PieceCase("music-box", true) { musicBoxPiece(it) },
        PieceCase("brass-telescope", true) { brassTelescopePiece(it) },
    )
