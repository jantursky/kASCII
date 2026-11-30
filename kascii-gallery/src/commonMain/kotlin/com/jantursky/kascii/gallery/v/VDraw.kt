package com.jantursky.kascii.gallery.v

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Looping flow noise: two samples of [lat] slide by [flow] along u and cross-fade as [phase] (in cycles) advances,
 * so the pattern streams on and returns exactly when [phase] has grown by a whole number.
 */
internal fun vflow(
    lat: VLattice,
    u: Float,
    v: Float,
    flow: Float,
    phase: Float,
    octaves: Int = 2,
): Float {
    val p1 = vfract(phase)
    val p2 = vfract(phase + 0.5f)
    val w1 = 1f - abs(2f * p1 - 1f)
    val a = lat.fbm(u - flow * p1, v, octaves)
    val b = lat.fbm(u - flow * p2 + 37.3f, v + 11.7f, octaves)
    return a * w1 + b * (1f - w1)
}

/** Adds a soft glow of color [c] centred on [cx], [cy] (cells, y in width units) with radius [rad] and strength [k]. */
internal fun VFrame.glow(
    cx: Float,
    cy: Float,
    rad: Float,
    c: VCol,
    k: Float,
) {
    val x0 = max(0, (cx - rad * 2f).toInt())
    val x1 = min(VCOLS - 1, (cx + rad * 2f).toInt())
    val y0 = max(0, ((cy - rad * 2f) / V_ROW_U).toInt())
    val y1 = min(VROWS - 1, ((cy + rad * 2f) / V_ROW_U).toInt())
    for (y in y0..y1) {
        for (x in x0..x1) {
            val dx = x + 0.5f - cx
            val dy = (y + 0.5f) * V_ROW_U - cy
            val g = k * exp(-(dx * dx + dy * dy) / (rad * rad))
            if (g > 0.01f) light(y * VCOLS + x, c, g)
        }
    }
}

/**
 * Draws the segment from [x0], [y0] to [x1], [y1] (cells, y in width units) as line glyphs in [c]. The glyph follows
 * the slope: dash, bar or slash.
 */
internal fun VFrame.seg(
    x0: Float,
    y0: Float,
    x1: Float,
    y1: Float,
    c: VCol,
) {
    val dx = x1 - x0
    val dyc = (y1 - y0) / V_ROW_U
    val n = (max(abs(dx), abs(dyc)) * 2f).toInt() + 1
    val glyph =
        if (abs(dyc) < 0.4f * abs(dx)) {
            '-'
        } else if (abs(dx) < 0.4f * abs(dyc)) {
            '|'
        } else if (dx * dyc > 0f) {
            '\\'
        } else {
            '/'
        }
    for (s in 0..n) {
        val f = s.toFloat() / n
        val x = (x0 + dx * f).toInt()
        val y = ((y0 + (y1 - y0) * f) / V_ROW_U).toInt()
        if (x < 0 || x >= VCOLS || y < 0 || y >= VROWS) continue
        put(x, y, c, 2f, glyph)
    }
}

/** Calls [visit] with index, column and row of every cell centre inside the convex polygon [px], [py]. */
internal inline fun vfillPoly(
    px: FloatArray,
    py: FloatArray,
    visit: (Int, Int, Int) -> Unit,
) {
    var minX = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    for (k in px.indices) {
        minX = min(minX, px[k])
        maxX = max(maxX, px[k])
        minY = min(minY, py[k])
        maxY = max(maxY, py[k])
    }
    val x0 = max(0, floor(minX).toInt())
    val x1 = min(VCOLS - 1, floor(maxX).toInt())
    val y0 = max(0, floor(minY / V_ROW_U).toInt())
    val y1 = min(VROWS - 1, floor(maxY / V_ROW_U).toInt())
    var area = 0f
    for (k in px.indices) {
        val j = (k + 1) % px.size
        area += px[k] * py[j] - px[j] * py[k]
    }
    val sgn = if (area >= 0f) 1f else -1f
    for (y in y0..y1) {
        for (x in x0..x1) {
            val cx = x + 0.5f
            val cy = (y + 0.5f) * V_ROW_U
            var inside = true
            for (k in px.indices) {
                val j = (k + 1) % px.size
                val e = (px[j] - px[k]) * (cy - py[k]) - (py[j] - py[k]) * (cx - px[k])
                if (e * sgn < 0f) {
                    inside = false
                    break
                }
            }
            if (inside) visit(y * VCOLS + x, x, y)
        }
    }
}

/** Stars scattered over the grid for [seed]: position in cells and width units, brightness and twinkle phase. */
internal class VStars(
    seed: Int,
    count: Int,
    salt: Int,
) {
    val x = FloatArray(count)
    val y = FloatArray(count)
    val bright = FloatArray(count)
    val phase = FloatArray(count)
    val tint = FloatArray(count)

    init {
        val rng = vRng(seed, salt)
        for (k in 0 until count) {
            x[k] = rng.float() * VCOLS
            y[k] = rng.float() * VROWS * V_ROW_U
            val b = rng.float()
            bright[k] = 0.25f + 0.75f * b * b
            phase[k] = rng.float()
            tint[k] = rng.float()
        }
    }
}
