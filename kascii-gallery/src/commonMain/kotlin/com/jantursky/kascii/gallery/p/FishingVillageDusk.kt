package com.jantursky.kascii.gallery.p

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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val LOOP = 16f
private const val HORIZON = 22
private const val SUN_X = 124f
private const val LIGHT_X = 170f
private const val LIGHT_Y = 11f
private const val PUFFS = 14

private class House(
    val x: Int,
    val w: Int,
    val base: Int,
    val h: Int,
    val tint: Float,
    val window: Int,
)

private class Boat(
    val x: Float,
    val y: Float,
    val len: Int,
    val sail: Boolean,
    val phase: Float,
)

private class Village(
    seed: Int,
) {
    private val lat = PLattice(seed, 1101, 16)
    private val still = PLattice(seed, 1103)
    private val base = PFrame()
    private val frame = PFrame()
    private val palette: PPalette
    private val skyTop = col("#2a2468")
    private val skyMid = col("#c0486a")
    private val skyLow = col("#ff9a50")
    private val sea = col("#1a4a6a")
    private val seaDeep = col("#0a1a3a")
    private val wood = col("#5a3a26")
    private val roof = col("#7a2e26")
    private val windowGlow = col("#ffc050")
    private val rock = col("#2a2430")
    private val houses = ArrayList<House>()
    private val boats = ArrayList<Boat>()
    private val isSea = BooleanArray(PCELLS)
    private val seaRed = FloatArray(PCELLS)
    private val gulls = FloatArray(6)
    private val gullY = FloatArray(6)
    private val fish = ArrayList<Triple<Float, Float, Float>>()

    init {
        val rng = prng(seed, 1105)
        var x = 2
        for (k in 0 until 5) {
            val w = 11 + rng.int(6)
            val b = 31 + (k % 3)
            houses += House(x, w, b, 6 + rng.int(3), 0.7f + 0.3f * rng.float(), rng.int(3))
            x += w + 3 + rng.int(5)
        }
        boats += Boat(112f, 29.5f, 15, true, 0.1f)
        boats += Boat(136f, 27.5f, 11, true, 0.45f)
        boats += Boat(88f, 33f, 13, false, 0.7f)
        boats += Boat(150f, 36f, 18, true, 0.3f)
        for (g in gulls.indices) {
            gulls[g] = rng.float() * PCOLS
            gullY[g] = 5f + rng.float() * 12f
        }
        fish += Triple(125f, 0.15f, 12f)
        fish += Triple(96f, 0.55f, 10f)
        fish += Triple(142f, 0.82f, 11f)
        buildSky()
        buildShore()
        palette =
            PPalette(
                ramp(14, skyTop, skyMid, skyLow, col("#ffe0a0")) +
                    ramp(10, seaDeep, sea, col("#c06a5a"), col("#ffc880")) +
                    ramp(8, col("#06060e"), rock, col("#5a4a5a")) +
                    tones(wood, 8) +
                    tones(roof, 7) +
                    tones(windowGlow, 9) +
                    tones(col("#f4ead8"), 7) +
                    tones(col("#e0442c"), 6) +
                    tones(col("#a05a4a"), 4) +
                    tones(col("#d8a870"), 5) +
                    listOf(Col(1f, 1f, 1f), col("#05040e")),
            )
    }

    private fun buildSky() {
        for (y in 0 until HORIZON + 1) {
            val h = y / HORIZON.toFloat()
            val c = if (h < 0.55f) skyTop.mix(skyMid, h / 0.55f) else skyMid.mix(skyLow, (h - 0.55f) / 0.45f)
            for (x in 0 until PCOLS) {
                val i = y * PCOLS + x
                val near = exp(-(((x - SUN_X) / 60f) * ((x - SUN_X) / 60f))) * h
                base.r[i] = c.r + 0.2f * near
                base.g[i] = c.g + 0.12f * near
                base.b[i] = c.b
                base.cov[i] = 0.25f + 1.4f * h
            }
        }
        base.glow(SUN_X, HORIZON.toFloat(), 46f, col("#ffb060"), 0.6f)
        base.ellipse(SUN_X, HORIZON.toFloat(), 9f, 4.1f) { a, b ->
            col("#fff4c8")
                .mix(
                    col("#ffb858"),
                    clamp01(0.5f + b * 0.5f),
                ).scale(1f - 0.05f * a * a)
        }
    }

    private fun buildShore() {
        // The cliff on the right carrying the lighthouse, its rock strata catching the last light.
        for (x in 148 until PCOLS) {
            val top = max(30f - 3f * still.fbm(x * 0.08f, 3f, 3), 44f - (x - 150f) * 0.8f).toInt()
            for (y in top until PROWS) {
                val n = still.at(x * 0.3f, y * 0.8f)
                val c = rock.mix(col("#7a4a4a"), 0.35f * clamp01(1f - (y - top) / 8f) + 0.1f * n).scale(0.8f + 0.4f * n)
                base.put(x, y, c, 2f, if (y == top) '▄' else NONE)
            }
        }
        // The lighthouse: a banded tower, a gallery, a lamp room and a cap.
        for (y in 14..32) {
            val half = 3f + (y - 14) * 0.12f
            for (x in (LIGHT_X - half).toInt()..(LIGHT_X + half).toInt()) {
                val band = ((y - 14) / 3) % 2 == 0
                val a = (x - LIGHT_X) / half
                val c = (if (band) col("#e0442c") else col("#f4ead8")).scale(0.7f + 0.3f * (a * 0.5f + 0.5f))
                base.put(x, y, c, 2f)
            }
        }
        for (x in (LIGHT_X - 5).toInt()..(LIGHT_X + 5).toInt()) base.put(x, 13, col("#2a2430"), 2f, '▀')
        for (x in (LIGHT_X - 5).toInt()..(LIGHT_X + 5).toInt()) base.put(x, 12, col("#2a2430"), 2f, '│')
        for (y in 8..11) for (x in (LIGHT_X - 2).toInt()..(LIGHT_X + 2).toInt()) base.put(x, y, col("#fff0b0"), 2f)
        for (d in 0..4) base.put((LIGHT_X - 2 + d).toInt(), 7 - (if (d in 1..3) 1 else 0), col("#2a2430"), 2f, '▄')
        base.put(LIGHT_X.toInt(), 5, col("#2a2430"), 2f, '^')
        // The village shore, a dark spit of land with a stone harbor wall.
        for (x in 0 until 100) {
            val top = (40f + x * 0.07f + 2f * still.fbm(x * 0.07f, 8f, 3)).toInt()
            for (y in top until PROWS) {
                val n = still.at(x * 0.35f, y * 0.9f + 20f)
                base.put(
                    x,
                    y,
                    rock.mix(col("#5a4030"), 0.4f * n).scale(0.8f + 0.2f * n),
                    2f,
                    if (y ==
                        top
                    ) {
                        '▄'
                    } else {
                        NONE
                    },
                )
            }
        }
        // Sea behind everything else, drawn by the dynamic pass; paint its deep base here.
        for (y in HORIZON + 1 until PROWS) {
            val k = (y - HORIZON) / (PROWS - HORIZON).toFloat()
            for (x in 0 until PCOLS) {
                if (base.cov[y * PCOLS + x] >= 1.4f) continue
                base.put(
                    x,
                    y,
                    sea.mix(seaDeep, k).mix(
                        col("#c06a5a"),
                        0.35f * (1f - k) * exp(-(((x - SUN_X) / 70f) * ((x - SUN_X) / 70f))),
                    ),
                    2f,
                )
                isSea[y * PCOLS + x] = true
                seaRed[y * PCOLS + x] = base.r[y * PCOLS + x]
            }
        }
        buildHouses()
        // A long wooden pier with posts, lamp poles and a landing at the end.
        for (x in 50..104) {
            base.put(x, 36, wood.scale(0.95f), 2f, '▀')
            base.put(x, 37, wood.scale(0.55f), 2f, '▄')
            if ((x - 60) % 5 == 0) for (y in 38..41) base.put(x, y, wood.scale(0.45f), 2f, '│')
        }
        for (x in 50..104 step 15) {
            for (y in 31..35) base.put(x, y, wood.scale(0.7f), 2f, '│')
            base.put(x, 30, col("#2a2430"), 2f, '▄')
        }
        for (i in 0 until PCELLS) if (isSea[i] && base.r[i] != seaRed[i]) isSea[i] = false
    }

    private fun buildHouses() {
        for (hs in houses) {
            val bodyTop = hs.base - hs.h
            // Stilts into the water under each house.
            for (x in hs.x + 1..hs.x + hs.w - 2 step 3) {
                for (
                y in hs.base until
                    min(
                        PROWS,
                        hs.base + 4,
                    )
                ) {
                    base.put(x, y, wood.scale(0.4f), 2f, '│')
                }
            }
            for (y in bodyTop until hs.base) {
                for (x in hs.x until hs.x + hs.w) {
                    val plank = (y + x / 2) % 2 == 0
                    val side = (x - hs.x) / hs.w.toFloat()
                    base.put(x, y, wood.scale(hs.tint * (if (plank) 0.8f else 0.6f) * (0.7f + 0.4f * side)), 2f)
                }
            }
            // A steep thatch roof.
            val roofH = 4
            for (r in 0 until roofH) {
                val half = hs.w / 2f + 1.5f - r * (hs.w / 2f + 1f) / roofH
                val cx = hs.x + hs.w / 2f
                for (x in (cx - half).toInt()..(cx + half).toInt()) {
                    base.put(
                        x,
                        bodyTop - 1 - r,
                        roof.scale(0.75f + 0.1f * ((x + r) % 3)),
                        2f,
                        if (x ==
                            (cx - half).toInt()
                        ) {
                            '▟'
                        } else if (x == (cx + half).toInt()) {
                            '▙'
                        } else {
                            NONE
                        },
                    )
                }
            }
            base.put((hs.x + hs.w / 2f).toInt(), bodyTop - 1 - roofH, wood.scale(0.5f), 2f, '^')
        }
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        frame.copyFrom(base)
        clouds(u)
        sunShimmer(u)
        seaWaves(u)
        for (b in boats) boat(b, u)
        windows(u)
        pierLamps(u)
        nets(u)
        smoke(u)
        beam(u)
        fishJump(u)
        gulls(u)
        frame.output(grid, palette)
    }

    private fun clouds(u: Float) {
        for (y in 1..HORIZON - 3) {
            val env = 1f - abs(y - 9f) / 9f
            if (env <= 0f) continue
            for (x in 0 until PCOLS) {
                val n = lat.tiled(x + u * 64f, y * 0.5f, 64f, 3)
                val d = smooth(0.5f, 0.78f, n * (0.6f + 0.6f * env))
                if (d < 0.05f) continue
                val lit = clamp01(0.3f + (y / 18f))
                frame.haze(y * PCOLS + x, col("#a05a88").mix(col("#ffb878"), lit), d * 0.8f)
            }
        }
    }

    /** The sun's glittering path across the water, each ripple band sliding toward the viewer. */
    private fun sunShimmer(u: Float) {
        for (y in HORIZON + 1 until PROWS) {
            val k = (y - HORIZON).toFloat()
            val w = 4f + k * 1.2f
            for (x in (SUN_X - w * 1.8f).toInt()..(SUN_X + w * 1.8f).toInt()) {
                if (x < 0 || x >= PCOLS) continue
                val i = y * PCOLS + x
                val a = (x - SUN_X) / w
                val ripple = sin(PTAU * (u * 2f - k * 0.13f)) * 0.5f + sin(PTAU * (x * 0.09f + k * 0.21f - u)) * 0.5f
                val glint = exp(-a * a) * (0.45f + 0.55f * ripple) * (1f - k / 30f)
                if (glint > 0.12f) frame.light(i, col("#ffc880"), glint * 0.9f)
            }
        }
    }

    /** Wave rows that slide sideways; crests are drawn as tildes, the troughs stay dark. */
    private fun seaWaves(u: Float) {
        for (y in HORIZON + 2 until PROWS) {
            val k = (y - HORIZON).toFloat()
            for (x in 0 until PCOLS) {
                val i = y * PCOLS + x
                if (!isSea[i]) continue
                val w = sin(PTAU * (x * (0.11f + 0.004f * k) * 0.5f - u * (2f + (y % 3)) + k * 0.31f))
                if (w > 0.82f && frame.ch[i] == NONE && abs(frame.cov[i] - 2f) < 0.01f) {
                    val c = sea.mix(col("#ffb078"), 0.3f * exp(-(((x - SUN_X) / 60f) * ((x - SUN_X) / 60f))) + 0.1f)
                    frame.put(x, y, c, 1f, if (w > 0.95f) '~' else '─')
                }
            }
        }
    }

    private fun boat(
        b: Boat,
        u: Float,
    ) {
        val bob = 0.6f * sin(PTAU * (u + b.phase))
        val roll = 0.5f * sin(PTAU * (u * 2f + b.phase * 2f))
        val cx = b.x + 2.5f * sin(PTAU * (u + b.phase * 3f))
        val y = b.y + bob
        val len = b.len
        val dark = wood.scale(0.55f)
        for (i in 0 until len) {
            val x = cx - len / 2f + i
            val up = if (i < 2 || i > len - 3) 1 else 0
            frame.dot(x, y - up * 0.9f, dark, 2f, '▄')
            frame.dot(x, y + 1f, wood.scale(0.4f), 2f, '▀')
        }
        frame.dot(cx - len / 2f - 1f, y - 1.8f, dark, 2f, '▄')
        // The cabin or the mast with a sail that fills and slackens.
        if (b.sail) {
            for (r in 0 until 8) {
                frame.dot(cx, y - 1f - r, wood.scale(0.8f), 2f, '│')
            }
            val fill = 0.7f + 0.3f * sin(PTAU * (u * 2f + b.phase))
            for (r in 0 until 7) {
                val wdt = (r * 0.55f + 1f) * fill
                for (d in 1..wdt.toInt() + 1) {
                    frame.dot(
                        cx + d,
                        y - 2f - (6 - r),
                        col("#f4ead8").scale(0.65f + 0.3f * (d / (wdt + 1f)) - 0.15f * roll * 0.2f),
                        2f,
                        if (d > wdt) '▌' else NONE,
                    )
                }
            }
            frame.dot(cx, y - 9f, col("#e0442c"), 2f, '^')
        } else {
            for (r in 0..1) for (d in -1..2) frame.dot(cx + d, y - 2f - r, wood.scale(0.65f), 2f)
            frame.dot(cx + 3f, y - 2.5f, roof.scale(0.8f), 2f, '▀')
        }
        // The bow lantern and its reflection on the water.
        val flick = 0.85f + 0.15f * sin(PTAU * (u * 6f + b.phase * 5f))
        frame.dot(cx + len / 2f, y - 1.5f, windowGlow.scale(flick), 2f, '●')
        frame.glow(cx + len / 2f + 0.5f, y - 1f, 6f, windowGlow, 0.45f * flick)
        for (r in 2..5) {
            val sway = 0.6f * sin(PTAU * (u * 3f + r * 0.5f))
            frame.dot(cx + len / 2f + sway, y + r, windowGlow.scale(0.6f * flick * (1f - r / 7f)), 1f, '│')
        }
    }

    /** Windows glow warm and flicker; their reflections stretch into the water below in wavering strokes. */
    private fun windows(u: Float) {
        for ((k, hs) in houses.withIndex()) {
            val bodyTop = hs.base - hs.h
            val flick = 0.85f + 0.1f * sin(PTAU * (u * 3f + k * 0.7f)) + 0.05f * sin(PTAU * (u * 7f + k))
            val count = 2 + hs.window % 2
            for (wi in 0 until count) {
                val wx = hs.x + 2 + wi * (hs.w - 4) / count
                if (wx + 2 >= hs.x + hs.w) continue
                val dark = fract(u * (1 + k % 2) + k * 0.31f + wi * 0.4f) < 0.12f && k % 2 == 1
                val s = if (dark) 0.25f else flick
                for (y in bodyTop + 2..bodyTop + 3) for (x in wx..wx + 1) frame.put(x, y, windowGlow.scale(s), 2f)
                frame.glow(wx + 1f, bodyTop + 3f, 7f, windowGlow, 0.35f * s)
                for (r in 1..5) {
                    val sway = 0.7f * sin(PTAU * (u * 2f + r * 0.6f + k))
                    frame.dot(
                        wx + sway,
                        hs.base + 2f + r,
                        windowGlow.scale(s * (0.55f - 0.08f * r)),
                        1f,
                        if (r % 2 ==
                            0
                        ) {
                            '│'
                        } else {
                            '·'
                        },
                    )
                }
            }
        }
    }

    private fun pierLamps(u: Float) {
        for ((k, x) in (50..104 step 15).withIndex()) {
            val flick = 0.8f + 0.2f * sin(PTAU * (u * 5f + k * 0.37f))
            frame.dot(x.toFloat(), 29f, windowGlow.scale(flick), 2f, '●')
            frame.glow(x + 0.5f, 29.5f, 8f, windowGlow, 0.5f * flick)
            for (r in 1..4) {
                frame.dot(
                    x + 0.6f * sin(PTAU * (u * 2f + r * 0.5f)),
                    38f + r,
                    windowGlow.scale(0.45f * flick / r),
                    1f,
                    '│',
                )
            }
        }
    }

    /** Fishing nets hung between poles on the shore, their hanging floats swaying. */
    private fun nets(u: Float) {
        for ((k, x0) in listOf(8, 52).withIndex()) {
            for (i in 0..14) {
                val p = i / 14f
                val y = ropeY(34f, 34f, 1.5f + 0.4f * sin(PTAU * (u + k * 0.3f)), p)
                frame.dot(x0 + i.toFloat(), y, wood.scale(0.9f), 1f, '─')
                if (i % 2 == 0) frame.dot(x0 + i.toFloat(), y + 1f, col("#a05a4a"), 1f, '╵')
                if (i % 4 == 0) frame.dot(x0 + i.toFloat(), y + 2f, col("#d8a870"), 1f, '•')
            }
        }
    }

    private fun smoke(u: Float) {
        for ((k, hs) in houses.withIndex()) {
            if (k % 2 != 0) continue
            val cx = hs.x + hs.w * 0.7f
            val top = hs.base - hs.h - 5f
            for (p in 0 until PUFFS / 2) {
                val life = fract(u + p / (PUFFS / 2f) + k * 0.13f)
                val y = top - life * 9f
                val x = cx + life * 4f + 1.2f * sin(PTAU * (life + k))
                val v = (1f - life) * smooth(0f, 0.15f, life)
                if (v > 0.1f) frame.dot(x, y, col("#a09098"), min(1f, v * 1.3f), if (life < 0.4f) '•' else '·')
            }
        }
    }

    /** The lighthouse beam: two opposite arms turning half a circle per loop, fading with distance. */
    private fun beam(u: Float) {
        val phi = PI.toFloat() * u * 1f + 0.4f
        val d0x = cos(phi)
        val d0y = sin(phi)
        val flash = 0.85f + 0.15f * sin(PTAU * u * 8f)
        for (y in 0 until PROWS) {
            for (x in 0 until PCOLS) {
                val dx = x + 0.5f - LIGHT_X
                val dy = (y + 0.5f - LIGHT_Y) * ROW_U
                val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                if (dist < 5f || dist > 120f) continue
                val ang = abs(atan2(dx * d0y - dy * d0x, dx * d0x + dy * d0y))
                val dd = min(ang, PI.toFloat() - ang)
                val onAxis = abs(dx * d0x + dy * d0y) / dist
                val k = exp(-(dd / 0.1f) * (dd / 0.1f)) * exp(-dist / 70f) * 0.5f * onAxis
                if (k > 0.06f) frame.haze(y * PCOLS + x, col("#fff2c0"), k * flash)
            }
        }
        frame.glow(LIGHT_X + 0.5f, LIGHT_Y - 1f, 8f, col("#fff0b0"), 0.7f * flash)
    }

    /** Fish leaping from the sea in arcs, with a splash ring at each end. */
    private fun fishJump(u: Float) {
        for ((x, u0, span) in fish) {
            val p = fract(u - u0)
            val dur = 0.1f
            if (p < dur) {
                val q = p / dur
                val fx = x + (q - 0.5f) * span
                val fy = 29f - 7f * (1f - (2f * q - 1f) * (2f * q - 1f)) + 6f
                frame.dot(fx, fy, col("#d8e0f0"), 2f, if (q < 0.5f) '╱' else '╲')
                frame.dot(fx - (q - 0.5f) * 2f, fy + 0.5f, col("#7a8aa0"), 1f, '·')
            }
            val ring = fract(u - u0 - dur)
            if (ring < 0.12f) {
                val r = ring / 0.12f
                val sx = x + span / 2f
                for (a in -3..3) {
                    val rx = sx + a * (1f + 3f * r)
                    frame.dot(rx, 35f + abs(a) * 0.1f, col("#c0d0e0").scale(1f - r), 1f, if (abs(a) == 3) '·' else '─')
                }
            }
        }
    }

    private fun gulls(u: Float) {
        for (g in gulls.indices) {
            val x = wrapTo(gulls[g] + u * PCOLS.toFloat(), PCOLS.toFloat())
            val y = gullY[g] + 1.6f * sin(PTAU * (u * 3f + g * 0.4f))
            val up = sin(PTAU * (u * 24f + g)) > 0f
            frame.dot(x, y, col("#2a1a3a"), 2f, if (up) '╲' else '╱')
            frame.dot(x + 1f, y, col("#2a1a3a"), 2f, if (up) '╱' else '╲')
            frame.dot(x - 1f, y, col("#2a1a3a"), 2f, '─')
            frame.dot(x + 2f, y, col("#2a1a3a"), 2f, '─')
        }
    }
}

