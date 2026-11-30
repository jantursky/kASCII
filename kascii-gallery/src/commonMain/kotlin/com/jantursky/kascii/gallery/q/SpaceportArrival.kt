package com.jantursky.kascii.gallery.q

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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val LOOP = 16f
private const val GROUND = 35
private const val PAD_X = 96f
private const val PAD_Y = 40
private const val PLANET_X = 36f
private const val PLANET_Y = 13f
private const val TOWER_X = 156
private const val DUST = 90

private class Spaceport(
    seed: Int,
) {
    private val lat = QLattice(seed, 801)
    private val base = QFrame()
    private val frame = QFrame()
    private val palette: QPalette
    private val stars = QStars(seed, 803, 130, 28)
    private val hull = col("#c8d0e0")
    private val hullDark = col("#4a5470")
    private val glass = col("#5af0ff")
    private val fire = col("#ffa43a")
    private val signal = col("#ff4a6a")
    private val green = col("#5aff8a")
    private val dustPhase = FloatArray(DUST)
    private val dustSide = FloatArray(DUST)

    init {
        val rng = qrng(seed, 805)
        for (k in 0 until DUST) {
            dustPhase[k] = rng.float()
            dustSide[k] = rng.float() * 2f - 1f
        }
        buildSky()
        buildPlanet()
        buildCity()
        buildGround()
        buildTower()
        buildCargo()
        palette =
            QPalette(
                ramp(10, col("#05031a"), col("#241450"), col("#7a2a78"), col("#f07a5a")) +
                    ramp(8, col("#0a0a1c"), col("#3a3a6a"), col("#8a8ac0")) +
                    ramp(7, col("#2a0a30"), col("#c05a6a"), col("#ffd0a0")) +
                    ramp(7, col("#04080c"), col("#1a2a3c"), col("#4a6a8a")) +
                    ramp(6, col("#101828"), hullDark, hull) +
                    tones(fire, 8) +
                    tones(glass, 6) +
                    tones(signal, 5) +
                    tones(green, 5) +
                    ramp(5, col("#0a0a12"), col("#5a4a3a"), col("#c0a080")) +
                    listOf(Col(1f, 1f, 1f), col("#ffe8b0"), col("#c8d8ff"), col("#7a9ac0")),
            )
    }

    private fun buildSky() {
        for (y in 0 until QROWS) {
            val c =
                col(
                    "#05031a",
                ).mix(
                    col("#241450"),
                    smooth(0f, 18f, y.toFloat()),
                ).mix(col("#7a2a78"), smooth(14f, 30f, y.toFloat()))
                    .mix(
                        col("#f07a5a"),
                        smooth(28f, 36f, y.toFloat()) * 0.8f,
                    )
            for (x in 0 until QCOLS) base.put(x, y, c, 0.15f + 0.6f * smooth(10f, 34f, y.toFloat()))
        }
    }

    /** A large banded planet with a tilted ring that passes behind and in front of it. */
    private fun buildPlanet() {
        base.glow(PLANET_X, PLANET_Y, 24f, col("#8a5aa0"), 0.2f)
        for (k in 0 until 200) {
            val a = QTAU * k / 200f
            if (sin(a) > 0f) continue
            ringPoint(base, a, 0.8f)
        }
        base.ellipse(PLANET_X, PLANET_Y, 15f, 15f / ROW_U) { a, b ->
            val band = sin((b * 7f + 0.4f * lat.at(a * 2f, b * 3f)) * 3f) * 0.5f + 0.5f
            val lit = clamp01(0.55f - a * 0.55f - b * 0.15f)
            val c = col("#8a3a5a").mix(col("#e0a070"), band * 0.7f).mix(col("#c0e0ff"), clamp01(0.3f - b) * 0.15f)
            c.scale(0.25f + 0.85f * lit)
        }
        for (k in 0 until 200) {
            val a = QTAU * k / 200f
            if (sin(a) <= 0f) continue
            ringPoint(base, a, 1f)
        }
        // Two small moons.
        base.ellipse(84f, 6f, 2.2f, 1f) { a, _ -> col("#c8d8ff").scale(0.9f - 0.3f * a) }
        base.ellipse(120f, 11f, 1.5f, 0.7f) { a, _ -> col("#ffd8b0").scale(0.9f - 0.3f * a) }
    }

    private fun ringPoint(
        f: QFrame,
        a: Float,
        k: Float,
    ) {
        for (rr in listOf(21f, 24f, 27f)) {
            val x = PLANET_X + cos(a) * rr * 1.25f
            val y = PLANET_Y + sin(a) * rr * 0.12f - cos(a) * 1.8f
            f.dot(x, y, col("#e0b090").mix(col("#6a3a5a"), (rr - 21f) / 12f).scale(k), 1f, if (rr > 23f) '·' else '─')
        }
    }

    /** Domes and spires of the city beyond the field, windows lit, hazed into the dusk. */
    private fun buildCity() {
        val rng = qrng(0, 807)
        var x = 0
        while (x < QCOLS) {
            val w = 5 + rng.int(9)
            val h = 3 + rng.int(7)
            val dome = rng.float() < 0.3f
            val c = col("#2a1a4a").mix(col("#6a3a7a"), 0.2f + 0.4f * rng.float())
            if (dome) {
                base.ellipse(x + w / 2f, GROUND - 1f, w / 2f, h.toFloat()) { a, b ->
                    c.mix(
                        col("#c05a6a"),
                        clamp01(0.3f - b * 0.3f - a * 0.2f),
                    )
                }
            } else {
                base.rect(x, GROUND - h, x + w, GROUND) { _, v -> c.mix(col("#a04a7a"), v * 0.4f) }
                if (rng.float() <
                    0.4f
                ) {
                    base.rect(x + w / 2, GROUND - h - 3, x + w / 2, GROUND - h) { _, _ -> c.scale(0.8f) }
                }
            }
            for (wy in GROUND - h + 1 until GROUND step 2) {
                for (wx in x + 1 until x + w step 2) {
                    if (rng.float() < 0.35f) base.put(wx, wy, col("#ffd8a0").scale(0.8f), 1f, '·')
                }
            }
            x += w + rng.int(3)
        }
        for (y in GROUND - 9 until GROUND + 1) {
            for (xx in 0 until QCOLS) {
                base.haze(
                    y * QCOLS + xx,
                    col("#d0607a"),
                    0.25f * smooth((GROUND - 9).toFloat(), GROUND.toFloat(), y.toFloat()),
                )
            }
        }
    }

    private fun buildGround() {
        for (y in GROUND + 1 until QROWS) {
            val d = (y - GROUND) / (QROWS - GROUND).toFloat()
            for (x in 0 until QCOLS) {
                val plate = ((x / 8) + (y / 2)) % 2 == 0
                val c = col("#1a2a3c").mix(col("#04080c"), d * 0.8f).scale(if (plate) 1f else 0.85f)
                base.put(
                    x,
                    y,
                    c.mix(col("#4a6a8a"), 0.1f * lat.at(x * 0.5f, y * 0.9f)),
                    2f,
                    if (x % 8 ==
                        0
                    ) {
                        '│'
                    } else {
                        NONE
                    },
                )
            }
        }
        base.rect(0, GROUND, QCOLS - 1, GROUND, 2f) { _, _ -> col("#4a6a8a") }
        // The pad: a wide flat ring with a painted mark.
        base.ellipse(PAD_X, PAD_Y.toFloat(), 38f, 5f) { a, b ->
            col("#2a3a52")
                .mix(
                    col("#4a6a8a"),
                    clamp01(0.4f - b * 0.5f),
                ).scale(0.9f - 0.25f * a * a)
        }
        base.ellipse(PAD_X, PAD_Y.toFloat(), 26f, 3.4f) { a, b ->
            col("#0a1020").mix(
                col("#1a2a3c"),
                clamp01(b * 0.4f + 0.4f),
            )
        }
        base.text(PAD_X.toInt() - 2, PAD_Y, "[ 7 ]", col("#ffe8b0"))
    }

    private fun buildTower() {
        base.rect(TOWER_X - 1, 14, TOWER_X + 1, GROUND, 2f) { _, v -> hullDark.mix(hull, v * 0.2f) }
        base.ellipse(TOWER_X + 0.5f, 12f, 10f, 3f) { a, b ->
            hull.scale(0.55f - 0.2f * a).mix(
                hullDark,
                clamp01(b * 0.5f + 0.4f),
            )
        }
        base.rect(TOWER_X - 8, 11, TOWER_X + 9, 12, 2f) { _, _ -> col("#1a2a3c") }
        for (k in 0 until 7) base.put(TOWER_X - 7 + k * 2 + 1, 12, col("#ffd8a0"), 2f)
        base.rect(TOWER_X, 4, TOWER_X, 9, 2f) { _, _ -> hullDark }
        base.rect(TOWER_X - 3, GROUND - 3, TOWER_X + 4, GROUND, 2f) { _, v -> hullDark.scale(0.8f + 0.3f * v) }
        base.put(TOWER_X, GROUND - 1, col("#ffd8a0"), 2f)
    }

    /** A freighter parked on the right pad and a stack of crates by the crane. */
    private fun buildCargo() {
        val cx = 148f
        base.ellipse(cx, 37f, 12f, 2.6f) { a, _ -> col("#a0aac0").scale(0.8f - 0.3f * a) }
        base.rect(138, 35, 158, 38, 2f) { _, v -> hull.scale(0.55f + 0.2f * v) }
        base.rect(140, 36, 156, 36, 2f) { _, _ -> col("#ff9a4a") }
        base.rect(149, 31, 156, 36, 2f) { _, v -> hull.scale(0.7f - 0.2f * v) }
        base.rect(155, 33, 157, 34, 2f) { _, _ -> glass.scale(0.7f) }
        for (k in 0 until 3) {
            base.rect(12 + k * 9, 36 - k % 2 * 3, 19 + k * 9, 39 - k % 2 * 3, 2f) { _, v ->
                listOf(col("#c05a3a"), col("#3a8a7a"), col("#c0a03a"))[k].scale(0.55f + 0.4f * v)
            }
        }
        for (y in 27..38) base.put(8, y, hullDark, 2f)
        base.rect(8, 27, 34, 27, 2f) { _, _ -> hullDark }
    }

    fun draw(
        t: Float,
        grid: Grid,
    ) {
        val u = t / LOOP
        frame.copyFrom(base)
        stars.draw(frame, u, 1f) { y -> 1f - y / 30f }
        traffic(u)
        beacon(u)
        crane(u)
        padLights(u)
        // The arriving ship: down onto the pad over the first 40% of the loop, away again over the last 38%.
        val s = clamp01((u - 0.02f) / 0.4f)
        val e = clamp01((u - 0.62f) / 0.36f)
        val h = if (u < 0.5f) (1f - s) * (1f - s) else e * e
        val shipY = PAD_Y - 3f - h * 46f
        val thrust = if (u < 0.5f) 1f - smooth(0.3f, 0.42f, u) else smooth(0.62f, 0.7f, u)
        dust(u, shipY, thrust * (1f - smooth(8f, 24f, PAD_Y - shipY)))
        ship(u, shipY, thrust)
        ramp(u)
        frame.output(grid, palette)
    }

    /** Small ships crossing the sky at three heights, each once per loop, with a trail. */
    private fun traffic(u: Float) {
        for (k in 0 until 3) {
            val p = fract(u * (if (k == 1) 2f else 1f) + k * 0.31f)
            val dir = if (k == 1) -1f else 1f
            val x = if (dir > 0f) -8f + p * (QCOLS + 16f) else QCOLS + 8f - p * (QCOLS + 16f)
            val y = 5f + k * 6f + 0.8f * sin(QTAU * p * 2f)
            for (tr in 1..7) {
                frame.dot(
                    x - dir * tr * 1.5f,
                    y,
                    fire.mix(signal, 0.4f).scale(1f - tr / 8f),
                    1f,
                    if (tr <
                        3
                    ) {
                        '─'
                    } else {
                        '·'
                    },
                )
            }
            frame.dot(x, y, Col(1f, 1f, 1f), 2f, '█')
            frame.dot(x + dir, y, glass, 2f, if (dir > 0f) '>' else '<')
        }
    }

    /** The control tower's beacon sweeping a beam round the field, and its blinking mast light. */
    private fun beacon(u: Float) {
        val a = QTAU * u * 2f
        val bx = TOWER_X + 0.5f
        val by = 12f
        val dx = cos(a)
        val reach = 52f
        for (step in 0 until 52) {
            val p = step / 52f
            val x = bx + dx * reach * p
            val y = by + (1f - abs(dx)) * 3f * p + p * 2f
            frame.light(
                y.toInt().coerceIn(0, QROWS - 1) * QCOLS + x.toInt().coerceIn(0, QCOLS - 1),
                col("#fff0c0"),
                0.55f * (1f - p),
            )
        }
        frame.glow(bx, by, 4f, col("#fff0c0"), 0.6f)
        frame.put(TOWER_X, 3, if (fract(u * 4f) < 0.5f) signal else signal.scale(0.2f), 1f, '●')
        frame.glow(TOWER_X.toFloat(), 3f, 3f, signal, if (fract(u * 4f) < 0.5f) 0.4f else 0f)
    }

    /** A gantry crane swinging a crate between the stack and the ground. */
    private fun crane(u: Float) {
        val sway = sin(QTAU * u)
        val x = 22f + 10f * (0.5f - 0.5f * cos(QTAU * u * 2f))
        frame.rect(8, 27, 34, 27, 2f) { _, _ -> hullDark }
        frame.rect(x.toInt(), 28, x.toInt(), 31 + (2f * sway).toInt(), 1f) { _, _ -> hull }
        frame.rect(x.toInt() - 2, 32 + (2f * sway).toInt(), x.toInt() + 3, 34 + (2f * sway).toInt(), 2f) { _, v ->
            col("#ff9a4a").scale(0.6f + 0.4f * v)
        }
        frame.put(x.toInt(), 28, signal, 1f, '●')
    }

    private fun padLights(u: Float) {
        for (k in 0 until 32) {
            val a = QTAU * k / 32f
            val x = PAD_X + cos(a) * 37f
            val y = PAD_Y + sin(a) * 4.6f
            val chase = fract(u * 4f - k / 32f)
            val on = chase < 0.25f
            frame.dot(x, y, if (on) green else green.scale(0.25f), 1f, if (on) '●' else '·')
            if (on) frame.glow(x, y, 2.5f, green, 0.25f)
        }
    }

    /** Dust and heat rolling out across the pad in rings, strongest when the engines are near the ground. */
    private fun dust(
        u: Float,
        shipY: Float,
        k: Float,
    ) {
        if (k < 0.02f) return
        for (p in 0 until DUST) {
            val f = fract(u * 6f + dustPhase[p])
            val x = PAD_X + dustSide[p] * (6f + f * 34f)
            val y = PAD_Y + 0.5f - f * 1.5f + 1.2f * sin(f * 9f + p)
            val dens = k * (1f - f) * (1f - abs(dustSide[p]) * 0.3f)
            val i = y.toInt() * QCOLS + x.toInt()
            if (i < 0 || i >= QCELLS) continue
            frame.haze(i, col("#7a8aa0"), dens * 0.55f)
            frame.haze(i + 1, col("#7a8aa0"), dens * 0.35f)
            frame.haze(i - QCOLS, col("#7a8aa0"), dens * 0.3f)
        }
        frame.glow(PAD_X, PAD_Y.toFloat(), 22f, fire, 0.1f * k * (1f - smooth(30f, 46f, shipY)))
    }

    /** The ship from the side: swept hull, canopy, wings and gear that unfolds when it is low. */
    private fun ship(
        u: Float,
        y: Float,
        thrust: Float,
    ) {
        val x = PAD_X
        val bob = if (thrust > 0.1f) 0.5f * sin(QTAU * u * 12f) * thrust else 0f
        val cy = y + bob
        // Engine plume first, behind the hull.
        if (thrust > 0.02f) {
            val len = 3f + 12f * thrust
            for (r in 1..len.toInt()) {
                val w = 5f * (1f - r / (len + 1f)) + 1f
                for (dx in -w.toInt()..w.toInt()) {
                    val k = 1f - abs(dx) / (w + 0.5f)
                    val flick = lat.at(dx * 0.7f + 4f, r * 0.8f - u * 60f)
                    val c = Col(1f, 1f, 1f).mix(fire, clamp01(r / len + 0.3f)).scale(0.7f + 0.3f * flick)
                    frame.put(
                        (x + dx).toInt(),
                        (cy + 3f + r).toInt(),
                        c,
                        if (k >
                            0.5f
                        ) {
                            2f
                        } else {
                            1f
                        },
                        if (k > 0.5f) NONE else '▒',
                    )
                }
            }
            frame.glow(x, cy + 6f, 14f, fire, 0.34f * thrust)
        }
        // Landing legs, deployed once the ship is below the sky.
        val legs = smooth(20f, 33f, cy)
        for (side in -1..1 step 2) {
            val topX = x + side * 7f
            val footX = x + side * (9f + 4f * legs)
            val footY = cy + 3f + 2f + legs * 3f
            frame.line(topX, cy + 2f, footX, footY, hullDark.mix(hull, 0.4f), 1f)
            frame.put(footX.toInt(), footY.toInt() + 1, hull, 1f, '▄')
        }
        // Wings, the fuselage, the tail fin and the canopy.
        frame.polygon(
            floatArrayOf(x - 16f, x - 4f, x + 6f, x + 5f, x - 8f),
            floatArrayOf(
                cy + 3f,
                cy - 1f,
                cy - 1f,
                cy + 3f,
                cy + 4f,
            ),
        ) { px, py ->
            hullDark.mix(hull, clamp01(0.3f + (py - cy) * 0.1f - (px - x) * 0.01f))
        }
        frame.ellipse(x, cy, 15f, 2.8f) { a, b ->
            hull.scale(0.55f + 0.4f * clamp01(0.5f - b * 0.6f)).mix(
                hullDark,
                clamp01(a * a * 0.5f),
            )
        }
        frame.polygon(floatArrayOf(x - 15f, x - 9f, x - 12f), floatArrayOf(cy - 6f, cy - 1f, cy + 1f)) { _, py ->
            hull.scale(0.55f + 0.05f * (py - cy))
        }
        frame.polygon(
            floatArrayOf(x + 4f, x + 14f, x + 6f),
            floatArrayOf(cy - 2f, cy, cy + 1f),
        ) { _, _ -> glass.scale(0.75f) }
        frame.rect(x.toInt() - 8, cy.toInt(), x.toInt() + 3, cy.toInt(), 2f) { _, _ -> signal.scale(0.7f) }
        // Windows along the flank and the nav lights.
        for (k in 0 until 4) frame.put((x - 6f + k * 2.5f).toInt(), cy.toInt() - 1, col("#ffe8b0"), 2f, '█')
        frame.put(
            (x - 16f).toInt(),
            (cy + 3f).toInt(),
            if (fract(u * 4f) <
                0.5f
            ) {
                signal
            } else {
                signal.scale(0.2f)
            },
            2f,
            '●',
        )
        frame.put((x + 14f).toInt(), cy.toInt(), green, 2f, '●')
        frame.glow(x + 14f, cy, 3f, glass, 0.3f)
    }

    /** A ramp that lowers from the hull while it sits on the pad, and two crew walking down it. */
    private fun ramp(u: Float) {
        val open = smooth(0.4f, 0.46f, u) * (1f - smooth(0.56f, 0.62f, u))
        if (open < 0.02f) return
        val x0 = PAD_X - 1f
        val len = 9f * open
        for (k in 0..len.toInt()) frame.put((x0 - k).toInt(), PAD_Y - 2 + (k * 0.35f).toInt(), col("#8a96b0"), 2f, '▀')
        frame.glow(x0 + 1f, PAD_Y - 3f, 5f, col("#ffe8b0"), 0.3f * open)
        for (k in 0 until 2) {
            val p = clamp01((u - 0.47f - k * 0.02f) / 0.08f)
            if (p <= 0f || p >= 1f) continue
            val px = x0 - 9f * p - 3f * p * k * 2f
            val py = PAD_Y - 3f + p * 3f
            frame.put(px.toInt(), py.toInt() - 1, col("#ffd8b0"), 2f, '●')
            frame.put(
                px.toInt(),
                py.toInt(),
                if (k ==
                    0
                ) {
                    col("#3a8aff")
                } else {
                    col("#ff7a3a")
                },
                2f,
                if (fract(u * 40f) < 0.5f) '╱' else '│',
            )
        }
    }
}

