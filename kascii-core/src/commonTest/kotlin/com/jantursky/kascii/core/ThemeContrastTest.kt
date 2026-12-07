package com.jantursky.kascii.core

import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertTrue

/** Text colours of every built-in theme must reach WCAG AA (4.5:1) against its paper. */
class ThemeContrastTest {
    private val themes =
        mapOf(
            "Light" to KasciiTheme.Light,
            "Dark" to KasciiTheme.Dark,
            "Phosphor" to KasciiTheme.Phosphor,
            "Amber" to KasciiTheme.Amber,
        )

    @Test
    fun accentMeetsAaOnPaper() {
        for ((name, theme) in themes) {
            val ratio = contrast(theme.accent, theme.paper)
            assertTrue(ratio >= AA, "$name accent contrast $ratio is below $AA")
        }
    }

    /** The warn colour is the fourth palette entry; themes with a one-colour palette use that colour. */
    @Test
    fun warnMeetsAaOnPaper() {
        for ((name, theme) in themes) {
            val warn = theme.palette[3 % theme.palette.size]
            val ratio = contrast(warn, theme.paper)
            assertTrue(ratio >= AA, "$name warn contrast $ratio is below $AA")
        }
    }

    @Test
    fun accentIsTheFirstPaletteColour() {
        for (theme in listOf(KasciiTheme.Light, KasciiTheme.Dark)) {
            assertTrue(theme.accent == theme.palette[0], "palette[0] must follow the accent")
        }
    }

    private fun contrast(
        a: Rgb,
        b: Rgb,
    ): Double {
        val x = luminance(a)
        val y = luminance(b)
        return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
    }

    private fun luminance(c: Rgb): Double {
        fun lin(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)
    }

    private companion object {
        const val AA = 4.5
    }
}
