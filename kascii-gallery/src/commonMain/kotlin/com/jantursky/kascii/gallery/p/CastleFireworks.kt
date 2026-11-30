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
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private const val LOOP = 20f
private const val WATER = 38
private const val CASTLE_X = 96

/** One firework shell: fires [rate] times per loop starting at loop phase [start], bursting of [kind] in [color]. */
private class Shell(
    val x: Float,
    val burstY: Float,
    val start: Float,
    val rate: Int,
    val kind: Int,
    val color: Int,
    val size: Float,
)

private class Window(
    val x: Int,
    val y: Int,
    val phase: Float,
    val rate: Int,
)

private class Fireworks(
    seed: Int,
) {
    private val lat = PLattice(seed, 1301)
    private val base = PFrame()
    private val frame = PFrame()
    private val palette: PPalette
    private val stars = PStars(seed, 1303, 110, 24)
    private val skyTop = col("#04051a")
    private val skyLow = col("#1a2a5a")
    private val stone = col("#6a7090")
    private val roofBlue = col("#2a5a9a")
    private val roofRed = col("#a02a3a")
    private val warm = col("#ffc060")
    private val water = col("#0a1a3a")
    private val shades =
        listOf(
            col("#ffc040"),
            col("#ff3a4a"),
            col("#4aff80"),
            col("#40d8ff"),
            col("#ff50d8"),
            col("#f0f0ff"),
            col("#9a6aff"),
        )
    private val shells = ArrayList<Shell>()
    private val windows = ArrayList<Window>()
    private val isWater = BooleanArray(PCELLS)
    private val wallTop = IntArray(PCOLS)
    private val flagPoles = ArrayList<Triple<Int, Int, Int>>()

    init {
        val rng = prng(seed, 1305)
        val kinds = intArrayOf(0, 1, 2, 3, 4, 0, 2, 1)
        val rates = intArrayOf(1, 1, 1, 1, 2, 1, 2, 1)
        val spots = floatArrayOf(24f, 160f, 42f, 176f, 76f, 120f, 12f, 146f)
        for (k in 0 until 8) {
            shells +=
                Shell(
                    spots[k] + (rng.float() - 0.5f) * 10f,
                    4f + rng.float() * 11f,
                    k / 8f + 0.03f * rng.float(),
                    rates[k],
                    kinds[k],
                    (k + rng.int(3)) % shades.size,
                    0.85f + 0.4f * rng.float(),
                )
        }
        buildSky()
        buildLand()
        buildCastle(rng)
        palette =
            Colors.build(shades, stone, roofBlue, roofRed, warm, water, skyTop, skyLow)
    }

    private object Colors {
        fun build(
            shades: List<Col>,
            stone: Col,
            roofBlue: Col,
            roofRed: Col,
            warm: Col,
            water: Col,
            skyTop: Col,
            skyLow: Col,
        ): PPalette {
            val all = ArrayList<Col>()
            all += ramp(12, skyTop, col("#0c1440"), skyLow, col("#4a5a9a"))
            all += ramp(12, col("#05060e"), stone.scale(0.4f), stone, col("#d0d8f8"))
            all += tones(roofBlue, 8)
            all += tones(roofRed, 8)
            all += tones(warm, 9)
            all += ramp(8, col("#040818"), water, col("#2a4a8a"))
            for (s in shades) all += tones(s, 9)
            all += tones(col("#1a3a2a"), 6)
            all += listOf(Col(1f, 1f, 1f), col("#02030c"))
            return PPalette(all)
        }
    }

    private fun buildSky() {
        for (y in 0 until PROWS) {
            val h = min(1f, y / 36f)
            val c = skyTop.mix(skyLow, h * h)
            for (x in 0 until PCOLS) {
                val i = y * PCOLS + x
                base.r[i] = c.r
                base.g[i] = c.g
                base.b[i] = c.b
                base.cov[i] = 0.2f + 1.1f * h
            }
        }
    }

    private fun buildLand() {
        // Far hills with a few village lights, then the castle hill, then dark banks at both lower corners.
        for (x in 0 until PCOLS) {
            val top = (31f + 12f * (0.5f - lat.fbm(x * 0.03f, 2f, 4))).toInt()
            for (y in top until WATER) {
                val k = clamp01((y - top) / 6f)
                base.put(x, y, col("#0c1a3a").mix(col("#1a2a50"), 0.4f * (1f - k)), 2f, if (y == top) '▄' else NONE)
            }
        }
        val rng = prng(5, 1307)
        for (k in 0 until 18) {
            val x = rng.int(PCOLS)
            val y = (31f + 12f * (0.5f - lat.fbm(x * 0.03f, 2f, 4))).toInt() + 2 + rng.int(3)
            if (y < WATER - 1) base.put(x, y, warm.scale(0.5f), 1f, '·')
        }
        for (x in 40 until 154) {
            val a = (x - CASTLE_X) / 57f
            val top = (34f - 4f * (1f - a * a) + 1.5f * lat.at(x * 0.2f, 3f)).toInt()
            for (y in top until WATER) {
                val n = lat.at(x * 0.4f, y * 0.8f)
                base.put(
                    x,
                    y,
                    col(
                        "#14301f",
                    ).mix(col("#2a4a30"), 0.4f * n).scale(0.7f + 0.3f * (1f - (y - top) / 6f).coerceAtLeast(0f)),
                    2f,
                    if (y == top) '▄' else NONE,
                )
            }
        }
        // Water, with the near banks left dark.
        for (y in WATER until PROWS) {
            for (x in 0 until PCOLS) {
                val bank = (x < 24 && y > WATER + 3 - x / 8) || (x > 168 && y > WATER + 3 - (PCOLS - x) / 8)
                if (bank) {
                    val n = lat.at(x * 0.5f, y * 0.6f)
                    base.put(x, y, col("#06100e").mix(col("#14281c"), n * 0.6f), 2f, if (n > 0.7f) '^' else NONE)
                } else {
                    base.put(x, y, water, 2f)
                    isWater[y * PCOLS + x] = true
                }
            }
        }
        // Pines on the banks.
        for (cx in listOf(5, 14, 24, 172, 181, 190)) {
            val h = 10 + (cx * 7) % 6
            for (y in 0 until h) {
                val half = 1 + y / 2
                for (x in cx - half..cx + half) {
                    base.put(
                        x,
                        PROWS - 4 - h + y + 2,
                        col("#05120c").mix(
                            col("#0e2a1c"),
                            0.3f * (y % 3) / 2f,
                        ),
                        2f,
                    )
                }
            }
        }
    }

    private fun buildCastle(rng: com.jantursky.kascii.core.Rng) {
        val wallY = 28
        val ground = WATER - 2
        // Curtain wall with crenellations and a stone course pattern.
        for (x in 54..138) {
            wallTop[x] = wallY
            for (y in wallY..ground) {
                val course = (y + (if ((x / 6) % 2 == 0) 0 else 1)) % 2 == 0
                val n = lat.at(x * 0.6f, y * 0.9f)
                base.put(
                    x,
                    y,
                    stone.scale((if (course) 0.62f else 0.5f) + 0.12f * n).mix(
                        col("#2a3a6a"),
                        0.3f * (y - wallY) / 8f,
                    ),
                    2f,
                    if (!course && (x % 6 == 0)) '│' else NONE,
                )
            }
            if (x % 4 < 2) base.put(x, wallY - 1, stone.scale(0.7f), 2f, '▄')
        }
        // The gatehouse: an arch with a glowing portcullis and a bridge plank.
        for (y in 31..ground) {
            val half = 4 - (if (y < 33) (33 - y) else 0)
            for (x in CASTLE_X - half..CASTLE_X + half) {
                base.put(
                    x,
                    y,
                    if ((x + y) % 2 ==
                        0
                    ) {
                        col("#ffb050")
                    } else {
                        col("#d88a30")
                    },
                    2f,
                    if (x % 2 == 0) '│' else NONE,
                )
            }
        }
        for (x in CASTLE_X - 6..CASTLE_X + 6) base.put(x, 30, stone.scale(0.45f), 2f, '▄')
        // Towers: each a stone shaft, a crenellated gallery and a conical roof of tiles.
        val towers =
            listOf(
                Triple(60, 6, 17),
                Triple(132, 6, 17),
                Triple(76, 5, 21),
                Triple(116, 5, 21),
            )
        for ((cx, hw, top) in towers) {
            tower(cx, hw, top, ground, if (cx % 2 == 0) roofBlue else roofRed)
            flagPoles += Triple(cx, top - hw - 5, cx % 3)
        }
        // The keep: a broad block, a stepped crown and a central spire.
        for (y in 10..ground) {
            val half = if (y < 12) 11 else 13
            for (x in CASTLE_X - half..CASTLE_X + half) {
                val course = (y + (if ((x / 7) % 2 == 0) 0 else 1)) % 2 == 0
                val side = (x - CASTLE_X) / half.toFloat()
                val n = lat.at(x * 0.5f, y * 0.8f + 7f)
                base.put(
                    x,
                    y,
                    stone.scale((if (course) 0.7f else 0.56f) * (0.85f + 0.15f * (0.5f - side * 0.5f)) + 0.1f * n).mix(
                        col("#2a3a6a"),
                        0.25f * clamp01((y - 10f) / 18f),
                    ),
                    2f,
                )
            }
        }
        for (x in CASTLE_X - 14..CASTLE_X + 14) if (x % 4 < 2) base.put(x, 11, stone.scale(0.75f), 2f, '▄')
        for (x in CASTLE_X - 12..CASTLE_X + 12) base.put(x, 12, stone.scale(0.4f), 2f, '▀')
        for (y in 3..9) {
            val half = 3 + (9 - y).coerceAtMost(2)
            for (x in CASTLE_X - half..CASTLE_X + half) {
                base.put(
                    x,
                    y + 1,
                    stone.scale(0.62f + 0.1f * ((x + y) % 2)),
                    2f,
                )
            }
        }
        for (y in 0..5) {
            val half = (y + 1) * 1.1f
            for (x in (CASTLE_X - half).toInt()..(CASTLE_X + half).toInt()) {
                val a = (x - CASTLE_X) / max(1f, half)
                base.put(
                    x,
                    y + 2,
                    roofBlue.scale(0.7f + 0.25f * (0.5f - a * 0.5f)).mix(col("#1a2a5a"), 0.3f),
                    2f,
                    if (x ==
                        (CASTLE_X - half).toInt()
                    ) {
                        '▟'
                    } else if (x == (CASTLE_X + half).toInt()) {
                        '▙'
                    } else {
                        NONE
                    },
                )
            }
        }
        flagPoles += Triple(CASTLE_X, -1, 2)
        // Windows on the keep and the towers: mostly steady, a few that flicker.
        for (row in 0 until 3) {
            for (cl in 0 until 6) {
                val wx = CASTLE_X - 11 + cl * 4 + 1
                val wy = 14 + row * 4
                windows += Window(wx, wy, rng.float(), if (rng.float() < 0.3f) 1 + rng.int(3) else 0)
            }
        }
        for ((cx, _, top) in towers) {
            windows += Window(cx - 1, top + 4, rng.float(), 0)
            windows += Window(cx - 1, top + 9, rng.float(), 1)
        }
    }

    private fun tower(
        cx: Int,
        hw: Int,
        top: Int,
        ground: Int,
        roof: Col,
    ) {
        for (y in top..ground) {
            for (x in cx - hw..cx + hw) {
                val a = (x - cx) / hw.toFloat()
                val course = (y + (if ((x / 3) % 2 == 0) 0 else 1)) % 2 == 0
                base.put(
                    x,
                    y,
                    stone.scale(((if (course) 0.66f else 0.52f)) * (0.75f + 0.3f * (0.5f - a * 0.5f))).mix(
                        col("#2a3a6a"),
                        0.3f * clamp01((y - top) / 16f),
                    ),
                    2f,
                )
            }
        }
        for (x in cx - hw - 1..cx + hw + 1) {
            base.put(x, top - 1, stone.scale(0.75f), 2f, if ((x - cx) % 2 == 0) '▄' else '▀')
            base.put(x, top, stone.scale(0.35f), 2f, '▀')
        }
        val rh = hw + 6
        for (r in 0 until rh) {
            val half = (r + 1) * (hw + 1f) / rh
            for (x in (cx - half).toInt()..(cx + half).toInt()) {
                val a = (x - cx) / max(1f, half)
                val tile = (x + r) % 3 == 0
                base.put(
                    x,
                    top - 2 - rh + r + 1,
                    roof.scale((if (tile) 0.75f else 0.95f) * (0.7f + 0.3f * (0.5f - a * 0.5f))),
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
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        frame.copyFrom(base)
        stars.draw(frame, u, 0.8f) { y -> 1f - y / 24f }
        for (s in shells) shell(s, u)
        windows(u)
        torches(u)
        flags(u)
        reflect(u)
        boats(u)
        frame.output(grid, palette)
    }

    private fun windows(u: Float) {
        for (w in windows) {
            val on = if (w.rate == 0) true else fract(u * w.rate + w.phase) < 0.7f
            val flick = 0.85f + 0.15f * sin(PTAU * (u * 5f + w.phase * 9f))
            val c = if (on) warm.scale(flick) else col("#2a1a10")
            frame.put(w.x, w.y, c, 2f, if (on) NONE else '▄')
            frame.put(w.x, w.y + 1, c.scale(0.9f), 2f)
            if (on) frame.put(w.x + 1, w.y + 1, c.scale(0.8f), 2f, '▌')
        }
    }

    /** Torches along the curtain wall flicker, each throwing a warm pool of light. */
    private fun torches(u: Float) {
        for ((k, x) in (58..134 step 8).withIndex()) {
            if (abs(x - CASTLE_X) < 8) continue
            val flick = 0.75f + 0.25f * sin(PTAU * (u * 9f + k * 0.37f)) + 0.1f * sin(PTAU * (u * 17f + k))
            frame.dot(x.toFloat(), 29f, col("#4a2a1a"), 2f, '│')
            frame.dot(x.toFloat(), 28f - 0.6f * flick, col("#ffd070").scale(flick), 2f, if (flick > 0.9f) '^' else '^')
            frame.glow(x + 0.5f, 28.5f, 4f, warm, 0.28f * flick)
        }
    }

    /** Pennants on the tower tips and the keep, streaming in a wind that gusts. */
    private fun flags(u: Float) {
        for ((k, p) in flagPoles.withIndex()) {
            val px = p.first
            val py = p.second
            val colors = listOf(col("#ff3a4a"), col("#ffc040"), col("#40a0ff"))
            val c = colors[p.third]
            for (y in py..py + 2) frame.put(px, y, col("#c0c0d0"), 2f, '│')
            for (i in 1..7) {
                val wave = 0.9f * sin(PTAU * (u * 4f - i * 0.15f) + k) * (i / 7f)
                frame.dot(
                    px + i.toFloat(),
                    py + 0.5f + wave + i * 0.08f,
                    c.scale(1f - 0.1f * i / 7f),
                    2f,
                    if (i % 2 ==
                        0
                    ) {
                        '▀'
                    } else {
                        '▄'
                    },
                )
            }
        }
    }

    /** Draws one shell: its rising trail, then the burst with falling sparks, glowing on the sky and the castle. */
    private fun shell(
        s: Shell,
        u: Float,
    ) {
        val cyc = fract(u * s.rate - s.start)
        val launch = 0.14f
        val dur = if (s.kind == 1) 0.62f else 0.5f
        val color = shades[s.color]
        if (cyc < launch) {
            val q = cyc / launch
            val e = 1f - (1f - q) * (1f - q)
            val x = s.x + 3f * q
            val y = (WATER - 3f) + (s.burstY - (WATER - 3f)) * e
            frame.dot(x, y, Col(1f, 0.95f, 0.8f), 2f, '●')
            frame.glow(x + 0.5f, y + 0.5f, 3f, warm, 0.45f)
            for (k in 1..7) {
                val qe = max(0f, q - k * 0.03f)
                val ee = 1f - (1f - qe) * (1f - qe)
                val tx = s.x + 3f * qe + 0.7f * sin(PTAU * (cyc * 30f + k))
                val ty = (WATER - 3f) + (s.burstY - (WATER - 3f)) * ee
                frame.dot(tx, ty, warm.scale(1f - k / 8f), 1f, if (k < 3) '•' else '·')
            }
            return
        }
        val tau = (cyc - launch) / dur
        if (tau > 1f) return
        val cx = s.x + 3f
        val cy = s.burstY
        val fade = (1f - tau).pow(1.3f)
        // A flash of light at the moment of the burst, then a lingering glow.
        val bloom = if (tau < 0.08f) 1f - tau / 0.08f else 0f
        frame.glow(cx, cy, 12f + 8f * s.size, color, 0.32f * fade + 0.4f * bloom)
        frame.glow(cx, cy, 6f, Col(1f, 1f, 1f), 0.7f * bloom)
        val count =
            when (s.kind) {
                0 -> 90
                1 -> 110
                2 -> 64
                3 -> 100
                else -> 70
            }
        val radius = (if (s.kind == 1) 15f else 19f) * s.size
        val ease = 1f - (1f - min(1f, tau * 1.6f)).pow(2.2f)
        for (p in 0 until count) {
            var a = PTAU * p / count
            var rr = radius * (0.55f + 0.45f * ((p * 37) % 11) / 10f)
            var tint = color
            when (s.kind) {
                2 -> {
                    rr = radius * 0.9f
                }

                3 -> {
                    if (p % 2 == 0) {
                        rr *= 0.55f
                        tint = shades[(s.color + 3) % shades.size]
                    }
                }

                4 -> {
                    val tt = PTAU * p / count
                    val hx = 16f * sin(tt).pow(3)
                    val hy = 13f * cos(tt) - 5f * cos(2f * tt) - 2f * cos(3f * tt) - cos(4f * tt)
                    a = kotlin.math.atan2(-hy, hx)
                    rr = radius * 0.058f * kotlin.math.sqrt(hx * hx + hy * hy)
                }
            }
            val trailSteps = if (s.kind == 1) 5 else 3
            for (tr in 0..trailSteps) {
                val tt = max(0f, tau - tr * 0.022f)
                val e2 = 1f - (1f - min(1f, tt * 1.6f)).pow(2.2f)
                val sag = (if (s.kind == 1) 22f else 9f) * tt * tt
                val x = cx + cos(a) * rr * e2
                val y = cy + sin(a) * rr * e2 / ROW_U + sag
                val bright = fade * (1f - tr / (trailSteps + 1f))
                val twinkle = if (s.kind == 3 || s.kind == 1) 0.6f + 0.4f * sin(PTAU * (p * 0.37f + cyc * 40f)) else 1f
                val v = bright * twinkle
                if (v < 0.1f) continue
                val c =
                    tint
                        .mix(
                            if (s.kind ==
                                1
                            ) {
                                col("#ffd060")
                            } else {
                                Col(1f, 1f, 1f)
                            },
                            0.5f * (1f - tau),
                        ).scale(0.5f + 0.5f * v)
                frame.dot(
                    x,
                    y,
                    c,
                    min(1f, 0.6f + v),
                    if (tr ==
                        0
                    ) {
                        (if (v > 0.4f) '●' else '•')
                    } else if (v > 0.4f) {
                        '•'
                    } else {
                        '·'
                    },
                )
            }
        }
        // A crackle of white sparks after the main burst of the ring shell.
        if (s.kind == 2 && tau > 0.3f) {
            for (p in 0 until 14) {
                val sp = fract(tau * 6f + p * 0.37f)
                if (sp < 0.5f) {
                    val x = cx + ((p * 53) % 17 - 8) * 1.6f * ease
                    val y = cy + ((p * 29) % 13 - 6) * 0.9f * ease + 5f * tau
                    frame.dot(x, y, Col(1f, 1f, 0.9f), 1f, '*')
                }
            }
        }
    }

    /**
     * Mirrors the castle, sky and bursts into the lake: rows above the shore are sampled at a steep scale, shifted
     * sideways by a moving ripple, dimmed and mixed with the water color.
     */
    private fun reflect(u: Float) {
        for (y in WATER until PROWS) {
            val srcY = max(0, (WATER - 1 - (y - WATER) * 2.3f).toInt())
            val depth = (y - WATER) / (PROWS - WATER).toFloat()
            for (x in 0 until PCOLS) {
                val i = y * PCOLS + x
                if (!isWater[i]) continue
                val off = (1.6f * sin(PTAU * (u * 3f + y * 0.9f + x * 0.04f))).roundToInt()
                val sx = (x + off).coerceIn(0, PCOLS - 1)
                val si = srcY * PCOLS + sx
                val k = 0.45f * (1f - 0.5f * depth)
                val sc = frame.cov[si]
                if (sc < 0.15f) {
                    frame.put(
                        x,
                        y,
                        water.mix(col("#1a3a7a"), 0.2f * sin(PTAU * (u * 2f + x * 0.1f + y)).let { it * it }),
                        2f,
                    )
                    continue
                }
                val rr = water.r * (1f - k) + frame.r[si] * k * 0.8f
                val gg = water.g * (1f - k) + frame.g[si] * k
                val bb = water.b * (1f - k) + frame.b[si] * k * 1.15f
                frame.put(x, y, Col(rr, gg, bb), min(1.35f, 0.25f + sc * 0.7f))
            }
        }
        // Sparkling ripple lines on the surface.
        for (y in WATER + 1 until PROWS step 2) {
            for (x in 0 until PCOLS) {
                if (!isWater[y * PCOLS + x]) continue
                val w = sin(PTAU * (x * 0.07f + y * 0.37f - u * (2 + y % 3)))
                if (w > 0.93f) frame.put(x, y, col("#7a9ad8"), 1f, '─')
            }
        }
    }

    /** Two small boats with lanterns, bobbing on the lake with their light trailing in the water. */
    private fun boats(u: Float) {
        for ((k, bx) in listOf(52f, 148f).withIndex()) {
            val bob = 0.4f * sin(PTAU * (u * 2f + k * 0.4f))
            val x = bx + 3f * sin(PTAU * (u + k * 0.3f))
            val y = 43f + k + bob
            for (d in -4..4) frame.dot(x + d, y, col("#2a1a14"), 2f, if (abs(d) >= 4) '▀' else '▄')
            frame.dot(x, y - 2f, col("#2a1a14"), 2f, '│')
            val flick = 0.85f + 0.15f * sin(PTAU * (u * 7f + k))
            frame.dot(x, y - 3f, warm.scale(flick), 2f, '●')
            frame.glow(x + 0.5f, y - 2.5f, 6f, warm, 0.5f * flick)
            for (r in 1..3) frame.dot(x + 0.6f * sin(PTAU * (u * 3f + r)), y + r, warm.scale(0.5f * flick / r), 1f, '│')
        }
    }
}

/**
 * A castle with fireworks. Eight shells rise from behind a hill and burst over a floodlit castle as peonies, willows,
 * rings, two-color globes and hearts, each lighting the sky and the stone walls while sparks fall and twinkle, torches
 * flicker along the curtain wall, pennants stream from the towers and the whole scene mirrors into a rippling lake
 * where two lantern boats drift. The seed sets where the shells burst and their colors.
 */
public fun castleFireworksPiece(seed: Int = 0): AsciiPiece {
    val scene = Fireworks(seed)
    return asciiPiece(
        name = "castle with fireworks",
        ground = Rgb.fromHex("#02030c"),
        category = "scenes",
        cols = PCOLS,
        rows = PROWS,
        fps = 15,
        still = 3.5f,
        loop = LOOP,
        note = "fireworks bursting over a lit castle and mirrored in a lake, 20 s loop",
    ) { time, grid -> scene.draw(loopTime(time, LOOP), grid) }
}

/**
 * Fireworks bursting over a floodlit castle, mirrored in a lake with lantern boats.
 *
 * @param seed sets where the shells burst and their colors.
 */
@Composable
public fun AsciiCastleFireworks(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "Fireworks bursting over a floodlit castle, mirrored in a lake",
) {
    val piece = remember(seed) { castleFireworksPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
