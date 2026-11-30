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
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 16f
private const val CX = 96f
private const val CY = 54f
private const val PITCH = 0.85f
private const val PER_TURN = 13
private const val DH = 7.2f
private const val R0 = 9f
private const val R1 = 52f
private const val THICK = 2.8f
private const val FIRST = -22
private const val LAST = 22
private const val EMBERS = 46

private class Stairs(
    seed: Int,
) {
    private val frame = VFrame()
    private val back = VFrame()
    private val palette: VPalette
    private val wood = VLattice(seed, 91)
    private val cp = cos(PITCH)
    private val sp = sin(PITCH)
    private val delta = VTAU / PER_TURN
    private val px = FloatArray(4)
    private val py = FloatArray(4)
    private val emberX = FloatArray(EMBERS)
    private val emberA = FloatArray(EMBERS)
    private val emberR = FloatArray(EMBERS)
    private val emberK = IntArray(EMBERS)
    private var orbX = 0f
    private var orbY = 0f
    private var orbZ = 0f
    private var orbH = 0f

    init {
        val rng = vRng(seed, 92)
        for (k in 0 until EMBERS) {
            emberX[k] = rng.float()
            emberA[k] = rng.float() * VTAU
            emberR[k] = 12f + rng.float() * 36f
            emberK[k] = 1 + rng.vIntIn(0, 2)
        }
        palette = VPalette(buildPalette())
        paintBack()
    }

    private fun buildPalette(): List<VCol> =
        vramp(8, vcol("#030409"), vcol("#0a1018"), vcol("#14222c"), vcol("#223a46")) +
            vramp(12, vcol("#120a06"), vcol("#4a2c18"), vcol("#9a6234"), vcol("#e0aa6a")) +
            vramp(10, vcol("#0c1418"), vcol("#2a4a52"), vcol("#6aa0a4"), vcol("#c4ecec")) +
            vramp(10, vcol("#1c1004"), vcol("#9a5c10"), vcol("#ffb83c"), vcol("#fff4c4")) +
            vramp(6, vcol("#080a0e"), vcol("#3a3e48"), vcol("#9aa0b0"))

    private fun paintBack() {
        for (y in 0 until VROWS) {
            for (x in 0 until VCOLS) {
                val dx = x + 0.5f - CX
                val shaft = exp(-(dx * dx) / 1400f)
                val v = 0.025f + 0.05f * shaft
                back.set(y * VCOLS + x, v * 0.6f, v * 0.9f, v * 1.2f, max(0f, v - 0.04f) * 7f)
            }
        }
    }

    private fun screenX(
        r: Float,
        th: Float,
    ): Float = CX + r * cos(th)

    private fun screenY(
        r: Float,
        th: Float,
        h: Float,
    ): Float = CY - h * cp + r * sin(th) * sp

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val s = 2f * t / LOOP
        val phi = s * delta
        val lampA = t / LOOP * VTAU
        orbH = 10f * sin(lampA * 2f)
        orbX = 24f * cos(lampA)
        orbZ = 24f * sin(lampA)
        orbY = orbH
        frame.copyFrom(back)
        val behind = ArrayList<Int>()
        val front = ArrayList<Int>()
        for (i in FIRST..LAST) {
            val th = i * delta + phi + delta * 0.5f
            if (sin(th) < 0f) behind.add(i) else front.add(i)
        }
        val key = { i: Int -> sin(i * delta + phi + delta * 0.5f) * cp * (R0 + R1) * 0.5f + (i + s) * DH * sp }
        for (i in behind.sortedBy(key)) slab(i, s, phi)
        for (k in 0 until EMBERS) ember(k, t, true)
        column(t)
        for (i in front.sortedBy(key)) slab(i, s, phi)
        for (k in 0 until EMBERS) ember(k, t, false)
        orb()
        frame.output(grid, palette)
    }

    private fun lampLight(
        x: Float,
        z: Float,
        h: Float,
    ): Float {
        val dx = x - orbX
        val dz = z - orbZ
        val dh = h - orbY
        return 1.3f / (1f + (dx * dx + dz * dz + dh * dh) / 260f)
    }

    private fun slab(
        i: Int,
        s: Float,
        phi: Float,
    ) {
        val ta = i * delta + phi
        val tb = ta + delta * 0.94f
        val h = (i + s) * DH
        val tm = (ta + tb) * 0.5f
        val mid = (R0 + R1) * 0.5f
        val fog = 1f - min(1f, abs(CY - screenY(mid, tm, h)) / 70f).let { it * it * it }
        if (fog <= 0.02f) return
        val cxm = mid * cos(tm)
        val czm = mid * sin(tm)
        val lamp = lampLight(cxm, czm, h)
        val warm = vcol("#e8a458")
        val cold = vcol("#5aa0b0")
        val lampC = vcol("#ffd88a")
        // Side faces first: outer rim and the two radial ends, then the top.
        // The outer rim (visible when it faces the viewer).
        if (sin(tm) > 0f) {
            quadRim(R1, ta, tb, h, fog, lamp, cold)
        }
        // Radial end faces: the tangential normal decides which can be seen.
        endFace(ta, h, -sin(ta), cos(ta), fog, lamp, cold)
        endFace(tb, h, sin(tb), -cos(tb), fog, lamp, cold)
        // The top.
        px[0] = screenX(R0, ta)
        py[0] = screenY(R0, ta, h)
        px[1] = screenX(R1, ta)
        py[1] = screenY(R1, ta, h)
        px[2] = screenX(R1, tb)
        py[2] = screenY(R1, tb, h)
        px[3] = screenX(R0, tb)
        py[3] = screenY(R0, tb, h)
        val ax = px[0]
        val ay = py[0]
        vfillPoly(px, py) { idx, x, y ->
            val wx = x + 0.5f
            val wy = (y + 0.5f) * V_ROW_U
            var edge = Float.MAX_VALUE
            for (j in 0 until 4) {
                val k = (j + 1) % 4
                val ex = px[k] - px[j]
                val ey = py[k] - py[j]
                val el = sqrt(ex * ex + ey * ey)
                if (el < 0.01f) continue
                edge = min(edge, abs(ex * (wy - py[j]) - ey * (wx - px[j])) / el)
            }
            val grain = 0.82f + 0.36f * wood.at(wx * 0.12f + i * 3.1f, wy * 0.9f)
            val l = (0.2f + 0.55f * lamp + 0.1f * (wx - ax) / 40f) * grain * fog
            var rr = warm.r * l + lampC.r * lamp * 0.25f
            var gg = warm.g * l + lampC.g * lamp * 0.25f
            var bb = warm.b * l + lampC.b * lamp * 0.1f
            if (edge < 1.1f) {
                rr = 1f * (0.45f + 0.55f * lamp) * fog
                gg = 0.82f * (0.45f + 0.55f * lamp) * fog
                bb = 0.55f * (0.45f + 0.55f * lamp) * fog
            }
            frame.tone(idx, rr, gg, bb, 0.14f)
        }
        rail(i, ta, tb, h, fog, lamp)
    }

    private fun quadRim(
        r: Float,
        ta: Float,
        tb: Float,
        h: Float,
        fog: Float,
        lamp: Float,
        cold: VCol,
    ) {
        val rx = FloatArray(4)
        val ry = FloatArray(4)
        rx[0] = screenX(r, ta)
        ry[0] = screenY(r, ta, h)
        rx[1] = screenX(r, tb)
        ry[1] = screenY(r, tb, h)
        rx[2] = rx[1]
        ry[2] = screenY(r, tb, h - THICK)
        rx[3] = rx[0]
        ry[3] = screenY(r, ta, h - THICK)
        val l = (0.12f + 0.4f * lamp) * fog
        vfillPoly(rx, ry) { idx, _, _ ->
            frame.tone(
                idx,
                0.6f * l + cold.r * 0.1f * fog,
                0.4f * l + cold.g * 0.12f * fog,
                0.25f * l + cold.b * 0.12f * fog,
                0.14f,
            )
        }
    }

    private fun endFace(
        th: Float,
        h: Float,
        nx: Float,
        nz: Float,
        fog: Float,
        lamp: Float,
        cold: VCol,
    ) {
        // Visible when the face normal points toward the viewer (positive z).
        if (nz * cp <= 0.02f) return
        val rx = FloatArray(4)
        val ry = FloatArray(4)
        rx[0] = screenX(R0, th)
        ry[0] = screenY(R0, th, h)
        rx[1] = screenX(R1, th)
        ry[1] = screenY(R1, th, h)
        rx[2] = rx[1]
        ry[2] = screenY(R1, th, h - THICK)
        rx[3] = rx[0]
        ry[3] = screenY(R0, th, h - THICK)
        val l = (0.1f + 0.35f * lamp) * fog * (0.6f + 0.4f * abs(nx))
        vfillPoly(rx, ry) { idx, _, _ ->
            frame.tone(
                idx,
                0.55f * l + cold.r * 0.08f * fog,
                0.36f * l + cold.g * 0.1f * fog,
                0.22f * l + cold.b * 0.1f * fog,
                0.14f,
            )
        }
    }

    /** A baluster on the outer corner of the step and a rail joining it to the next one up the spiral. */
    private fun rail(
        i: Int,
        ta: Float,
        tb: Float,
        h: Float,
        fog: Float,
        lamp: Float,
    ) {
        val rr = R1 - 1.5f
        val x0 = screenX(rr, ta)
        val yBase = screenY(rr, ta, h)
        val yTop = screenY(rr, ta, h + 11f)
        val metal = vcol("#c8d4dc").scale((0.3f + 0.5f * lamp) * fog)
        frame.seg(x0, yBase, x0, yTop, metal)
        val tn = ta + delta
        val x1 = screenX(rr, tn)
        val yTop1 = screenY(rr, tn, h + DH + 11f)
        frame.seg(x0, yTop, x1, yTop1, vcol("#e8c890").scale((0.35f + 0.6f * lamp) * fog))
    }

    private fun column(t: Float) {
        for (y in 0 until VROWS) {
            for (x in (CX - R0).toInt()..(CX + R0).toInt()) {
                val u = (x + 0.5f - CX) / R0
                if (abs(u) > 1f) continue
                val i = y * VCOLS + x
                val round = sqrt(1f - u * u)
                val glow = 0.5f + 0.5f * sin(VTAU * (t / LOOP * 2f) + y * 0.35f)
                val l = (0.12f + 0.3f * round * round) * (0.8f + 0.25f * glow)
                frame.tone(i, l * 0.45f, l * 0.75f, l * 0.9f, 0.14f)
                if (abs(u) > 0.93f) frame.put(x, y, vcol("#7ab4c0"), 2f, if (u > 0f) ')' else '(')
            }
        }
    }

    private fun ember(
        k: Int,
        t: Float,
        behind: Boolean,
    ) {
        val a = emberA[k] + VTAU * emberK[k] * t / LOOP
        val z = sin(a)
        if ((z < 0f) != behind) return
        val rise = vfract(emberX[k] + t / LOOP * 2f)
        val h = -62f + rise * 124f
        val x = screenX(emberR[k], a)
        val y = screenY(emberR[k], a, h)
        val cx = x.toInt()
        val cy = (y / V_ROW_U).toInt()
        if (cx !in 0 until VCOLS || cy !in 0 until VROWS) return
        val life = sin(3.1415927f * rise)
        frame.put(cx, cy, vcol("#ffc060").scale(0.4f + 0.6f * life), 1f, if (life > 0.7f) '*' else '·')
    }

    private fun orb() {
        val x = CX + orbX
        val y = CY - orbY * cp + orbZ * sp
        frame.glow(x, y, 9f, vcol("#ffb454"), 0.55f)
        frame.glow(x, y, 3f, vcol("#fff0c0"), 0.8f)
        val cx = x.toInt()
        val cy = (y / V_ROW_U).toInt()
        if (cx in 0 until VCOLS && cy in 0 until VROWS) frame.put(cx, cy, vcol("#ffffff"), 2f, '●')
        if (cx - 1 in 0 until VCOLS && cy in 0 until VROWS) frame.put(cx - 1, cy, vcol("#ffe8a0"), 2f, '-')
        if (cx + 1 in 0 until VCOLS && cy in 0 until VROWS) frame.put(cx + 1, cy, vcol("#ffe8a0"), 2f, '-')
    }
}

/**
 * A spiral staircase seen from above and to the side: wooden steps wind around a glowing central column up and
 * out of the frame, each with a baluster and a brass rail. The steps climb the helix like an escalator, a screw
 * motion that returns exactly after two steps, while a lamp orbits the stair and lights the wood as it passes, and
 * embers rise through the shaft. The seed shifts the grain of the planks and where the embers drift.
 */
public fun helixStaircasePiece(seed: Int = 0): AsciiPiece {
    val scene = Stairs(seed)
    return asciiPiece(
        name = "helix staircase",
        ground = Rgb.fromHex("#030409"),
        category = "shapes",
        cols = VCOLS,
        rows = VROWS,
        fps = 24,
        still = 2f,
        loop = LOOP,
        note = "a spiral staircase of wooden steps winding round a glowing column, a lamp orbiting and embers rising",
    ) { time, grid -> scene.draw(vLoopTime(time, LOOP), grid) }
}

/**
 * A spiral staircase of wooden steps around a glowing column, lit by an orbiting lamp.
 *
 * @param seed shifts the wood grain and the embers.
 */
@Composable
public fun AsciiHelixStaircase(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A spiral staircase winding round a glowing column with a lamp circling it",
) {
    val piece = remember(seed) { helixStaircasePiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
