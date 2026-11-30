package com.jantursky.kascii.gallery.r

import com.jantursky.kascii.core.AsciiPiece

/** A piece under test: its file-safe [name], whether a seed changes it, and a builder for a seed. */
internal class PieceCase(
    val name: String,
    val seeded: Boolean,
    val create: (seed: Int) -> AsciiPiece,
)

internal val pieceCases: List<PieceCase> =
    listOf(
        PieceCase("beach-bonfire", true) { beachBonfirePiece(it) },
        PieceCase("ice-fishing-night", true) { iceFishingNightPiece(it) },
        PieceCase("blacksmith-forge", true) { blacksmithForgePiece(it) },
        PieceCase("greenhouse-rain", true) { greenhouseRainPiece(it) },
        PieceCase("dock-thunderstorm", true) { dockThunderstormPiece(it) },
        PieceCase("camping-milky-way", true) { campingMilkyWayPiece(it) },
    )
