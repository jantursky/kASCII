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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 15f
private const val CX = 96f
private const val CY = 50f
private const val SCALE = 20f
private const val FLOOR_Y = 92f
private const val MOTES = 70

private class Solid(
    seed: Int,
) {
    private val frame = VFrame()
    private val back = VFrame()
    private val palette: VPalette
    private val vx = FloatArray(20)
    private val vy = FloatArray(20)
    private val vz = FloatArray(20)
    private val faces = Array(12) { IntArray(5) }
    private val fnx = FloatArray(12)
    private val fny = FloatArray(12)
    private val fnz = FloatArray(12)
    private val rx = FloatArray(20)
    private val ry = FloatArray(20)
    private val rz = FloatArray(20)
    private val moteAng = FloatArray(MOTES)
    private val moteRad = FloatArray(MOTES)
    private val moteY = FloatArray(MOTES)
    private val moteSpin = IntArray(MOTES)
    private val moteSize = FloatArray(MOTES)
    private val lat = VLattice(seed, 71)

    init {
        buildSolid()
        val rng = vRng(seed, 72)
        for (k in 0 until MOTES) {
            moteAng[k] = rng.float() * VTAU
            moteRad[k] = 36f + rng.float() * 30f
            moteY[k] = (rng.float() - 0.5f) * 70f
            moteSpin[k] = if (rng.float() < 0.5f) 1 else 2
            moteSize[k] = rng.float()
        }
        palette = VPalette(buildPalette())
        paintBack()
    }

    private fun buildPalette(): List<VCol> =
        vramp(10, vcol("#03040c"), vcol("#0a1230"), vcol("#1a2058"), vcol("#2c2c80")) +
            vramp(12, vcol("#031418"), vcol("#0c5a60"), vcol("#2cc0b4"), vcol("#b8fff0")) +
            vramp(12, vcol("#0a0618"), vcol("#3c2290"), vcol("#8a5cf0"), vcol("#e4d4ff")) +
            vramp(12, vcol("#160c04"), vcol("#7a4c14"), vcol("#e0a838"), vcol("#fff2c0")) +
            vramp(8, vcol("#160a24"), vcol("#6a2c78"), vcol("#e070a8"), vcol("#ffd8e8")) +
            vramp(6, vcol("#101018"), vcol("#6a7088"), vcol("#ffffff"))

    private fun buildSolid() {
        val phi = (1f + sqrt(5f)) / 2f
        val inv = 1f / phi
        var n = 0
        for (sx in intArrayOf(-1, 1)) {
            for (sy in intArrayOf(-1, 1)) {
                for (sz in intArrayOf(-1, 1)) {
                    vx[n] = sx.toFloat()
                    vy[n] = sy.toFloat()
                    vz[n] = sz.toFloat()
                    n++
                }
            }
        }
        for (a in intArrayOf(-1, 1)) {
            for (b in intArrayOf(-1, 1)) {
                vx[n] = 0f
                vy[n] = a * inv
                vz[n] = b * phi
                n++
                vx[n] = a * inv
                vy[n] = b * phi
                vz[n] = 0f
                n++
                vx[n] = b * phi
                vy[n] = 0f
                vz[n] = a * inv
                n++
            }
        }
        // Face centres of the dodecahedron are the corners of the icosahedron.
        var f = 0
        for (a in intArrayOf(-1, 1)) {
            for (b in intArrayOf(-1, 1)) {
                setNormal(f++, 0f, a * phi, b.toFloat())
                setNormal(f++, a * phi, b.toFloat(), 0f)
                setNormal(f++, b.toFloat(), 0f, a * phi)
            }
        }
        for (k in 0 until 12) {
            val len = sqrt(fnx[k] * fnx[k] + fny[k] * fny[k] + fnz[k] * fnz[k])
            fnx[k] /= len
            fny[k] /= len
            fnz[k] /= len
            val pick = (0 until 20).sortedByDescending { vx[it] * fnx[k] + vy[it] * fny[k] + vz[it] * fnz[k] }.take(5)
            // Order the five corners around the face normal.
            val ux = if (abs(fnx[k]) < 0.8f) 1f else 0f
            val uy = if (abs(fnx[k]) < 0.8f) 0f else 1f
            var ax = uy * fnz[k]
            var ay = -ux * fnz[k]
            var az = ux * fny[k] - uy * fnx[k]
            val al = sqrt(ax * ax + ay * ay + az * az)
            ax /= al
            ay /= al
            az /= al
            val bx = fny[k] * az - fnz[k] * ay
            val by = fnz[k] * ax - fnx[k] * az
            val bz = fnx[k] * ay - fny[k] * ax
            val sorted =
                pick.sortedBy {
                    atan2(
                        vx[it] * bx + vy[it] * by + vz[it] * bz,
                        vx[it] * ax + vy[it] * ay + vz[it] * az,
                    )
                }
            for (j in 0 until 5) faces[k][j] = sorted[j]
        }
    }

    private fun setNormal(
        k: Int,
        x: Float,
        y: Float,
        z: Float,
    ) {
        fnx[k] = x
        fny[k] = y
        fnz[k] = z
    }

    /** The static room: a deep gradient, a pool of light under the solid and faint stars. */
    private fun paintBack() {
        val stars = VStars(0, 90, 73)
        for (y in 0 until VROWS) {
            for (x in 0 until VCOLS) {
                val i = y * VCOLS + x
                val dx = x + 0.5f - CX
                val dy = (y + 0.5f) * V_ROW_U - CY
                val glow = exp(-(dx * dx + dy * dy) / 2600f)
                val vert = 0.5f + 0.5f * (y.toFloat() / VROWS)
                val v = 0.02f + 0.05f * vert + 0.1f * glow
                back.set(i, v * 0.6f, v * 0.65f, v * 1.5f, max(0f, v - 0.05f) * 5f)
            }
        }
        for (k in 0 until 90) {
            val i = (stars.y[k] / V_ROW_U).toInt().coerceIn(0, VROWS - 1) * VCOLS + stars.x[k].toInt()
            if (back.cov[i] < 0.9f) back.put(i % VCOLS, i / VCOLS, vcol("#7a86c8").scale(stars.bright[k]), 1f, '·')
        }
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val ph = t / LOOP * VTAU
        val yaw = ph
        val pitch = 0.5f + 0.28f * sin(ph)
        val roll = 0.22f * cos(2f * ph)
        rotate(yaw, pitch, roll)
        frame.copyFrom(back)
        floorLight(t)
        motes(t, behind = true)
        faces(t)
        motes(t, behind = false)
        frame.output(grid, palette)
    }

    private fun rotate(
        yaw: Float,
        pitch: Float,
        roll: Float,
    ) {
        val cy = cos(yaw)
        val sy = sin(yaw)
        val cp = cos(pitch)
        val sp = sin(pitch)
        val cr = cos(roll)
        val sr = sin(roll)
        for (k in 0 until 20) {
            val p = turn(vx[k], vy[k], vz[k], cy, sy, cp, sp, cr, sr)
            rx[k] = p[0]
            ry[k] = p[1]
            rz[k] = p[2]
        }
    }

    private fun turn(
        x: Float,
        y: Float,
        z: Float,
        cy: Float,
        sy: Float,
        cp: Float,
        sp: Float,
        cr: Float,
        sr: Float,
    ): FloatArray {
        val x1 = x * cy + z * sy
        val z1 = -x * sy + z * cy
        val y2 = y * cp - z1 * sp
        val z2 = y * sp + z1 * cp
        val x3 = x1 * cr - y2 * sr
        val y3 = x1 * sr + y2 * cr
        return floatArrayOf(x3, y3, z2)
    }

    private fun floorLight(t: Float) {
        // A warm pool on the floor under the solid, and a ripple that spreads out once per loop.
        val ripple = vfract(t / LOOP * 2f)
        for (y in 0 until VROWS) {
            val wy = (y + 0.5f) * V_ROW_U
            if (wy < FLOOR_Y - 14f) continue
            for (x in 0 until VCOLS) {
                val dx = (x + 0.5f - CX) / 1f
                val dy = (wy - FLOOR_Y) * 3.2f
                val d = sqrt(dx * dx + dy * dy)
                val pool = exp(-(d * d) / 2600f)
                val ring = exp(-((d - ripple * 90f) / 3.2f) * ((d - ripple * 90f) / 3.2f)) * (1f - ripple) * 0.5f
                val k = 0.1f * pool + ring * 0.14f * exp(-d / 100f)
                if (k > 0.01f) {
                    val i = y * VCOLS + x
                    frame.set(
                        i,
                        frame.r[i] + 0.4f * k,
                        frame.g[i] + 0.55f * k,
                        frame.b[i] + 1.1f * k,
                        max(frame.cov[i], min(1f, k * 6f)),
                    )
                }
            }
        }
    }

    private fun motes(
        t: Float,
        behind: Boolean,
    ) {
        for (k in 0 until MOTES) {
            val a = moteAng[k] + VTAU * moteSpin[k] * t / LOOP
            val z = sin(a)
            if ((z < 0f) != behind) continue
            val x = CX + moteRad[k] * 1.5f * cos(a)
            val y = CY + moteY[k] + 4f * sin(VTAU * t / LOOP * 2f + moteAng[k] * 3f)
            val cx = x.toInt()
            val cy = (y / V_ROW_U).toInt()
            if (cx !in 0 until VCOLS || cy !in 0 until VROWS) continue
            val near = 0.45f + 0.55f * (z * 0.5f + 0.5f)
            val glyph =
                if (moteSize[k] > 0.8f) {
                    '*'
                } else if (moteSize[k] > 0.4f) {
                    '•'
                } else {
                    '·'
                }
            val warm = moteSize[k] > 0.5f
            val c = if (warm) vcol("#ffe2a0") else vcol("#9ae8ff")
            frame.put(cx, cy, c.scale(near), 1f, glyph)
        }
    }

    private fun faces(t: Float) {
        val lx = -0.5f
        val ly = -0.55f
        val lz = 0.67f
        val order = (0 until 12).sortedBy { f -> faceZ(f) }
        val px = FloatArray(5)
        val py = FloatArray(5)
        val warmC = vcol("#ffc860")
        val coolC = vcol("#5a8cff")
        val tealC = vcol("#32e0c8")
        for (f in order) {
            // The rotated normal: take the mean of the corner directions.
            var nx = 0f
            var ny = 0f
            var nz = 0f
            for (j in 0 until 5) {
                nx += rx[faces[f][j]]
                ny += ry[faces[f][j]]
                nz += rz[faces[f][j]]
            }
            val nl = sqrt(nx * nx + ny * ny + nz * nz)
            nx /= nl
            ny /= nl
            nz /= nl
            if (nz < 0.04f) continue
            for (j in 0 until 5) {
                px[j] = CX + rx[faces[f][j]] * SCALE
                py[j] = CY + ry[faces[f][j]] * SCALE
            }
            val diff = max(0f, nx * lx + ny * ly + nz * lz)
            val spec = (diff * diff * diff * diff * diff * diff).let { it * it }
            val up = 0.5f + 0.5f * (-ny)
            val tint = coolC.mix(tealC, 0.5f + 0.5f * nx).mix(warmC, up * up)
            var mx = 0f
            var my = 0f
            for (j in 0 until 5) {
                mx += px[j] / 5f
                my += py[j] / 5f
            }
            vfillPoly(px, py) { i, x, y ->
                val cx = x + 0.5f
                val cy = (y + 0.5f) * V_ROW_U
                var edge = Float.MAX_VALUE
                for (j in 0 until 5) {
                    val k = (j + 1) % 5
                    val ex = px[k] - px[j]
                    val ey = py[k] - py[j]
                    val el = sqrt(ex * ex + ey * ey)
                    val d = abs(ex * (cy - py[j]) - ey * (cx - px[j])) / el
                    edge = min(edge, d)
                }
                val grain = 0.97f + 0.06f * lat.at(cx * 0.35f + f * 5f, cy * 0.2f)
                var lum = (0.05f + 0.3f * diff) * grain
                var rr = tint.r
                var gg = tint.g
                var bb = tint.b
                if (edge < 1.1f) {
                    lum = 1.15f
                    rr = 1f
                    gg = 0.96f
                    bb = 0.9f
                } else if (edge in 4.2f..5.2f) {
                    lum *= 0.45f
                } else if (edge < 4.2f) {
                    lum *= 0.8f + 0.2f * (edge - 0.9f) / 3.3f
                }
                val l = lum + spec * 0.6f * exp(-((cx - mx) * (cx - mx) + (cy - my) * (cy - my)) / 400f)
                frame.tone(i, rr * l, gg * l, bb * l, 0.12f)
            }
        }
    }

    private fun faceZ(f: Int): Float {
        var z = 0f
        for (j in 0 until 5) z += rz[faces[f][j]]
        return z
    }
}

/**
 * A faceted dodecahedron turning slowly in a dark room: twelve pentagon faces shaded by a lamp from the upper left,
 * each with an engraved inner pentagon and bright edges, tinted from cool at the bottom to warm on top. Motes circle
 * it, in front of and behind it, and a ripple spreads over the floor beneath. The seed places the motes.
 */
public fun dodecahedronPiece(seed: Int = 0): AsciiPiece {
    val scene = Solid(seed)
    return asciiPiece(
        name = "dodecahedron",
        ground = Rgb.fromHex("#03040c"),
        category = "shapes",
        cols = VCOLS,
        rows = VROWS,
        fps = 24,
        still = 3f,
        loop = LOOP,
        note = "a lit dodecahedron with engraved faces turning above a rippling floor, motes circling it",
    ) { time, grid -> scene.draw(vLoopTime(time, LOOP), grid) }
}

/**
 * A faceted dodecahedron turning in a dark room with motes circling it.
 *
 * @param seed varies the motes.
 */
@Composable
public fun AsciiDodecahedron(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A lit dodecahedron turning above a rippling floor with motes circling it",
) {
    val piece = remember(seed) { dodecahedronPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
