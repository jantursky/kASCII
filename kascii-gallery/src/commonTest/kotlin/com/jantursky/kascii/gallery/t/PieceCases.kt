package com.jantursky.kascii.gallery.t

import com.jantursky.kascii.core.AsciiPiece

/** A piece under test: its file-safe [name], whether a seed changes it, and a builder for a seed. */
internal class PieceCase(
    val name: String,
    val seeded: Boolean,
    val create: (seed: Int) -> AsciiPiece,
)

internal val pieceCases: List<PieceCase> =
    listOf(
        PieceCase("plasma-ball", true) { plasmaBallPiece(it) },
        PieceCase("window-rain", true) { windowRainPiece(it) },
        PieceCase("smoke-rings", true) { smokeRingsPiece(it) },
        PieceCase("kaleidoscope", true) { kaleidoscopePiece(it) },
        PieceCase("julia-morph", true) { juliaMorphPiece(it) },
        PieceCase("warp-tunnel-plasma", true) { warpTunnelPlasmaPiece(it) },
    )
