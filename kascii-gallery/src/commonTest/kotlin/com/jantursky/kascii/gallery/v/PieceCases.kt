package com.jantursky.kascii.gallery.v

import com.jantursky.kascii.core.AsciiPiece

/** A piece under test: its file-safe [name], whether a seed changes it, and a builder for a seed. */
internal class PieceCase(
    val name: String,
    val seeded: Boolean,
    val create: (seed: Int) -> AsciiPiece,
)

internal val pieceCases: List<PieceCase> =
    listOf(
        PieceCase("dodecahedron", true) { dodecahedronPiece(it) },
        PieceCase("wireframe-globe", true) { wireframeGlobePiece(it) },
        PieceCase("helix-staircase", true) { helixStaircasePiece(it) },
        PieceCase("black-hole", true) { blackHolePiece(it) },
        PieceCase("comet-pass", true) { cometPassPiece(it) },
        PieceCase("binary-stars", true) { binaryStarsPiece(it) },
    )
