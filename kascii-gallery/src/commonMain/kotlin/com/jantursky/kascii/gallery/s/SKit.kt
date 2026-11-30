package com.jantursky.kascii.gallery.s

import com.jantursky.kascii.core.Grid
import com.jantursky.kascii.core.Noise
import com.jantursky.kascii.core.Rgb
import com.jantursky.kascii.core.Rng
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal const val SCOLS = 192
internal const val SROWS = 48
internal const val SCELLS = SCOLS * SROWS

/** One cell is 2.2 times taller than wide, so a row is this many width units. */
internal const val S_ROW_U = 2.2f
internal const val STAU = 6.2831855f

/** Halftone glyphs of a gradient, from empty to dense. */
internal const val S_HALFTONE = " ·•●"

private const val S_NONE = 0.toChar()

/** A color as floats in 0..1, used for blending before the final snap to a palette. */
internal class SCol(
    val r: Float,
    val g: Float,
    val b: Float,
) {
    fun mix(
        o: SCol,
        t: Float,
    ): SCol = SCol(r + (o.r - r) * t, g + (o.g - g) * t, b + (o.b - b) * t)

    fun scale(k: Float): SCol = SCol(r * k, g * k, b * k)
}

internal fun scol(hex: String): SCol = Rgb.fromHex(hex).let { SCol(it.red / 255f, it.green / 255f, it.blue / 255f) }

internal fun sramp(
    steps: Int,
    vararg stops: SCol,
): List<SCol> =
    (0 until steps).map { k ->
        val p = k.toFloat() / (steps - 1) * (stops.size - 1)
        val i = min(p.toInt(), stops.size - 2)
        stops[i].mix(stops[i + 1], p - i)
    }

internal fun sclamp01(v: Float): Float =
    if (v < 0f) {
        0f
    } else if (v > 1f) {
        1f
    } else {
        v
    }

internal fun ssmooth(
    a: Float,
    b: Float,
    v: Float,
): Float {
    val k = sclamp01((v - a) / (b - a))
    return k * k * (3f - 2f * k)
}

internal fun sgauss(
    x: Float,
    c: Float,
    w: Float,
): Float = exp(-((x - c) / w) * ((x - c) / w))

/** An int in [lo], [hi) from [this]. */
internal fun Rng.sIntIn(
    lo: Int,
    hi: Int,
): Int = lo + int(hi - lo)

internal fun sfract(v: Float): Float = v - floor(v)

internal val S_BAYER: FloatArray =
    floatArrayOf(0f, 8f, 2f, 10f, 12f, 4f, 14f, 6f, 3f, 11f, 1f, 9f, 15f, 7f, 13f, 5f)
        .map { (it + 0.5f) / 16f - 0.5f }
        .toFloatArray()

/** A tiling table of value noise, so a lookup is two lerps instead of eight hashes. */
internal class SLattice(
    seed: Int,
    salt: Int = 0,
) {
    private val table = FloatArray(256 * 256) { Noise.hash(it and 255, it shr 8, salt, seed) }

    fun at(
        x: Float,
        y: Float,
    ): Float {
        val xf = floor(x)
        val yf = floor(y)
        val fx = (x - xf).let { it * it * (3f - 2f * it) }
        val fy = (y - yf).let { it * it * (3f - 2f * it) }
        val x0 = xf.toInt() and 255
        val x1 = (x0 + 1) and 255
        val y0 = (yf.toInt() and 255) shl 8
        val y1 = ((yf.toInt() + 1) and 255) shl 8
        val a = table[y0 + x0] + (table[y0 + x1] - table[y0 + x0]) * fx
        val b = table[y1 + x0] + (table[y1 + x1] - table[y1 + x0]) * fx
        return a + (b - a) * fy
    }

    fun fbm(
        x: Float,
        y: Float,
        octaves: Int,
    ): Float {
        var sum = 0f
        var amp = 0.5f
        var norm = 0f
        var f = 1f
        repeat(octaves) {
            sum += amp * at(x * f, y * f)
            norm += amp
            amp *= 0.5f
            f *= 2f
        }
        return sum / norm
    }
}

