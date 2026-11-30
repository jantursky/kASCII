package com.jantursky.kascii.gallery.v

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.jantursky.kascii.compose.AsciiPieceView
import com.jantursky.kascii.compose.AsciiRenderer
import com.jantursky.kascii.core.AsciiPiece
import com.jantursky.kascii.core.Grid
import com.jantursky.kascii.core.Motion
import com.jantursky.kascii.core.Rgb
import com.jantursky.kascii.core.asciiPiece
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 18f
private const val CX = 96f
private const val CY = 52.8f
private const val R = 43f
private const val TILT = 0.42f
private const val STEP = 0.2617994f
private const val CITIES = 16
private const val ARCS = 6

private class Globe(
    seed: Int,
) {
    private val frame = VFrame()
    private val back = VFrame()
    private val palette: VPalette
    private val land = VLattice(seed, 81)
    private val cLon = FloatArray(CITIES)
    private val cLat = FloatArray(CITIES)
    private val cPhase = FloatArray(CITIES)
    private val arcA = IntArray(ARCS)
    private val arcB = IntArray(ARCS)
    private val arcPhase = FloatArray(ARCS)
    private val tmp = FloatArray(3)
    private val ctmp = FloatArray(3)

    init {
        val rng = vRng(seed, 82)
        for (k in 0 until CITIES) {
            cLon[k] = (rng.float() - 0.5f) * VTAU
            cLat[k] = (rng.float() - 0.5f) * 2.1f
            cPhase[k] = rng.float()
        }
        for (k in 0 until ARCS) {
            arcA[k] = k * 2 + rng.vIntIn(0, 2)
            arcB[k] = (arcA[k] + 3 + rng.vIntIn(0, 8)) % CITIES
            arcPhase[k] = rng.float()
        }
        palette = VPalette(buildPalette())
        paintBack(seed)
    }

    private fun buildPalette(): List<VCol> =
        vramp(8, vcol("#02050e"), vcol("#06142c"), vcol("#0c2a52"), vcol("#1a4a84")) +
            vramp(10, vcol("#04140c"), vcol("#0e4a28"), vcol("#2c9a50"), vcol("#a0f0a0")) +
            vramp(10, vcol("#041820"), vcol("#10607a"), vcol("#44c8e8"), vcol("#d8fbff")) +
            vramp(8, vcol("#1c1004"), vcol("#9a5a14"), vcol("#ffb440"), vcol("#fff0b0")) +
            vramp(6, vcol("#10141c"), vcol("#58627a"), vcol("#ffffff")) +
            vramp(6, vcol("#1c0a1c"), vcol("#8a3a8a"), vcol("#ff9ae0"))

    private fun paintBack(seed: Int) {
        val stars = VStars(seed, 130, 83)
        for (y in 0 until VROWS) {
            for (x in 0 until VCOLS) {
                val dx = x + 0.5f - CX
                val dy = (y + 0.5f) * V_ROW_U - CY
                val g = exp(-(dx * dx + dy * dy) / 5200f) * 0.06f
                back.set(
                    y * VCOLS + x,
                    g.toFloat() * 0.5f,
                    g.toFloat() * 0.8f,
                    g.toFloat() * 1.6f,
                    max(0f, g.toFloat() - 0.03f) * 9f,
                )
            }
        }
        for (k in 0 until 130) {
            val cx = stars.x[k].toInt()
            val cy = (stars.y[k] / V_ROW_U).toInt()
            val dx = cx + 0.5f - CX
            val dy = (cy + 0.5f) * V_ROW_U - CY
            if (dx * dx + dy * dy < R * R * 1.1f) continue
            val glyph =
                if (stars.bright[k] > 0.8f) {
                    '*'
                } else if (stars.bright[k] > 0.45f) {
                    '•'
                } else {
                    '·'
                }
            back.put(cx, cy, vcol("#8a9ed8").scale(0.4f + 0.6f * stars.bright[k]), 1f, glyph)
        }
    }

    /** Rotates an object-space point to the screen: spin about the polar axis, then the tilt toward the viewer. */
    private fun toScreen(
        x: Float,
        y: Float,
        z: Float,
        spin: Float,
        out: FloatArray,
    ) {
        val cs = cos(spin)
        val ss = sin(spin)
        val x1 = x * cs + z * ss
        val z1 = -x * ss + z * cs
        val ct = cos(TILT)
        val st = sin(TILT)
        out[0] = x1
        out[1] = y * ct - z1 * st
        out[2] = y * st + z1 * ct
    }

    private fun toObject(
        x: Float,
        y: Float,
        z: Float,
        spin: Float,
        out: FloatArray,
    ) {
        val ct = cos(TILT)
        val st = sin(TILT)
        val y1 = y * ct + z * st
        val z1 = -y * st + z * ct
        val cs = cos(spin)
        val ss = sin(spin)
        out[0] = x * cs - z1 * ss
        out[1] = y1
        out[2] = x * ss + z1 * cs
    }

    private fun landAt(
        px: Float,
        py: Float,
        pz: Float,
    ): Float {
        val a = land.fbm(px * 2.3f + 4f, py * 2.3f, 3)
        val b = land.fbm(pz * 2.3f + 9f, py * 2.3f + 5f, 3)
        val c = land.fbm(px * 2.3f + 20f, pz * 2.3f + 2f, 3)
        return (a + b + c) / 3f
    }

    private fun lineMask(
        px: Float,
        py: Float,
        pz: Float,
    ): Int {
        // 1 for a parallel, 2 for a meridian, 3 where they cross, 0 off the graticule.
        val lat = atan2(py, sqrt(px * px + pz * pz))
        val lon = atan2(px, pz)
        val dLat = abs(lat / STEP - kotlin.math.round(lat / STEP)) * STEP * R
        val cl = sqrt(px * px + pz * pz)
        val dLon = abs(lon / STEP - kotlin.math.round(lon / STEP)) * STEP * R * cl
        var m = 0
        if (dLat < 0.55f) m = m or 1
        if (dLon < 0.5f && cl > 0.12f) m = m or 2
        return m
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val spin = t / LOOP * VTAU
        frame.copyFrom(back)
        sphere(t, spin)
        atmosphere()
        arcs(t, spin)
        cities(t, spin)
        orbit(t)
        frame.output(grid, palette)
    }

    private fun sphere(
        t: Float,
        spin: Float,
    ) {
        val lx = -0.55f
        val ly = -0.4f
        val lz = 0.73f
        val y0 = ((CY - R) / V_ROW_U).toInt() - 1
        val y1 = ((CY + R) / V_ROW_U).toInt() + 1
        for (y in max(0, y0)..min(VROWS - 1, y1)) {
            for (x in 0 until VCOLS) {
                val sx = (x + 0.5f - CX) / R
                val sy = ((y + 0.5f) * V_ROW_U - CY) / R
                val d2 = sx * sx + sy * sy
                if (d2 >= 1f) continue
                val sz = sqrt(1f - d2)
                val i = y * VCOLS + x
                toObject(sx, sy, sz, spin, tmp)
                val ox = tmp[0]
                val oy = tmp[1]
                val oz = tmp[2]
                val m = lineMask(ox, oy, oz)
                val lit = max(0f, sx * lx + sy * ly + sz * lz)
                val isLand = landAt(ox, oy, oz) > 0.53f
                val limb = 1f - sz
                if (m != 0) {
                    val glyph =
                        if (m == 3) {
                            '+'
                        } else if (m == 1) {
                            '-'
                        } else {
                            '|'
                        }
                    val k = 0.45f + 0.55f * lit
                    frame.put(x, y, vcol("#5ad8f0").scale(k), 2f, glyph)
                    continue
                }
                toObject(sx, sy, -sz, spin, tmp)
                val bm = lineMask(tmp[0], tmp[1], tmp[2])
                if (bm != 0 && !isLand) {
                    frame.put(x, y, vcol("#2a6a88"), 1f, '·')
                    continue
                }
                val night = 0.05f
                val l = night + 0.95f * lit
                if (isLand) {
                    val h = landAt(ox * 1.7f, oy * 1.7f, oz * 1.7f)
                    val v = (0.1f + 0.5f * l) * (0.8f + 0.5f * h)
                    frame.tone(i, v * 0.45f, v * 1.0f, v * 0.5f, 0.1f)
                } else {
                    val v = 0.03f + 0.3f * l * l + 0.12f * limb * limb
                    frame.tone(i, v * 0.3f, v * 0.8f, v * 1.5f, 0.1f)
                }
                if (lit < 0.08f && isLand) {
                    // City lights on the night side of the land.
                    val cityNoise = land.at(ox * 40f, oz * 40f + oy * 40f)
                    if (cityNoise > 0.82f) frame.put(x, y, vcol("#ffc060"), 1f, '·')
                }
            }
        }
    }

    private fun atmosphere() {
        for (y in 0 until VROWS) {
            for (x in 0 until VCOLS) {
                val dx = (x + 0.5f - CX) / R
                val dy = ((y + 0.5f) * V_ROW_U - CY) / R
                val d = sqrt(dx * dx + dy * dy)
                if (d < 0.92f || d > 1.22f) continue
                val i = y * VCOLS + x
                val side = 0.35f + 0.65f * max(0f, -dx * 0.6f - dy * 0.3f + 0.4f)
                val k =
                    if (d <
                        1f
                    ) {
                        0.22f * (d - 0.92f) / 0.08f
                    } else {
                        0.4f * exp(-((d - 1f) / 0.05f) * ((d - 1f) / 0.05f))
                    }
                if (d >= 1f && frame.cov[i] > 1f) continue
                frame.light(i, vcol("#58b8ff"), k * side)
            }
        }
    }

    private fun arcs(
        t: Float,
        spin: Float,
    ) {
        for (k in 0 until ARCS) {
            val a = cityVec(arcA[k])
            val b = cityVec(arcB[k])
            val dot = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
            val ang = acos(dot.coerceIn(-0.999f, 0.999f))
            val sa = sin(ang)
            val head = vfract(t / LOOP * 2f + arcPhase[k])
            val n = 70
            for (s in 0..n) {
                val f = s.toFloat() / n
                val wa = sin((1f - f) * ang) / sa
                val wb = sin(f * ang) / sa
                val lift = 1f + 0.32f * sin(3.1415927f * f)
                toScreen(
                    (a[0] * wa + b[0] * wb) * lift,
                    (a[1] * wa + b[1] * wb) * lift,
                    (a[2] * wa + b[2] * wb) * lift,
                    spin,
                    ctmp,
                )
                val x = CX + ctmp[0] * R
                val yy = CY + ctmp[1] * R
                val cx = x.toInt()
                val cy = (yy / V_ROW_U).toInt()
                if (cx !in 0 until VCOLS || cy !in 0 until VROWS) continue
                val ddx = (x - CX) / R
                val ddy = (yy - CY) / R
                if (ctmp[2] < 0f && ddx * ddx + ddy * ddy < 1f) continue
                val behind = f - head
                val trail = if (behind in -0.3f..0f) -behind else 9f
                if (trail < 0.3f) {
                    val k2 = 1f - trail / 0.3f
                    frame.put(cx, cy, vcol("#ffd070").scale(0.5f + 0.5f * k2), 2f, if (trail < 0.02f) '●' else '•')
                } else if (s % 3 == 0) {
                    frame.put(cx, cy, vcol("#c05ac0").scale(0.55f), 1f, '·')
                }
            }
        }
    }

    private val cv = FloatArray(3)

    private fun cityVec(k: Int): FloatArray {
        val cl = cos(cLat[k])
        cv[0] = cl * sin(cLon[k])
        cv[1] = -sin(cLat[k])
        cv[2] = cl * cos(cLon[k])
        return floatArrayOf(cv[0], cv[1], cv[2])
    }

    private fun cities(
        t: Float,
        spin: Float,
    ) {
        for (k in 0 until CITIES) {
            val v = cityVec(k)
            toScreen(v[0], v[1], v[2], spin, ctmp)
            if (ctmp[2] <= 0.05f) continue
            val x = CX + ctmp[0] * R
            val yy = CY + ctmp[1] * R
            val cx = x.toInt()
            val cy = (yy / V_ROW_U).toInt()
            if (cx !in 0 until VCOLS || cy !in 0 until VROWS) continue
            val ph = vfract(t / LOOP * 3f + cPhase[k])
            val pulse = if (ph < 0.35f) 1f - ph / 0.35f else 0f
            frame.put(cx, cy, vcol("#fff0b0"), 2f, if (pulse > 0.4f) '●' else '•')
            if (pulse > 0.05f) {
                val rr = 1f + (1f - pulse) * 4f
                for (dx in -6..6) {
                    for (dy in -3..3) {
                        val ex = dx.toFloat()
                        val ey = dy * V_ROW_U
                        val dist = sqrt(ex * ex + ey * ey)
                        if (abs(dist - rr * 1.6f) > 0.9f) continue
                        val px = cx + dx
                        val py = cy + dy
                        if (px !in 0 until VCOLS || py !in 0 until VROWS) continue
                        val i = py * VCOLS + px
                        if (frame.cov[i] > 1.4f && frame.ch[i] != 0.toChar()) continue
                        frame.put(px, py, vcol("#ffb040").scale(pulse), 1f, '·')
                    }
                }
            }
        }
    }

    /** A thin tilted ring around the planet with a satellite that goes round it twice per loop. */
    private fun orbit(t: Float) {
        val tilt = 1.15f
        val roll = -0.3f
        val rad = 1.42f
        val n = 160
        for (s in 0 until n) {
            val a = s.toFloat() / n * VTAU
            ringPoint(a, rad, tilt, roll)
            if (!ringVisible()) continue
            val glyph = if (ctmp[2] > 0f) '·' else ' '
            if (glyph == ' ') continue
            put(ctmp, vcol("#6a86b8"), 1f, glyph)
        }
        for (s in 0 until n) {
            val a = s.toFloat() / n * VTAU
            ringPoint(a, rad, tilt, roll)
            if (ctmp[2] > 0f || !ringVisible()) continue
            put(ctmp, vcol("#33466a"), 1f, '·')
        }
        val sat = t / LOOP * VTAU * 2f
        ringPoint(sat, rad, tilt, roll)
        if (ringVisible()) {
            val x = (CX + ctmp[0] * R).toInt()
            val y = ((CY + ctmp[1] * R) / V_ROW_U).toInt()
            for (dx in -2..2) {
                val xx = x + dx
                if (xx in 0 until VCOLS && y in 0 until VROWS &&
                    abs(dx) == 2
                ) {
                    frame.put(xx, y, vcol("#7ad0ff"), 2f, '=')
                }
            }
            if (x in 0 until VCOLS && y in 0 until VROWS) frame.put(x, y, vcol("#ffffff"), 2f, '#')
        }
    }

    private fun ringPoint(
        a: Float,
        rad: Float,
        tilt: Float,
        roll: Float,
    ) {
        val px = rad * cos(a)
        val pz = rad * sin(a)
        val y1 = -pz * sin(tilt)
        val z1 = pz * cos(tilt)
        ctmp[0] = px * cos(roll) - y1 * sin(roll)
        ctmp[1] = px * sin(roll) + y1 * cos(roll)
        ctmp[2] = z1
    }

    private fun ringVisible(): Boolean {
        val dx = ctmp[0]
        val dy = ctmp[1]
        return ctmp[2] > 0f || dx * dx + dy * dy > 1f
    }

    private fun put(
        p: FloatArray,
        c: VCol,
        cov: Float,
        glyph: Char,
    ) {
        val x = (CX + p[0] * R).toInt()
        val y = ((CY + p[1] * R) / V_ROW_U).toInt()
        if (x in 0 until VCOLS && y in 0 until VROWS) frame.put(x, y, c, cov, glyph)
    }
}

/**
 * A wireframe globe: a shaded sphere with procedural continents, a latitude and longitude graticule drawn in line
 * glyphs (the far side shows through as faint dots), a blue atmosphere rim, pulsing city lights and glowing
 * great-circle routes with a bright head racing along each. A ring with a satellite circles it. One turn per loop.
 * The seed shapes the land, the cities and the routes.
 */
public fun wireframeGlobePiece(seed: Int = 0): AsciiPiece {
    val scene = Globe(seed)
    return asciiPiece(
        name = "wireframe globe",
        ground = Rgb.fromHex("#02050e"),
        category = "shapes",
        cols = VCOLS,
        rows = VROWS,
        fps = 24,
        still = 4f,
        loop = LOOP,
        note = "a graticule globe with procedural land, pulsing cities, glowing routes and an orbiting satellite",
    ) { time, grid -> scene.draw(vLoopTime(time, LOOP), grid) }
}

/**
 * A turning wireframe globe with cities, routes and an orbiting satellite.
 *
 * @param seed shapes the land, the cities and the routes.
 */
@Composable
public fun AsciiWireframeGlobe(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A wireframe globe turning with glowing routes between pulsing cities",
) {
    val piece = remember(seed) { wireframeGlobePiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
