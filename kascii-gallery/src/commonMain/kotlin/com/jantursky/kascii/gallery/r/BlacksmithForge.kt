package com.jantursky.kascii.gallery.r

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
import com.jantursky.kascii.gallery.loopTime
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 12f
private const val BLOWS = 8
private const val FIRE_X = 46f
private const val FIRE_Y = 30f
private const val ANVIL_X = 118f
private const val ANVIL_TOP = 31
private const val FLOOR = 37
private const val FLAMES = 90
private const val SPARKS = 34
private const val MOTES = 36
private const val HIT = 0.82f

private class Forge(
    seed: Int,
) {
    private val base = RFrame()
    private val objs = RFrame()
    private val dyn = RFrame()
    private val blank = RFrame()
    private val frame = RFrame()
    private val heat = RHeat()
    private val palette: RPalette
    private val lat = RLattice(seed, 501)
    private val albedoR = FloatArray(RCELLS)
    private val albedoG = FloatArray(RCELLS)
    private val albedoB = FloatArray(RCELLS)
    private val fXo = FloatArray(FLAMES)
    private val fHeight = FloatArray(FLAMES)
    private val fPhase = FloatArray(FLAMES)
    private val fRate = IntArray(FLAMES)
    private val sVx = FloatArray(SPARKS)
    private val sVy = FloatArray(SPARKS)
    private val sLife = FloatArray(SPARKS)
    private val mX = FloatArray(MOTES)
    private val mY = FloatArray(MOTES)
    private val mP = FloatArray(MOTES)
    private val fireRamp: List<Col>
    private val ember = col("#ff7a24")
    private val fireWhite = col("#fff0b8")
    private val moon = col("#5a8ad0")
    private val iron = col("#ff9a3a")

    init {
        val rng = rrng(seed, 503)
        for (k in 0 until FLAMES) {
            fXo[k] = (rng.float() + rng.float() - 1f) * 12f
            fHeight[k] = (4f + 7f * exp(-abs(fXo[k]) * 0.15f)) * (0.6f + 0.6f * rng.float())
            fPhase[k] = rng.float()
            fRate[k] = 7 + rng.int(6)
        }
        for (k in 0 until SPARKS) {
            val a = (-0.15f + 1.1f * rng.float()) * 3.14159f
            val v = 14f + 26f * rng.float()
            sVx[k] = cos(a) * v * (if (rng.float() < 0.25f) -0.6f else 1f)
            sVy[k] = sin(a) * v * 0.45f
            sLife[k] = 0.25f + 0.2f * rng.float()
        }
        for (k in 0 until MOTES) {
            mX[k] = rng.float()
            mY[k] = rng.float()
            mP[k] = rng.float()
        }
        fireRamp =
            ramp(14, col("#2a0404"), col("#8a1404"), col("#e04a08"), col("#ff9a1c"), col("#ffd860"), col("#fff6d0"))
        buildRoom()
        buildObjects()
        palette = RPalette(buildPalette())
    }

    private fun buildPalette(): List<Col> =
        ramp(12, col("#040302"), col("#14100e"), col("#2e2420"), col("#5a463a"), col("#8a6a52")) +
            ramp(14, col("#0a0604"), col("#3a1608"), col("#8a3a10"), col("#e0701c"), col("#ffb048"), col("#ffe8a0")) +
            fireRamp +
            ramp(8, col("#06080e"), col("#10182a"), col("#1e2c4a"), col("#3a5280"), col("#7a9ac8")) +
            ramp(8, col("#080a0e"), col("#181c24"), col("#303844"), col("#58626e"), col("#9aa4b0")) +
            ramp(6, col("#1a0c06"), col("#3a1c0c"), col("#6a3a1a"), col("#946238")) +
            ramp(5, col("#0e0a0a"), col("#2a1a1a"), col("#4a2e2a")) +
            ramp(6, col("#4a2a1a"), col("#8a5a3a"), col("#d0a080"))

    private fun buildRoom() {
        for (y in 0 until RROWS) {
            for (x in 0 until RCOLS) {
                val i = y * RCOLS + x
                if (y < FLOOR) {
                    // Vertical boards with grain and dark seams.
                    val board = (x / 6)
                    val seam = if (x % 6 == 0) 0.55f else 1f
                    val tint = 0.8f + 0.4f * lat.at(board * 3.1f, 2f) + 0.2f * lat.at(x * 0.25f, y * 0.06f)
                    albedoR[i] = 0.30f * tint * seam
                    albedoG[i] = 0.2f * tint * seam
                    albedoB[i] = 0.14f * tint * seam
                } else {
                    val plank = ((y - FLOOR) / 2)
                    val seam = if ((y - FLOOR) % 2 == 0) 0.6f else 1f
                    val tint = 0.75f + 0.5f * lat.at(x * 0.05f + plank * 4.7f, plank * 1.3f)
                    albedoR[i] = 0.26f * tint * seam
                    albedoG[i] = 0.17f * tint * seam
                    albedoB[i] = 0.12f * tint * seam
                }
            }
        }
    }

    private fun buildObjects() {
        val brick = ramp(6, col("#1c1412"), col("#34261e"), col("#52382a"), col("#704a34"))
        val steel = ramp(6, col("#12161c"), col("#262e38"), col("#44505e"), col("#76848f"))
        val wood = ramp(6, col("#1a0c06"), col("#3a1c0c"), col("#6a3a1a"), col("#946238"))
        // The stone hood and chimney, tapering up out of the frame.
        for (y in 0..23) {
            val half = if (y < 12) 8 + y / 4 else 11 + (y - 12) * 2
            for (x in (FIRE_X - half).toInt()..(FIRE_X + half).toInt()) {
                val mortar = (y % 3 == 0) || ((x + (y / 3) * 5) % 9 == 0)
                val c = brick[(1f + 2.5f * lat.at(x * 0.4f, y * 0.5f)).toInt().coerceIn(0, 3)]
                objs.put(x, y, if (mortar) c.scale(0.55f) else c, 2f, if (mortar) '▒' else '█')
            }
        }
        // The hearth: a brick platform with the firebox cut into it.
        for (y in 24..FLOOR) {
            for (x in 16..76) {
                val inBox = x in 31..61 && y in 19..32
                val c = brick[(1f + 2.5f * lat.at(x * 0.5f, y * 0.6f)).toInt().coerceIn(0, 3)]
                val mortar = ((y - 24) % 3 == 0) || ((x + (y / 3) * 7) % 10 == 0)
                if (inBox) {
                    objs.put(x, y, col("#0a0402"), 2f, '█')
                } else if (y >= 24) {
                    objs.put(x, y, if (mortar) c.scale(0.55f) else c, 2f, if (mortar) '▒' else '█')
                }
            }
        }
        for (x in 14..78) objs.put(x, 23, brick[3], 2f, '▄')
        // A bed of coals inside the firebox.
        for (x in 33..59) for (y in 31..32) objs.put(x, y, col("#7a1c08"), 2f, if ((x + y) % 2 == 0) '▄' else '█')
        // The bellows on its frame, to the right of the hearth (its body is drawn each frame).
        for (y in 31..FLOOR) objs.put(86, y, wood[2], 2f, '│')
        for (y in 31..FLOOR) objs.put(96, y, wood[2], 2f, '│')
        // Tool rack and horseshoes on the back wall.
        for (x in 84..134) objs.put(x, 9, wood[3], 2f, '▄')
        for (k in 0..4) {
            val tx = 88 + k * 9
            for (y in 10..15) objs.put(tx, y, steel[2], 2f, '│')
            when (k) {
                0 -> for (y in 15..17) for (x in tx - 1..tx + 2) objs.put(x, y, steel[3], 2f, '█')

                1 -> for (d in 0..4) {
                    objs.put(tx - d / 2, 15 + d, steel[2], 2f, '╱')
                    objs.put(tx + d / 2, 15 + d, steel[2], 2f, '╲')
                }

                2 -> for (y in 10..19) objs.put(tx + 1, y, steel[1], 2f, '│')

                3 -> for (x in tx - 2..tx + 2) objs.put(x, 16, steel[3], 2f, '▀')

                else -> for (y in 15..18) objs.put(tx, y, wood[3], 2f, '█')
            }
        }
        for (k in 0..3) {
            val hx = 104 + k * 10
            val hy = 21 + (k % 2) * 3
            objs.put(hx, hy, steel[3], 2f, '╭')
            objs.put(hx + 3, hy, steel[3], 2f, '╮')
            objs.put(hx, hy + 1, steel[3], 2f, '│')
            objs.put(hx + 3, hy + 1, steel[3], 2f, '│')
            objs.put(hx + 1, hy + 2, steel[3], 2f, '─')
            objs.put(hx + 2, hy + 2, steel[3], 2f, '─')
        }
        // The stump and the anvil.
        for (y in 34..40) {
            val half = 6 + (y - 34) / 3
            for (x in (ANVIL_X - half).toInt()..(ANVIL_X + half).toInt()) {
                val c = wood[(1f + 3f * lat.at(x * 0.7f, y * 0.12f)).toInt().coerceIn(0, 3)]
                objs.put(x, y, c, 2f, if ((x - 3) % 5 == 0) '│' else '█')
            }
        }
        for (x in 108..128) objs.put(x, ANVIL_TOP, steel[3], 2f, '▄')
        for (x in 109..127) objs.put(x, ANVIL_TOP + 1, steel[3], 2f, '█')
        for (x in 129..136) objs.put(x, ANVIL_TOP + 1, steel[2], 2f, if (x > 133) '▀' else '█')
        for (x in 112..122) objs.put(x, ANVIL_TOP + 2, steel[2], 2f, '█')
        for (x in 111..123) objs.put(x, ANVIL_TOP + 3, steel[1], 2f, '█')
        for (x in 109..125) objs.put(x, ANVIL_TOP + 4, steel[2], 2f, if (x % 3 == 0) '▄' else '█')
        // The quench barrel.
        for (y in 30..FLOOR + 2) {
            val bulge = 1f - 0.04f * abs(y - 34f)
            val half = (8 * bulge).toInt()
            for (x in 163 - half..163 + half) {
                val hoop = y == 31 || y == 38
                objs.put(
                    x,
                    y,
                    if (hoop) steel[2] else wood[(1 + (x - 155) / 6).coerceIn(0, 3)],
                    2f,
                    if (hoop) '▀' else '█',
                )
            }
        }
        for (x in 156..170) objs.put(x, 30, col("#06141c"), 2f, '█')
        // The window high on the right wall.
        for (y in 4..16) {
            for (x in 163..186) {
                val frameBar = x == 163 || x == 186 || y == 4 || y == 16 || x == 175 || y == 10
                objs.put(x, y, if (frameBar) wood[1] else moon.scale(0.6f), 2f, if (frameBar) '█' else '▓')
            }
        }
        // Coal sack and scraps beside the hearth, and the blacksmith's legs, apron and torso.
        for (y in 33..FLOOR) {
            for (x in 80..86) {
                if (x - 80 <
                    y - 31
                ) {
                    objs.put(x, y, col("#0c0a0a"), 2f, if ((x + y) % 3 == 0) '▓' else '█')
                }
            }
        }
        val cloth = col("#4a4660")
        val apron = col("#8a4a24")
        for (y in 32..FLOOR + 3) {
            for (x in 97..100) objs.put(x, y, cloth.scale(0.8f), 2f, '█')
            for (x in 102..105) objs.put(x, y, cloth.scale(0.9f), 2f, '█')
        }
        for (x in 96..101) objs.put(x, FLOOR + 4, col("#1a1210"), 2f, '▄')
        for (x in 102..107) objs.put(x, FLOOR + 4, col("#1a1210"), 2f, '▄')
        for (y in 22..32) for (x in 95..105) objs.put(x, y, if (x >= 101) apron else cloth, 2f, '█')
        for (y in 25..32) for (x in 102..106) objs.put(x, y, apron.scale(1.1f), 2f, if (y == 25) '▄' else '█')
        objs.put(95, 22, cloth.scale(1.3f), 2f, '▌')
        objs.ellipse(101f, 19.2f, 3.2f, 1.8f) { a, b -> col("#c89878").scale(0.55f + 0.25f * a - 0.12f * b) }
        for (x in 97..105) objs.put(x, 17, col("#2a1a14"), 2f, '▄')
        for (x in 98..104) objs.put(x, 16, col("#2a1a14"), 2f, '▄')
        for (x in 99..104) objs.put(x, 21, col("#3a2418"), 2f, '▀')
    }

    private fun lightAt(
        x: Float,
        y: Float,
        flick: Float,
        flash: Float,
    ): Float {
        val df = dist(x, y, FIRE_X, FIRE_Y - 1f)
        val da = dist(x, y, ANVIL_X, ANVIL_TOP - 1f)
        return flick * (0.75f * exp(-(df * df) / (40f * 40f)) + 0.5f * exp(-(df * df) / (12f * 12f))) +
            (0.12f + flash * 0.8f) * exp(-(da * da) / (22f * 22f)) + 0.2f * exp(-(da * da) / (8f * 8f)) * (0.5f + flash)
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        val pump = 0.5f + 0.5f * turn(4, u, 0.1f)
        val flick = 0.78f + 0.12f * turn(7, u) + 0.06f * turn(13, u, 0.3f) + 0.14f * pump
        val s = fract(u * BLOWS)
        val tau = fract(s - HIT)
        val flash = exp(-tau * 20f)
        room(u, flick, flash)
        beam(u)
        frame.let { f ->
            for (i in 0 until RCELLS) {
                if (objs.cov[i] <= 0f) continue
                val x = (i % RCOLS).toFloat()
                val y = (i / RCOLS).toFloat()
                shadeInto(f, objs, i, x, y, flick, flash)
            }
        }
        for (y in 5..15) {
            for (x in 164..185) {
                if (x != 175 &&
                    y != 10
                ) {
                    frame.put(
                        x,
                        y,
                        moon.scale(0.75f + 0.2f * (1f - (y - 5) / 10f)),
                        2f,
                        if ((x + y) % 5 ==
                            0
                        ) {
                            '▒'
                        } else {
                            '█'
                        },
                    )
                }
            }
        }
        dyn.copyFrom(blank)
        smith(s, dyn)
        bellows(u, dyn)
        for (i in 0 until RCELLS) {
            if (dyn.cov[i] <= 0f) continue
            shadeInto(frame, dyn, i, (i % RCOLS).toFloat(), (i / RCOLS).toFloat(), flick, flash)
        }
        ironBar(tau)
        fire(u, pump)
        sparks(tau)
        steamAndSmoke(u)
        motes(u)
        frame.glow(ANVIL_X, ANVIL_TOP - 2f, 9f, fireWhite, 0.55f * flash)
        frame.output(grid, palette)
    }

    private fun shadeInto(
        f: RFrame,
        src: RFrame,
        i: Int,
        x: Float,
        y: Float,
        flick: Float,
        flash: Float,
    ) {
        val k = lightAt(x, y, flick, flash)
        f.set(
            i,
            src.r[i] * (0.5f + k * 2.2f) + ember.r * k * 0.16f,
            src.g[i] * (0.5f + k * 1.6f) + ember.g * k * 0.07f,
            src.b[i] * (0.55f + k * 0.8f),
            src.cov[i],
            src.ch[i],
        )
    }

    private fun room(
        u: Float,
        flick: Float,
        flash: Float,
    ) {
        for (y in 0 until RROWS) {
            for (x in 0 until RCOLS) {
                val i = y * RCOLS + x
                val k = lightAt(x.toFloat(), y.toFloat(), flick, flash)
                val r = albedoR[i] * (0.3f + k * 2.6f) + ember.r * k * 0.1f
                val g = albedoG[i] * (0.3f + k * 1.9f) + ember.g * k * 0.04f
                val b = albedoB[i] * (0.4f + k * 0.9f)
                frame.tone(i, r, g, b, 0.17f)
                val seam = if (y < FLOOR) x % 6 == 0 else (y - FLOOR) % 2 == 0
                if (seam && k > 0.06f && frame.cov[i] > 1.4f) frame.ch[i] = if (y < FLOOR) '│' else '─'
            }
        }
    }

    private fun beam(u: Float) {
        // A shaft of moonlight from the window, slanting down to the floor.
        for (y in 17 until RROWS) {
            val cx = 175f - (y - 16) * 1.15f
            val half = 11f + (y - 16) * 0.12f
            for (x in (cx - half - 2f).toInt()..(cx + half + 2f).toInt()) {
                if (x !in 0 until RCOLS) continue
                val edge = smooth(half + 2f, half - 2f, abs(x - cx))
                val i = y * RCOLS + x
                val ripple = 0.8f + 0.2f * turn(2, u, x * 0.02f + y * 0.03f)
                val v = edge * 0.2f * ripple
                if (v < 0.03f) continue
                val lum = frame.cov[i]
                if (lum > 1.4f) {
                    frame.set(
                        i,
                        frame.r[i] + moon.r * v * 0.8f,
                        frame.g[i] + moon.g * v * 0.8f,
                        frame.b[i] + moon.b * v,
                        lum,
                        frame.ch[i],
                    )
                } else {
                    frame.tone(
                        i,
                        frame.r[i] + moon.r * v * 0.6f,
                        frame.g[i] + moon.g * v * 0.7f,
                        frame.b[i] + moon.b * v,
                        0.2f,
                    )
                }
            }
        }
    }

    private fun smith(
        s: Float,
        f: RFrame,
    ) {
        // The hammer arm swings up slowly and comes down hard, striking at HIT of each blow.
        val a =
            when {
                s < 0.72f -> -0.2f + 1.5f * smooth(0f, 0.72f, s)
                s < HIT -> 1.3f - 1.5f * ((s - 0.72f) / (HIT - 0.72f)).let { it * it }
                else -> -0.2f
            }
        val sx = 103f
        val sy = 25f
        val len = 15f
        val hx = sx + cos(a) * len
        val hy = sy - sin(a) * len / ROW_U
        val cloth = col("#34303c")
        val skin = col("#a07858")
        f.segment(sx, sy, hx, hy, 1.4f) { e -> cloth.scale(1f + 0.2f * e) }
        f.ellipse(hx, hy, 1.4f, 0.8f) { _, _ -> skin }
        // The handle runs on past the fist; the head is a block at its end.
        val ex = hx + cos(a - 0.5f) * 3f
        val ey = hy - sin(a - 0.5f) * 3f / ROW_U
        f.segment(hx, hy, ex, ey, 0.9f) { col("#6a4a2a") }
        val hxx = ex.toInt()
        val hyy = ey.toInt()
        for (dy in -1..1) {
            for (dx in -2..2) {
                f.put(
                    hxx + dx,
                    hyy + dy,
                    col("#6a7480").scale(
                        if (dy <
                            0
                        ) {
                            1.2f
                        } else {
                            0.8f
                        },
                    ),
                    2f,
                    '█',
                )
            }
        }
        // The off arm holds the tongs forward to the work.
        f.segment(103f, 26f, 114f, 29.5f, 1.2f) { cloth }
        f.segment(114f, 29.5f, 138f, 35.5f, 0.55f) { col("#58626e") }
        f.segment(114f, 30.2f, 138f, 36.4f, 0.55f) { col("#3a4450") }
    }

    private fun bellows(
        u: Float,
        f: RFrame,
    ) {
        val squeeze = 0.5f + 0.5f * turn(4, u, 0.1f)
        val top = 31f + 2.5f * squeeze
        for (x in 87..95) {
            val belly = 1f - abs(x - 91f) / 5f
            val ytop = top + 1.5f * (1f - belly)
            for (y in ytop.toInt()..36) {
                val folds = (y + x / 3) % 2 == 0
                f.put(x, y, col("#5a3a22").scale(if (folds) 1f else 0.75f), 2f, if (folds) '█' else '▓')
            }
        }
        for (x in 78..87) f.put(x, 34, col("#303844"), 2f, '▄')
        f.segment(91f, top - 0.5f, 91f + 10f * (1f - squeeze * 0.4f), top - 9f + 3f * squeeze, 0.9f) { col("#6a4a2a") }
    }

    private fun ironBar(tau: Float) {
        val g = 0.45f + 0.55f * exp(-tau * 2.6f)
        val hot = iron.mix(fireWhite, g * 0.8f)
        for (x in 109..131) {
            val fade = smooth(131f, 118f, x.toFloat())
            val c = hot.scale(0.45f + 0.55f * g).mix(col("#5a2010"), (1f - fade) * 0.7f)
            frame.put(x, ANVIL_TOP - 1, c, 2f, '█')
            if (x < 127) frame.put(x, ANVIL_TOP - 2, c.scale(0.8f), 2f, '▄')
        }
        frame.glow(118f, ANVIL_TOP - 1f, 14f, iron, 0.12f + 0.3f * g)
    }

    private fun fire(
        u: Float,
        pump: Float,
    ) {
        heat.clear()
        for (k in 0 until FLAMES) {
            val p = fract(fPhase[k] + fRate[k] * u)
            val sway = (0.8f + 1.8f * p) * turn(1 + k % 3, u, fPhase[k] * 3f)
            val h = fHeight[k] * 1.55f * (0.75f + 0.45f * pump)
            val x = FIRE_X + fXo[k] * (1f - 0.5f * p) + sway
            val y = FIRE_Y + 0.6f - p * h
            val rad = 1.2f + 2.8f * (1f - 0.55f * p)
            heat.splat(x, y, rad, 0.15f * sqrt(max(0f, 1f - p)) + 0.01f)
        }
        heat.splat(FIRE_X, FIRE_Y + 0.5f, 8f, 0.05f * (0.6f + pump))
        // Keep the flames inside the firebox opening and under the hood.
        for (i in 0 until RCELLS) {
            val x = i % RCOLS
            val y = i / RCOLS
            if (x !in 31..61 || y > 32 || y < 19) heat.v[i] = 0f
        }
        heat.paint(frame, fireRamp, 0.06f, 0.3f)
        frame.glow(FIRE_X, FIRE_Y - 1f, 20f, ember, 0.2f + 0.16f * pump)
    }

    private fun sparks(tau: Float) {
        for (k in 0 until SPARKS) {
            val life = sLife[k]
            val p = tau / life
            if (p > 1f) continue
            val sec = tau * (LOOP / BLOWS)
            val x = ANVIL_X - 2f + sVx[k] * sec
            val y = ANVIL_TOP - 2f - sVy[k] * sec + 30f * sec * sec * 0.5f / ROW_U * 2f
            val a = 1f - p
            frame.dot(
                x,
                y,
                fireWhite.mix(ember, p).scale(0.55f + 0.6f * a),
                1f,
                if (a >
                    0.6f
                ) {
                    '*'
                } else if (a > 0.3f) {
                    '+'
                } else {
                    '·'
                },
            )
            frame.dot(x - sVx[k] * 0.02f, y + 0.3f, ember.scale(0.7f * a), 1f, '·')
        }
    }

    private fun steamAndSmoke(u: Float) {
        // Steam from the quench barrel.
        for (k in 0 until 10) {
            val p = fract(k / 10f + 2f * u)
            val a = smooth(0f, 0.1f, p) * (1f - p)
            val x = 163f + 5f * sin(RTAU * (2f * u + k * 0.27f)) * p + (k % 3 - 1) * 2.5f * p
            val y = 29f - p * 14f
            val g = 0.6f + 0.35f * a
            frame.dot(
                x,
                y,
                Col(g * 0.9f, g, g * 1.1f),
                1f,
                if (a > 0.5f) {
                    '●'
                } else if (a > 0.25f) {
                    '•'
                } else {
                    '·'
                },
            )
        }
        // Smoke up the chimney, lit warm from below.
        for (k in 0 until 12) {
            val p = fract(k / 12f + u)
            val a = smooth(0f, 0.1f, p) * (1f - 0.6f * p)
            val x = FIRE_X + 2f * sin(RTAU * (u * 2f + k * 0.21f) + p * 5f)
            val y = 22f - p * 24f
            val g = 0.12f + 0.2f * a
            frame.dot(x, y, Col(g * 1.3f, g, g * 0.9f), 1f, if (a > 0.5f) '•' else '·')
        }
    }

    private fun motes(u: Float) {
        for (k in 0 until MOTES) {
            val y = 18f + mY[k] * 28f
            val cx = 175f - (y - 16) * 1.15f
            val x = cx + (mX[k] - 0.5f) * 20f + 2.5f * turn(1, u, mP[k]) + 6f * turn(2, u, mP[k] * 2f) * 0.2f
            val yy = y + 1.5f * turn(1 + k % 2, u, mP[k] + 0.25f)
            val a = 0.5f + 0.5f * turn(2 + k % 3, u, mP[k])
            if (a < 0.35f) continue
            frame.dot(x, yy, moon.mix(col("#ffffff"), 0.5f).scale(0.5f + 0.5f * a), 1f, if (a > 0.85f) '+' else '·')
        }
    }
}