/** The colors a scene can show, with a 5 bits per channel table that snaps any computed color to the nearest. */
internal class SPalette(
    colors: List<SCol>,
) {
    private val lut = IntArray(32768)

    init {
        val argb = IntArray(colors.size) { packed(colors[it].r, colors[it].g, colors[it].b) }
        for (k in lut.indices) {
            val r = (((k shr 10) and 31) + 0.5f) / 32f
            val g = (((k shr 5) and 31) + 0.5f) / 32f
            val b = ((k and 31) + 0.5f) / 32f
            var best = 0
            var bd = Float.MAX_VALUE
            for (i in colors.indices) {
                val dr = colors[i].r - r
                val dg = colors[i].g - g
                val db = colors[i].b - b
                val d = 0.35f * dr * dr + 0.45f * dg * dg + 0.2f * db * db
                if (d < bd) {
                    bd = d
                    best = i
                }
            }
            lut[k] = argb[best]
        }
    }

    fun pick(
        r: Float,
        g: Float,
        b: Float,
    ): Int =
        lut[
            ((sclamp01(r) * 31.99f).toInt() shl 10) or
                ((sclamp01(g) * 31.99f).toInt() shl 5) or
                (sclamp01(b) * 31.99f).toInt(),
        ]

    private fun packed(
        r: Float,
        g: Float,
        b: Float,
    ): Int = Rgb((r * 255f).roundToInt(), (g * 255f).roundToInt(), (b * 255f).roundToInt()).argb
}

/**
 * A full-grid canvas of float colors. [cov] is the coverage of a cell: 0 to 1 is a halftone of dots, above 1.4 is a
 * solid block. [ch] overrides the glyph of a cell when it is not zero.
 */
internal class SFrame {
    val r = FloatArray(SCELLS)
    val g = FloatArray(SCELLS)
    val b = FloatArray(SCELLS)
    val cov = FloatArray(SCELLS)
    val ch = CharArray(SCELLS)

    fun clear() {
        r.fill(0f)
        g.fill(0f)
        b.fill(0f)
        cov.fill(0f)
        ch.fill(S_NONE)
    }

    fun copyFrom(o: SFrame) {
        o.r.copyInto(r)
        o.g.copyInto(g)
        o.b.copyInto(b)
        o.cov.copyInto(cov)
        o.ch.copyInto(ch)
    }

    /** Paints a cell outright, replacing whatever was there. */
    fun put(
        x: Int,
        y: Int,
        c: SCol,
        coverage: Float = SOLID,
        glyph: Char = S_NONE,
    ) {
        if (x < 0 || x >= SCOLS || y < 0 || y >= SROWS) return
        val i = y * SCOLS + x
        r[i] = c.r
        g[i] = c.g
        b[i] = c.b
        cov[i] = coverage
        ch[i] = glyph
    }

    /** Lays every cell of [o] that has coverage over this canvas. */
    fun over(o: SFrame) {
        for (i in 0 until SCELLS) {
            if (o.cov[i] <= 0f) continue
            r[i] = o.r[i]
            g[i] = o.g[i]
            b[i] = o.b[i]
            cov[i] = o.cov[i]
            ch[i] = o.ch[i]
        }
    }

    /** Blends a haze of color [c] and thickness [d] (0..1) over cell [i]; solids are tinted, gaps fill with dots. */
    fun haze(
        i: Int,
        c: SCol,
        d: Float,
    ) {
        r[i] += (c.r - r[i]) * d
        g[i] += (c.g - g[i]) * d
        b[i] += (c.b - b[i]) * d
        if (cov[i] < 1.4f) cov[i] += (1f - cov[i]) * d * 0.9f
    }

    /** Adds light of color [c] with strength [k] to cell [i]. */
    fun light(
        i: Int,
        c: SCol,
        k: Float,
    ) {
        r[i] += c.r * k
        g[i] += c.g * k
        b[i] += c.b * k
        if (cov[i] < 1.4f && k > cov[i]) cov[i] = min(1f, k)
    }