/**
 * A fishing village at dusk. A low red sun sets behind a glittering sea, stilt houses with flickering windows and
 * smoking chimneys crowd a rocky shore with a lamp-lit pier and drying nets, fishing boats bob with their lanterns and
 * sails, fish leap in arcs, gulls cross and a striped lighthouse sweeps a long beam over the water. The seed sets the
 * houses, boats and birds.
 */
public fun fishingVillageDuskPiece(seed: Int = 0): AsciiPiece {
    val scene = Village(seed)
    return asciiPiece(
        name = "fishing village at dusk",
        ground = Rgb.fromHex("#05040e"),
        category = "scenes",
        cols = PCOLS,
        rows = PROWS,
        fps = 15,
        still = 3f,
        loop = LOOP,
        note = "a stilt-house fishing village with boats and a lighthouse beam under a setting sun, 16 s loop",
    ) { time, grid -> scene.draw(loopTime(time, LOOP), grid) }
}

/**
 * A fishing village at dusk with boats, a lit pier and a sweeping lighthouse beam.
 *
 * @param seed sets the houses, boats and birds.
 */
@Composable
public fun AsciiFishingVillageDusk(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A fishing village at dusk with boats, a lit pier and a sweeping lighthouse beam",
) {
    val piece = remember(seed) { fishingVillageDuskPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