/**
 * A blacksmith's forge at night: a smith swings a hammer at a glowing bar on his anvil eight times a loop, each blow
 * throwing a fan of sparks and a flash of light across the shop. A stone hearth burns with flames that rise and flare
 * as the bellows pumps, smoke climbs the chimney, steam drifts off the quench barrel and a shaft of moonlight from the
 * window crosses the floor with dust in it. The seed shapes the flames, the sparks, the grain and the dust. Every
 * motion repeats a whole number of times per loop.
 */
public fun blacksmithForgePiece(seed: Int = 0): AsciiPiece {
    val scene = Forge(seed)
    return asciiPiece(
        name = "blacksmith forge",
        ground = Rgb.fromHex("#040302"),
        category = "scenes",
        cols = RCOLS,
        rows = RROWS,
        fps = 20,
        still = 3.5f,
        loop = LOOP,
        note = "a smith hammering a glowing bar on an anvil in a firelit forge, sparks flying and bellows pumping",
    ) { time, grid -> scene.draw(loopTime(time, LOOP), grid) }
}

/**
 * A blacksmith hammering glowing iron at a firelit forge, with sparks, bellows, smoke and moonlight.
 *
 * @param seed shapes the flames, the sparks, the grain and the dust.
 */
@Composable
public fun AsciiBlacksmithForge(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A blacksmith hammering glowing iron at a firelit forge, sparks flying",
) {
    val piece = remember(seed) { blacksmithForgePiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