    /** Turns the canvas into glyphs and palette colors. */
    fun output(
        grid: Grid,
        palette: SPalette,
    ) {
        for (y in 0 until SROWS) {
            for (x in 0 until SCOLS) {
                val i = y * SCOLS + x
                val c = cov[i]
                if (c > 1.4f) {
                    val o = ch[i]
                    grid.glyphs[i] =
                        if (o != S_NONE) {
                            o
                        } else if (c > 1.95f) {
                            '█'
                        } else if (c > 1.7f) {
                            '▓'
                        } else {
                            '▒'
                        }
                    grid.colors[i] = palette.pick(r[i], g[i], b[i])
                    continue
                }
                if (ch[i] != S_NONE && c > 0.05f) {
                    grid.glyphs[i] = ch[i]
                    grid.colors[i] = palette.pick(r[i], g[i], b[i])
                    continue
                }
                val q = c * 3f + S_BAYER[(y and 3) * 4 + (x and 3)]
                val idx = min(3, (q + 0.5f).toInt())
                if (idx <= 0) {
                    grid.glyphs[i] = ' '
                    grid.colors[i] = 0
                } else {
                    grid.glyphs[i] = S_HALFTONE[idx]
                    grid.colors[i] = palette.pick(r[i], g[i], b[i])
                }
            }
        }
    }

    companion object {
        const val SOLID = 2f
    }
}

/** [t] wrapped into 0 until [loop], so a piece repeats exactly every [loop] seconds. */
internal fun sLoopTime(
    t: Float,
    loop: Float,
): Float = t - floor(t / loop) * loop

/** A random stream for [seed], kept apart from other streams of the same seed by [salt]. */
internal fun sRng(
    seed: Int,
    salt: Int,
): Rng = Rng(seed * 1_000_003L + salt * 7919L + 17L)

/** Sets cell [i] to the color [r], [g], [b] with [coverage] and [glyph] (zero for no glyph override). */
internal fun SFrame.set(
    i: Int,
    r: Float,
    g: Float,
    b: Float,
    coverage: Float,
    glyph: Char = 0.toChar(),
) {
    this.r[i] = r
    this.g[i] = g
    this.b[i] = b
    cov[i] = coverage
    ch[i] = glyph
}

/** Writes [text] left to right from cell [x], [y] in color [c] over a solid [back] so it reads on any field. */
internal fun SFrame.text(
    x: Int,
    y: Int,
    text: String,
    c: SCol,
    back: SCol? = null,
) {
    for (k in text.indices) {
        val cx = x + k
        if (cx < 0 || cx >= SCOLS || y < 0 || y >= SROWS) continue
        val ch = text[k]
        if (ch == ' ') {
            if (back != null) put(cx, y, back, 2f, ' ')
            continue
        }
        put(cx, y, c, 2f, ch)
    }
}

/**
 * Sets cell [i] from a light value [lr], [lg], [lb]: dim light becomes a halftone of dots in the full color, light
 * above [knee] becomes shaded blocks, so one float field reads as both texture and fill.
 */
internal fun SFrame.tone(
    i: Int,
    lr: Float,
    lg: Float,
    lb: Float,
    knee: Float = 0.24f,
) {
    val lum = 0.35f * lr + 0.45f * lg + 0.2f * lb
    val cov =
        if (lum < knee) {
            lum / knee * 0.92f
        } else {
            1.45f + min(0.55f, (lum - knee) * 1.1f)
        }
    val k = if (cov > 1.4f) 1f else 1f / max(0.4f, lum / knee * 0.92f)
    set(i, lr * k, lg * k, lb * k, cov)
}

/** Centre of cell column [x] in width units. */
internal fun scx(x: Int): Float = x + 0.5f

/** Centre of cell row [y] in width units. */
internal fun scy(y: Int): Float = (y + 0.5f) * S_ROW_U

