package com.jantursky.kascii.gallery.u

import com.jantursky.kascii.core.AsciiPiece

/** A piece under test: its file-safe [name], whether a seed changes it, and a builder for a seed. */
internal class PieceCase(
    val name: String,
    val seeded: Boolean,
    val create: (seed: Int) -> AsciiPiece,
)

internal val pieceCases: List<PieceCase> =
    listOf(
        PieceCase("l-system-fern", true) { lSystemFernPiece(it) },
        PieceCase("lissajous-weave", true) { lissajousWeavePiece(it) },
        PieceCase("flow-field-particles", true) { flowFieldParticlesPiece(it) },
        PieceCase("newtons-cradle", true) { newtonsCradlePiece(it) },
        PieceCase("pendulum-wave", true) { pendulumWavePiece(it) },
        PieceCase("billiards-break", true) { billiardsBreakPiece(it) },
    )
