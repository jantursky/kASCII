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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val LOOP = 16f
private const val STREET = 41
private const val BEAM = 30
private const val FAR_BEAM = 20

/** A tower of the skyline: [layer] 0 is far and dim, 2 is near and bright. */
private class Tower(
    val x: Int,
    val w: Int,
    val top: Int,
    val layer: Int,
    val tint: Float,
)

/** A window that blinks: lit while its loop phase is below [duty], [rate] whole times per loop. */
private class Blinker(
    val x: Int,
    val y: Int,
    val w: Int,
    val rate: Int,
    val phase: Float,
    val duty: Float,
    val warm: Boolean,
)

private class Car(
    val x: Float,
    val lane: Int,
    val speed: Int,
    val tint: Col,
)

private class MonorailCity(
    seed: Int,
) {
    private val lat = PLattice(seed, 901)
    private val base = PFrame()
    private val frame = PFrame()
    private val palette: PPalette
    private val stars = PStars(seed, 903, 70, 14)
    private val skyTop = col("#05061a")
    private val skyMid = col("#1c1040")
    private val skyLow = col("#7a2a6a")
    private val steel = col("#2a3260")
    private val concrete = col("#7a8098")
    private val windowWarm = col("#ffc860")
    private val windowCool = col("#78e0ff")
    private val magenta = col("#ff3aa8")
    private val cyan = col("#30e8ff")
    private val red = col("#ff3a3a")
    private val trainBody = col("#d8e0f0")
    private val towers = ArrayList<Tower>()
    private val blinkers = ArrayList<Blinker>()
    private val cars = ArrayList<Car>()
    private val signs = ArrayList<Triple<Int, Int, String>>()
    private val masts = ArrayList<Pair<Int, Int>>()

    init {
        val rng = prng(seed, 905)
        for (layer in 0..2) {
            var x = -rng.int(3, 10)
            while (x < PCOLS) {
                val w = 8 + layer * 3 + rng.int(8)
                val top =
                    when (layer) {
                        0 -> 21 + rng.int(8)
                        1 -> 15 + rng.int(10)
                        else -> 10 + rng.int(14)
                    }
                towers += Tower(x, w, top, layer, rng.float())
                if (layer > 0 && w > 10 && rng.float() < 0.5f) masts += Pair(x + w / 2, top)
                x += w + (if (layer == 2) 2 + rng.int(8) else rng.int(0, 4))
            }
        }
        for (k in 0 until 12) {
            val c = if (k % 2 == 0) magenta else cyan
            cars += Car(rng.float() * (PCOLS + 20), if (k < 6) 0 else 1, 1 + k % 2, c)
        }
        buildSky()
        buildCity(rng)
        palette =
            PPalette(
                ramp(12, skyTop, skyMid, skyLow, col("#e0508a")) +
                    ramp(10, col("#04040e"), steel.scale(0.55f), steel, col("#6a78c0")) +
                    ramp(8, col("#08081a"), concrete.scale(0.5f), concrete, col("#d0d8f0")) +
                    tones(windowWarm, 8) +
                    tones(windowCool, 7) +
                    tones(magenta, 8) +
                    tones(cyan, 8) +
                    tones(red, 6) +
                    tones(trainBody, 8) +
                    tones(col("#5a2a8a"), 5) +
                    listOf(Col(1f, 1f, 1f), col("#02020a")),
            )
    }

    private fun buildSky() {
        for (y in 0 until PROWS) {
            val h = y / 38f
            val c = if (h < 0.5f) skyTop.mix(skyMid, h / 0.5f) else skyMid.mix(skyLow, clamp01((h - 0.5f) / 0.5f))
            for (x in 0 until PCOLS) {
                val i = y * PCOLS + x
                base.r[i] = c.r
                base.g[i] = c.g
                base.b[i] = c.b
                base.cov[i] = 0.2f + 1.2f * h
            }
        }
        base.glow(96f, 36f, 90f, col("#e0508a"), 0.5f)
        base.ellipse(158f, 8f, 5f, 2.3f) { a, b ->
            col("#f4f0d8").mix(col("#b8c0e0"), clamp01(0.5f + 0.3f * a - 0.1f * b))
        }
        base.glow(158f, 8f, 16f, col("#9aa8e0"), 0.4f)
    }

    private fun buildCity(rng: com.jantursky.kascii.core.Rng) {
        for (t in towers) {
            val bright = 0.35f + 0.3f * t.layer
            for (y in t.top until STREET) {
                for (x in max(0, t.x)..min(PCOLS - 1, t.x + t.w - 1)) {
                    val side = (x - t.x) / max(1f, t.w - 1f)
                    val n = lat.at(x * 0.5f, y * 0.35f + t.layer * 10f)
                    val glowUp = clamp01((y - 20f) / 22f)
                    var c = steel.scale(bright * (0.55f + 0.25f * side + 0.15f * n))
                    c = c.mix(col("#a03a8a"), 0.25f * glowUp * (1f - 0.2f * t.layer))
                    base.put(x, y, c, 2f, if (y == t.top) '▀' else NONE)
                }
            }
            // Rooftop steps and a few ledge lines.
            if (t.layer > 0) {
                for (x in t.x + 1..t.x + t.w - 2) base.put(x, t.top - 1, steel.scale(bright * 0.7f), 2f, '▄')
                for (y in t.top + 3 until STREET step 6) {
                    for (x in max(
                        0,
                        t.x,
                    )..min(PCOLS - 1, t.x + t.w - 1)) {
                        base.put(x, y, steel.scale(bright * 0.45f), 2f, '▄')
                    }
                }
            }
            // Windows: most are steady, some blink during the loop.
            var wy = t.top + 2
            while (wy < STREET - 2) {
                var wx = t.x + 1
                while (wx + 1 < t.x + t.w - 1) {
                    val r = rng.float()
                    val warm = rng.float() < 0.7f
                    val col = if (warm) windowWarm else windowCool
                    val ww = if (t.layer == 2) 2 else 1
                    if (wx in 0 until PCOLS) {
                        when {
                            r < 0.1f + 0.06f * t.layer -> {
                                blinkers +=
                                    Blinker(wx, wy, ww, 1 + rng.int(3), rng.float(), 0.35f + rng.float() * 0.4f, warm)
                            }

                            r < 0.38f -> {
                                val k = 0.35f + 0.18f * t.layer + 0.2f * rng.float()
                                for (dx in 0 until ww) base.put(wx + dx, wy, col.scale(k), 2f, '▄')
                            }
                        }
                    }
                    wx += ww + (if (t.layer == 2) 2 else 2)
                }
                wy += 2
            }
        }
        for ((mx, my) in masts) for (y in my - 5 until my) base.put(mx, y, steel.scale(0.7f), 2f, '│')
        // Neon signs on the near towers.
        val words = listOf("HOTEL", "NOODLE", "ARCADE", "BAR", "TAXI", "SKY", "RAMEN")
        var k = 0
        for (t in towers) {
            if (t.layer != 2 || t.w < 12 || k >= 7) continue
            val word = words[k % words.size]
            signs += Triple(t.x + (t.w - word.length) / 2, t.top + 5 + (k % 3) * 3, word)
            k++
        }
        // Street, curbs and lane marks.
        for (y in STREET until PROWS) {
            for (x in 0 until PCOLS) {
                val n = lat.at(x * 0.3f, y * 0.7f + 50f)
                val wet = col("#0c0c24").mix(col("#4a2a6a"), 0.3f * n)
                base.put(x, y, wet.scale(1f - (y - STREET) * 0.04f), 2f)
            }
        }
        for (x in 0 until PCOLS step 8) for (d in 0..3) base.put(x + d, 45, col("#9aa0c0").scale(0.7f), 2f, '─')
        for (x in 0 until PCOLS) base.put(x, STREET, concrete.scale(0.55f), 2f, '▀')
        // Pylons under the near monorail track, with a deck beam across them.
        for (x in 6 until PCOLS step 38) {
            for (y in BEAM + 2 until STREET) {
                base.put(x, y, concrete.scale(0.55f), 2f, '█')
                base.put(x + 1, y, concrete.scale(0.35f), 2f, '█')
                base.put(x + 2, y, concrete.scale(0.45f), 2f, '█')
            }
            for (d in -2..4) base.put(x + d, BEAM + 2, concrete.scale(0.7f), 2f, '▀')
        }
        // The track beams: the near one is wide and lit from below, the far one thin.
        for (x in 0 until PCOLS) {
            base.put(x, BEAM, concrete.scale(0.85f), 2f, '▀')
            base.put(x, BEAM + 1, concrete.scale(0.5f), 2f)
            base.put(x, FAR_BEAM, concrete.scale(0.5f), 2f, '▀')
            base.put(x, FAR_BEAM + 1, concrete.scale(0.3f), 2f, '▄')
        }
        for (x in 14 until PCOLS step 44) {
            for (y in FAR_BEAM + 2 until FAR_BEAM + 14) {
                base.put(
                    x,
                    y,
                    concrete.scale(0.3f),
                    2f,
                    '│',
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
        stars.draw(frame, u, 0.9f) { y -> 1f - y / 14f }
        blimp(u)
        blink(u)
        signs(u)
        masts(u)
        smog(u)
        train(u, false)
        train(u, true)
        beamLights(u)
        traffic(u)
        frame.output(grid, palette)
    }

    private fun blink(u: Float) {
        for (b in blinkers) {
            val on = fract(u * b.rate + b.phase) < b.duty
            if (!on) continue
            val c = if (b.warm) windowWarm else windowCool
            for (dx in 0 until b.w) frame.put(b.x + dx, b.y, c.scale(0.9f), 2f, '▄')
        }
    }

    /** Neon signs that pulse and flicker, throwing a colored glow on the tower face. */
    private fun signs(u: Float) {
        for ((k, s) in signs.withIndex()) {
            val c = if (k % 2 == 0) magenta else cyan
            val pulse = 0.75f + 0.25f * sin(PTAU * (u * (1 + k % 2) + k * 0.27f))
            val dead = fract(u * 3f + k * 0.37f) < 0.04f
            val glowK = if (dead) 0.1f else pulse
            frame.glow(s.first + s.third.length / 2f, s.second.toFloat(), 8f, c, 0.3f * glowK)
            for (i in s.third.indices) frame.put(s.first + i, s.second, c.scale(glowK), 1f, s.third[i])
            for (i in -1..s.third.length) {
                frame.put(s.first + i, s.second - 1, c.scale(0.6f * glowK), 1f, '─')
                frame.put(s.first + i, s.second + 1, c.scale(0.6f * glowK), 1f, '─')
            }
        }
    }

    /** Red aircraft lights blinking at the tops of the masts. */
    private fun masts(u: Float) {
        for ((k, m) in masts.withIndex()) {
            val on = fract(u * 2f + k * 0.21f) < 0.35f
            if (on) {
                frame.dot(m.first.toFloat(), (m.second - 6).toFloat(), red, 2f, '●')
                frame.glow(m.first + 0.5f, m.second - 5.5f, 4f, red, 0.5f)
            } else {
                frame.dot(m.first.toFloat(), (m.second - 6).toFloat(), red.scale(0.4f), 1f, '·')
            }
        }
    }

    /** An advertising blimp hovering above the towers with a scrolling lit message. */
    private fun blimp(u: Float) {
        val cx = 56f + 9f * sin(PTAU * u)
        val cy = 6f + 0.8f * sin(PTAU * u * 2f)
        frame.ellipse(cx, cy, 20f, 3.2f) { a, b -> col("#8a90b8").scale(0.65f + 0.3f * (1f - b) - 0.15f * a * a) }
        frame.put((cx + 19f).toInt(), (cy - 2f).toInt(), steel, 2f, '▀')
        for (d in 0..3) {
            frame.dot(cx - 20f - d, cy - 1f + d * 0.3f, col("#6a70a0"), 2f, '▄')
            frame.dot(cx - 20f - d, cy + 1f - d * 0.3f, col("#6a70a0"), 2f, '▀')
        }
        val msg = "  SKYLINE   LIVE   TONIGHT  "
        val off = (u * msg.length).toInt()
        for (i in -14..14) {
            val ch = msg[((i + off + 100 * msg.length) % msg.length)]
            if (ch != ' ') frame.put((cx + i).toInt(), cy.toInt(), magenta, 1f, ch)
        }
        frame.dot(cx, cy + 3.4f, col("#4a4a70"), 2f, '▀')
        frame.glow(cx, cy + 4f, 8f, magenta, 0.15f)
    }

    /** A low drifting smog layer in the street canyon that scrolls one span a loop. */
    private fun smog(u: Float) {
        for (y in 30 until STREET) {
            for (x in 0 until PCOLS) {
                val n = lat.at(((x + u * 96f) * 16f / 96f) * 0.5f, y * 0.4f)
                val d = smooth(0.55f, 0.9f, n) * 0.3f
                if (d > 0.04f) frame.haze(y * PCOLS + x, col("#8a3a8a"), d)
            }
        }
    }

    /**
     * A monorail train crossing once per loop: the near one runs left to right on the wide beam, the far one is
     * smaller and runs right to left. Lit windows, a bright nose and a glow on the beam below.
     */
    private fun train(
        u: Float,
        far: Boolean,
    ) {
        val cars = if (far) 4 else 5
        val carW = if (far) 9 else 15
        val len = cars * (carW + 1)
        val span = PCOLS + len + 6f
        val head = if (far) PCOLS + 3f - u * span else -3f + u * span - 0f
        val dir = if (far) -1 else 1
        val beam = if (far) FAR_BEAM else BEAM
        val h = if (far) 3 else 5
        val dim = if (far) 0.6f else 1f
        val x0 = head - dir * len
        for (c in 0 until cars) {
            val left = (if (dir > 0) x0 + c * (carW + 1) else x0 - (c + 1) * (carW + 1) + 1).toInt()
            for (x in left until left + carW) {
                if (x < 0 || x >= PCOLS) continue
                val xr = (x - left).toFloat() / (carW - 1)
                for (j in 0 until h) {
                    val y = beam - h + j
                    var cc = trainBody.scale(dim * (0.55f + 0.4f * (1f - j.toFloat() / h) + 0.05f * sin(xr * 6f)))
                    var glyph = NONE
                    if (j == 0) {
                        glyph = '▄'
                    } else if (j == 1) {
                        // The window band, lit warm with dark frames between the windows.
                        val frameCell = (x - left) % 4 == 3
                        cc =
                            if (frameCell) {
                                trainBody.scale(
                                    0.4f * dim,
                                )
                            } else {
                                windowWarm.mix(windowCool, 0.3f * xr).scale(dim)
                            }
                        glyph = if (frameCell) NONE else '▀'
                    } else if (j == h - 1) {
                        cc = magenta.scale(0.8f * dim)
                        glyph = '▀'
                    }
                    frame.put(x, y, cc, 2f, glyph)
                }
            }
        }
        // The nose: a rounded wedge that points the way of travel, with a headlight.
        val noseX = (if (dir > 0) head else head).toInt()
        for (j in 0 until h) {
            frame.put(
                noseX + dir * (j.coerceAtMost(1)),
                beam - h + j,
                trainBody.scale(0.8f * dim),
                2f,
                if (j ==
                    0
                ) {
                    '▄'
                } else {
                    NONE
                },
            )
        }
        frame.glow(head + dir * 2f, beam - 1f, if (far) 6f else 12f, windowCool, 0.65f * dim)
        frame.dot(head + dir * 1f, beam - 1f, Col(1f, 1f, 1f), 2f, '●')
        // Tail light and a glow thrown on the beam underneath.
        frame.dot(x0, beam - 1f, red, 2f, '●')
        frame.glow(x0, beam - 1f, 4f, red, 0.35f)
        val mid = (head + x0) / 2f
        frame.glow(mid, beam + 2f, len / 2f, windowWarm, 0.12f * dim)
    }

    /** A strip of lights under the beams that chase along the track, wrapping each loop. */
    private fun beamLights(u: Float) {
        for (x in 0 until PCOLS) {
            val chase = fract((x + u * 24f) / 24f)
            val lit = chase < 0.25f
            if (lit) frame.put(x, BEAM + 1, cyan.scale(0.5f + 2f * (0.25f - chase)), 1.5f, '▀')
            val chaseF = fract((x - u * 32f) / 16f)
            if (chaseF < 0.15f) frame.put(x, FAR_BEAM + 1, magenta.scale(0.8f), 1.5f, '▄')
        }
    }

    /** Cars on the wet street with white heads and red tails; each lane streams past once or twice per loop. */
    private fun traffic(u: Float) {
        val span = PCOLS + 12f
        for (c in cars) {
            val raw = c.x + u * span * c.speed
            val dir = if (c.lane == 0) 1 else -1
            val x = if (dir > 0) wrapTo(raw, span) - 6f else span - wrapTo(raw, span) - 6f
            val y = if (c.lane == 0) 43 else 46
            val body = c.tint.scale(0.55f)
            for (d in 0..4) frame.dot(x + d, y.toFloat(), body, 2f, '▄')
            frame.dot(x + 1f, y - 1f, body.scale(0.8f), 2f, '▄')
            frame.dot(x + 2f, y - 1f, body.scale(0.8f), 2f, '▄')
            frame.dot(x + 3f, y - 1f, body.scale(0.8f), 2f, '▄')
            val head = if (dir > 0) x + 5f else x - 1f
            val tail = if (dir > 0) x - 1f else x + 5f
            frame.dot(head, y.toFloat(), Col(1f, 1f, 0.9f), 2f, '●')
            frame.dot(tail, y.toFloat(), red, 2f, '●')
            frame.glow(head + dir * 6f, y.toFloat(), 8f, col("#fff0c0"), 0.28f)
            frame.glow(tail, y.toFloat(), 3f, red, 0.35f)
            // Reflection streak on the wet road.
            if (y < PROWS - 1) {
                frame.light((y + 1) * PCOLS + x.toInt().coerceIn(0, PCOLS - 1), c.tint, 0.35f)
                frame.dot(head, y + 1f, col("#fff0c0").scale(0.5f), 1f, '│')
            }
        }
        // Pedestrian crossing signal blinking over the corner.
        val blink = fract(u * 4f) < 0.5f
        frame.dot(100f, 38f, if (blink) red else col("#30ff90"), 2f, '●')
        frame.glow(100.5f, 38.5f, 3f, if (blink) red else col("#30ff90"), 0.3f)
        for (y in 39..42) frame.put(100, y, steel.scale(0.7f), 2f, '│')
    }
}

/**
 * A monorail city at night. Two trains cross on elevated beams, the near one big and lit and the far one small, a
 * wet street streams with headlights and tail lights below, neon signs pulse on layered towers whose windows blink,
 * masts flash red, a lit blimp hovers over the roofs and smog drifts through the canyon under a magenta glow. The
 * seed sets the skyline, the windows and the traffic.
 */
public fun monorailCityNightPiece(seed: Int = 0): AsciiPiece {
    val scene = MonorailCity(seed)
    return asciiPiece(
        name = "monorail city at night",
        ground = Rgb.fromHex("#03030c"),
        category = "scenes",
        cols = PCOLS,
        rows = PROWS,
        fps = 15,
        still = 3f,
        loop = LOOP,
        note = "monorail trains crossing a neon skyline over a wet street, 16 s loop",
    ) { time, grid -> scene.draw(loopTime(time, LOOP), grid) }
}

/**
 * Monorail trains crossing a neon-lit skyline at night, with traffic and a blimp.
 *
 * @param seed sets the skyline, the windows and the traffic.
 */
@Composable
public fun AsciiMonorailCityNight(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "Monorail trains crossing a neon skyline over a wet street at night",
) {
    val piece = remember(seed) { monorailCityNightPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