/** Two lattice layers crossfaded so a field flows forever: [phase] is 0..1 per loop, [travel] the distance per loop. */
internal fun SLattice.flow(
    x: Float,
    y: Float,
    phase: Float,
    travel: Float,
    octaves: Int,
): Float {
    val a = sfract(phase)
    val b = sfract(phase + 0.5f)
    val wa = 1f - abs(2f * a - 1f)
    val va = fbm(x, y - a * travel, octaves)
    val vb = fbm(x + 17.3f, y - b * travel + 31.7f, octaves)
    return va * wa + vb * (1f - wa)
}

/**
 * Paints a lit ellipsoid centred at [cx], [cy] (width units) with radii [rx], [ry] turned by [angle]. The colour runs
 * from [top] to [bottom] along the ellipse's own y axis, light comes from ([lx], [ly], [lz]) and [rim] adds an edge
 * glow. With [alpha] below 1 the shape is laid over what is there as a haze instead of replacing it.
 */
internal fun SFrame.ellipsoid(
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    angle: Float,
    top: SCol,
    bottom: SCol = top,
    lx: Float = 0.45f,
    ly: Float = -0.6f,
    lz: Float = 0.66f,
    ambient: Float = 0.3f,
    alpha: Float = 1f,
    rim: SCol? = null,
    rimK: Float = 0f,
    knee: Float = 0.12f,
    texture: ((Float, Float) -> Float)? = null,
) {
    val ca = cos(angle)
    val sa = sin(angle)
    val ext = max(rx, ry) + 1f
    val y0 = max(0, floor((cy - ext) / S_ROW_U).toInt())
    val y1 = min(SROWS - 1, floor((cy + ext) / S_ROW_U).toInt() + 1)
    val x0 = max(0, floor(cx - ext).toInt())
    val x1 = min(SCOLS - 1, floor(cx + ext).toInt() + 1)
    for (y in y0..y1) {
        for (x in x0..x1) {
            val dx = scx(x) - cx
            val dy = scy(y) - cy
            val u = (dx * ca + dy * sa) / rx
            val v = (-dx * sa + dy * ca) / ry
            val q = u * u + v * v
            if (q >= 1f) continue
            val nz = sqrt(1f - q)
            val nx = u * ca - v * sa
            val ny = u * sa + v * ca
            val lit = max(0f, nx * lx + ny * ly + nz * lz)
            val k = (ambient + (1f - ambient) * lit) * (texture?.invoke(scx(x), scy(y)) ?: 1f)
            val m = (v + 1f) * 0.5f
            var r = (top.r + (bottom.r - top.r) * m) * k
            var g = (top.g + (bottom.g - top.g) * m) * k
            var b = (top.b + (bottom.b - top.b) * m) * k
            if (rim != null) {
                val e = (1f - nz) * (1f - nz) * rimK
                r += rim.r * e
                g += rim.g * e
                b += rim.b * e
            }
            val i = y * SCOLS + x
            if (alpha >= 1f) {
                tone(i, r, g, b, knee)
            } else {
                haze(i, SCol(r, g, b), alpha * (0.4f + 0.6f * nz))
            }
        }
    }
}

/** Draws a line from ([x0], [y0]) to ([x1], [y1]) in width units in colour [c]; a zero [glyph] picks one by slope. */
internal fun SFrame.stroke(
    x0: Float,
    y0: Float,
    x1: Float,
    y1: Float,
    c: SCol,
    glyph: Char = 0.toChar(),
) {
    val dx = x1 - x0
    val dy = (y1 - y0) / S_ROW_U
    val n = (max(abs(dx), abs(dy)) * 1.5f).toInt() + 1
    val g =
        if (glyph != 0.toChar()) {
            glyph
        } else if (abs(dy) > 1.6f * abs(dx)) {
            '|'
        } else if (abs(dy) < 0.35f * abs(dx)) {
            '-'
        } else if (dx * dy > 0f) {
            '\\'
        } else {
            '/'
        }
    for (k in 0..n) {
        val p = k.toFloat() / n
        put(floor(x0 + dx * p).toInt(), floor(y0 / S_ROW_U + dy * p).toInt(), c, 2f, g)
    }
}