/**
 * Arrival at a spaceport at dusk. A ringed planet and two moons hang over a hazed city of domes, a control tower sweeps
 * its beacon across the field and a gantry crane swings a crate beside a parked freighter. A ship comes down on its
 * plume, unfolds its legs, blows a ring of dust across the pad, lowers a ramp for two crew and lifts away again, while
 * small ships cross the sky and the pad lights chase. The seed sets the stars and the dust.
 */
public fun spaceportArrivalPiece(seed: Int = 0): AsciiPiece {
    val scene = Spaceport(seed)
    return asciiPiece(
        name = "spaceport arrival",
        ground = Rgb.fromHex("#04030f"),
        category = "scenes",
        cols = QCOLS,
        rows = QROWS,
        fps = 15,
        still = 4f,
        loop = LOOP,
        note = "a ship landing on a spaceport pad at dusk under a ringed planet, a tower beacon and a swinging crane",
    ) { time, grid -> scene.draw(loopTime(time, LOOP), grid) }
}

/**
 * A ship landing at a spaceport at dusk under a ringed planet, with a sweeping beacon, a crane and passing traffic.
 *
 * @param seed sets the stars and the dust.
 */
@Composable
public fun AsciiSpaceportArrival(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A ship landing on a spaceport pad at dusk under a ringed planet",
) {
    val piece = remember(seed) { spaceportArrivalPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
