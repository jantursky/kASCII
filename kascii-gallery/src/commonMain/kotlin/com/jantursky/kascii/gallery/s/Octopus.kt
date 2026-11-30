package com.jantursky.kascii.gallery.s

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
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

private const val LOOP = 16f
private const val ARMS = 8
private const val STEPS = 34
private const val FISH = 9
private const val BUBBLES = 14
private const val SNOW = 44
private const val KELP = 5

private class Octo(
    seed: Int,
) {
    private val bg = SFrame()
    private val frame = SFrame()
    private val palette: SPalette
    private val lat = SLattice(seed, 101)
    private val warmTop = scol("#e8743c")
    private val warmBot = scol("#7a2a1a")
    private val coolTop = scol("#9a60c0")
    private val coolBot = scol("#3a1a5c")
    private val sucker = scol("#ffd6de")
    private val gold = scol("#f0c850")
    private val ink = scol("#06060a")

    private val baseX = FloatArray(ARMS)
    private val baseY = FloatArray(ARMS)
    private val th0 = FloatArray(ARMS)
    private val len = FloatArray(ARMS)
    private val curl = FloatArray(ARMS)
    private val amp = FloatArray(ARMS)
    private val waveK = FloatArray(ARMS)
    private val waveN = IntArray(ARMS)
    private val armPh = FloatArray(ARMS)
    private val order = intArrayOf(0, 7, 1, 6, 2, 5, 3, 4)
    private val px = FloatArray(STEPS)
    private val py = FloatArray(STEPS)
    private val pth = FloatArray(STEPS)

    private val fishY = FloatArray(FISH)
    private val fishX = FloatArray(FISH)
    private val bubX = FloatArray(BUBBLES)
    private val bubP = FloatArray(BUBBLES)
    private val bubSize = IntArray(BUBBLES)
    private val snowX = FloatArray(SNOW)
    private val snowY = FloatArray(SNOW)
    private val snowRound = IntArray(SNOW)
    private val kelpX = FloatArray(KELP)
    private val kelpH = FloatArray(KELP)
    private val kelpP = FloatArray(KELP)
    private val coralTop: SCol
    private val coralBot: SCol

    init {
        val rng = sRng(seed, 101)
        for (j in 0 until ARMS) {
            baseX[j] = 104f + (j - 3.5f) * 5.4f
            baseY[j] = 56f + abs(j - 3.5f) * 0.2f
            val side = if (j < 4) 1f else -1f
            // Left arms point left and down, right arms right and down, the middle ones toward the viewer.
            th0[j] = if (j < 4) 2.55f - 0.22f * j else 0.59f + 0.22f * (7 - j)
            len[j] = 62f + rng.float() * 30f
            curl[j] = side * (0.1f + rng.float() * 0.5f)
            amp[j] = 0.45f + rng.float() * 0.4f
            waveK[j] = 5f + rng.float() * 3f
            waveN[j] = 2 + rng.sIntIn(0, 3)
            armPh[j] = rng.float() * STAU
        }
        // One arm reaches up to the right, searching, and one trails left.
        th0[6] = -0.75f
        len[6] = 74f
        curl[6] = 2.3f
        amp[6] = 0.8f
        for (k in 0 until FISH) {
            fishY[k] = 8f + (k % 3) * 7f + rng.float() * 5f
            fishX[k] = k * 7f + rng.float() * 4f
        }
        for (k in 0 until BUBBLES) {
            bubX[k] = rng.float() * 8f
            bubP[k] = k / BUBBLES.toFloat() + rng.float() * 0.03f
            bubSize[k] = rng.sIntIn(0, 3)
        }
        for (k in 0 until SNOW) {
            snowX[k] = rng.float() * 192f
            snowY[k] = rng.float() * 105f
            snowRound[k] = 1 + rng.sIntIn(0, 2)
        }
        for (k in 0 until KELP) {
            kelpX[k] = 152f + k * 8f + rng.float() * 4f
            kelpH[k] = 40f + rng.float() * 28f
            kelpP[k] = rng.float() * STAU
        }
        val hue = rng.float()
        coralTop = scol("#ff6a5a").mix(scol("#ffa04a"), hue)
        coralBot = scol("#a02a3a").mix(scol("#b0502a"), hue)
        buildBg(seed)
        palette = SPalette(buildPalette())
    }

    private fun buildPalette(): List<SCol> =
        sramp(8, scol("#02101e"), scol("#06283e"), scol("#0e5470"), scol("#2c8fa8"), scol("#8ad0d8")) +
            sramp(8, scol("#1a0a08"), scol("#7a2a1a"), scol("#d8683a"), scol("#ffb888"), scol("#ffe8d0")) +
            sramp(8, scol("#10062a"), scol("#3a1a5c"), scol("#8a5ab0"), scol("#d8b0f0")) +
            sramp(6, scol("#3a1a30"), scol("#b04a70"), scol("#f0a0b8"), scol("#ffe0e6")) +
            sramp(8, scol("#14100a"), scol("#4a3c28"), scol("#a89060"), scol("#e8d4a0")) +
            sramp(6, scol("#0a0c10"), scol("#3a3c46"), scol("#6a6c78"), scol("#a8aab4")) +
            sramp(6, scol("#05180e"), scol("#0f5a30"), scol("#38b060"), scol("#a0f0a8")) +
            sramp(5, scol("#5a1018"), scol("#c0303a"), scol("#ff7a5a")) +
            sramp(4, scol("#6a4a10"), scol("#e8c050"), scol("#fff0a0")) +
            listOf(scol("#06060a"))

    private fun water(
        x: Float,
        y: Float,
        p: Float,
        out: FloatArray,
    ) {
        val f = min(1f, y / 105f)
        val a = if (f < 0.5f) f * 2f else 1f
        val b = if (f < 0.5f) 0f else (f - 0.5f) * 2f
        var r = 0.17f * (1f - a) + 0.04f * a * (1f - b) + 0.01f * b
        var g = 0.56f * (1f - a) + 0.23f * a * (1f - b) + 0.08f * b
        var bl = 0.66f * (1f - a) + 0.35f * a * (1f - b) + 0.15f * b
        val u = x * 0.6f - y * 0.35f
        val ray = max(0f, sin(u * 0.21f + 1.3f + p) * sin(u * 0.083f + 0.5f - p)) * exp(-y / 75f)
        r += ray * 0.14f
        g += ray * 0.36f
        bl += ray * 0.34f
        out[0] = r
        out[1] = g
        out[2] = bl
    }

    private val tmp = FloatArray(3)

    private fun buildBg(seed: Int) {
        // Sand, with a crest line that undulates, and rocks around the octopus.
        for (y in 0 until SROWS) {
            for (x in 0 until SCOLS) {
                val ux = scx(x)
                val uy = scy(y)
                val top = 86f + 3.4f * sin(ux * 0.05f + seed) + 2.2f * lat.at(ux * 0.1f, 3f)
                if (uy < top) continue
                val f = lat.fbm(ux * 0.2f, uy * 0.5f, 3)
                val ridge = 0.5f + 0.5f * sin(ux * 0.4f + uy * 0.18f + f * 4f)
                val fade = 1f - (uy - top) / 40f
                val k = (0.4f + 0.5f * ridge * f + 0.3f * fade) * 0.9f
                bg.tone(y * SCOLS + x, 0.66f * k, 0.56f * k, 0.38f * k, 0.12f)
            }
        }
        val rockTop = scol("#6a6c78")
        val rockBot = scol("#1a1c26")
        bg.ellipsoid(104f, 88f, 50f, 15f, 0f, rockTop, rockBot, lx = -0.4f, ly = -0.7f, ambient = 0.3f, texture = {
            x,
            y,
            ->
            0.7f +
                0.6f * lat.fbm(x * 0.15f, y * 0.4f, 3)
        })
        bg.ellipsoid(26f, 94f, 22f, 10f, 0.1f, rockTop, rockBot, lx = -0.4f, ly = -0.7f, texture = { x, y ->
            0.7f +
                0.6f * lat.fbm(x * 0.15f + 5f, y * 0.4f, 3)
        })
        bg.ellipsoid(176f, 98f, 20f, 9f, -0.1f, rockTop, rockBot, lx = -0.4f, ly = -0.7f, texture = { x, y ->
            0.7f +
                0.6f * lat.fbm(x * 0.15f + 9f, y * 0.4f, 3)
        })
        // A tree coral on the left rock, branching in forks.
        val rng = sRng(seed, 103)
        for (b in 0 until 7) {
            var x = 20f + b * 3.2f
            var y = 86f
            var a = -1.57f + (b - 3f) * 0.34f
            for (k in 0 until 14) {
                bg.ellipsoid(
                    x,
                    y,
                    2.4f - k * 0.1f,
                    2.4f - k * 0.1f,
                    0f,
                    coralTop,
                    coralBot,
                    lx = -0.4f,
                    ly = -0.7f,
                    ambient = 0.35f,
                )
                a += (rng.float() - 0.5f) * 0.5f
                x += cos(a) * 2.2f
                y += sin(a) * 2.6f
            }
            bg.ellipsoid(x, y, 2.8f, 2.8f, 0f, scol("#ffe0b0"), scol("#ffb080"), ambient = 0.7f)
        }
    }

    fun draw(
        time: Float,
        grid: Grid,
    ) {
        val t = time
        val p = STAU * t / LOOP
        frame.copyFrom(bg)
        waterAndCaustics(p)
        snow(t)
        for (k in 0 until KELP) kelp(k, p)
        // Skin runs between warm orange and violet with the loop, a little ahead on the arms.
        val mixV = 0.5f + 0.5f * sin(p)
        val top = warmTop.mix(coolTop, mixV)
        val bot = warmBot.mix(coolBot, mixV)
        val breathe = 1f + 0.035f * sin(p * 8f)
        val sway = 1.6f * sin(p * 2f)
        for (idx in 0 until ARMS) {
            val j = order[idx]
            if (idx < 4) arm(j, p, top, bot, sway)
        }
        body(p, top, bot, breathe, sway)
        for (idx in 0 until ARMS) {
            val j = order[idx]
            if (idx >= 4) arm(j, p, top, bot, sway)
        }
        eyes(t, sway)
        bubbles(t, sway)
        fish(t)
        frame.output(grid, palette)
    }

    private fun waterAndCaustics(p: Float) {
        for (y in 0 until SROWS) {
            for (x in 0 until SCOLS) {
                val i = y * SCOLS + x
                val ux = scx(x)
                val uy = scy(y)
                if (frame.cov[i] == 0f || frame.cov[i] < 0.01f) {
                    water(ux, uy, p, tmp)
                    frame.tone(i, tmp[0], tmp[1], tmp[2], 0.2f)
                } else if (uy > 60f) {
                    // Caustics wander across rocks and sand.
                    val c = sin(ux * 0.37f + sin(uy * 0.3f + p * 2f) * 1.6f + p) * sin(uy * 0.6f - ux * 0.2f + p * 3f)
                    val k = max(0f, c - 0.55f) * 1.1f
                    if (k > 0f) frame.light(i, scol("#8ad8d0"), k * 0.5f)
                }
            }
        }
    }

    private fun snow(t: Float) {
        for (k in 0 until SNOW) {
            val u = sfract(t / LOOP * snowRound[k] + snowY[k] / 105f)
            val x = snowX[k] + 4f * sin(STAU * (u * 2f) + snowX[k])
            val y = 105f - u * 105f
            frame.put(x.toInt(), (y / S_ROW_U).toInt(), scol("#a8dcd8"), 1f, if (k % 3 == 0) '•' else '·')
        }
    }

    private fun kelp(
        k: Int,
        p: Float,
    ) {
        val steps = (kelpH[k] / 2.6f).toInt()
        for (s in steps downTo 0) {
            val q = s / steps.toFloat()
            val x = kelpX[k] + (7f * q) * sin(p * 2f - q * 3.2f + kelpP[k])
            val y = 100f - s * 2.6f
            frame.ellipsoid(
                x,
                y,
                2.3f - 0.9f * q,
                2.6f,
                0f,
                scol("#2c9a54"),
                scol("#0a4a28"),
                lx = -0.4f,
                ly = -0.7f,
                ambient = 0.4f,
            )
        }
    }

    private fun body(
        p: Float,
        top: SCol,
        bot: SCol,
        breathe: Float,
        sway: Float,
    ) {
        val ox = 104f + sway
        val mott = { x: Float, y: Float -> 0.62f + 0.75f * lat.fbm(x * 0.13f + 2f * cos(p), y * 0.3f + 2f * sin(p), 4) }
        // The mantle, a tall dome tipping back, then the head and the web that joins the arms.
        frame.ellipsoid(
            ox + 2f,
            31f,
            21f * breathe,
            19f * breathe,
            -0.18f,
            top.mix(scol("#ffd0a0"), 0.2f),
            bot,
            lx = -0.4f,
            ly = -0.7f,
            lz = 0.6f,
            ambient = 0.26f,
            rim = scol("#ffd0b0"),
            rimK = 0.5f,
            texture = mott,
        )
        frame.ellipsoid(ox, 51f, 20f, 12f, 0f, top, bot, lx = -0.4f, ly = -0.7f, ambient = 0.3f, texture = mott)
        frame.ellipsoid(ox, 60f, 24f, 6f, 0f, bot.mix(top, 0.35f), bot, lx = -0.4f, ly = -0.7f, ambient = 0.3f)
        // Bright flecks of skin pulse on the mantle.
        for (k in 0 until 9) {
            val a = k * 0.9f
            val fx = ox + 2f + 12f * cos(a * 1.7f) * (0.4f + 0.6f * ((k * 37) % 10) / 10f)
            val fy = 28f + 11f * sin(a * 2.3f)
            val on = 0.5f + 0.5f * sin(p * 4f + k * 1.3f)
            frame.ellipsoid(
                fx,
                fy,
                2.4f,
                1.8f,
                0f,
                scol("#ffd8b8"),
                scol("#ffd8b8"),
                ambient = 0.9f,
                alpha = 0.55f * on,
            )
        }
        // The siphon below the eyes, opening and closing as the animal breathes.
        val open = 0.5f + 0.5f * sin(p * 8f)
        frame.ellipsoid(ox + 15f, 60f, 3f, 2f + 1.2f * open, 0.5f, bot, ink, ambient = 0.5f)
    }

    private fun eyes(
        t: Float,
        sway: Float,
    ) {
        val p = STAU * t / LOOP
        val blink = (t in 4.8f..5.1f) || (t in 11.6f..11.9f)
        val look = 1.4f * sin(p * 3f)
        for (side in intArrayOf(-1, 1)) {
            val ex = 104f + sway + side * 11.5f
            val ey = 49f
            frame.ellipsoid(
                ex,
                ey,
                5.2f,
                4.6f,
                0f,
                scol("#ffe08a"),
                gold.scale(0.5f),
                lx = -0.4f,
                ly = -0.7f,
                ambient = 0.5f,
                rim = scol("#6a3a10"),
                rimK = 0.9f,
            )
            if (blink) {
                frame.ellipsoid(
                    ex,
                    ey,
                    5.6f,
                    5f,
                    0f,
                    scol("#9a4a2a"),
                    scol("#5a1c10"),
                    lx = -0.4f,
                    ly = -0.7f,
                    ambient = 0.4f,
                )
                continue
            }
            val cx = (ex + look).toInt()
            val cy = (ey / S_ROW_U).toInt()
            frame.put(cx - 1, cy, ink, 2f, '━')
            frame.put(cx, cy, ink, 2f, '━')
            frame.put(cx + 1, cy, ink, 2f, '━')
            frame.put(cx - 2, cy - 1, scol("#fff6d0"), 2f, '·')
        }
    }

    private fun arm(
        j: Int,
        p: Float,
        top: SCol,
        bot: SCol,
        sway: Float,
    ) {
        var x = baseX[j] + sway
        var y = baseY[j]
        val ds = len[j] / STEPS
        for (k in 0 until STEPS) {
            val s = k / STEPS.toFloat()
            val wave = sin(waveK[j] * s * 1.0f - p * waveN[j] + armPh[j])
            val th = th0[j] + curl[j] * s * s + amp[j] * s.pow(0.8f) * wave
            px[k] = x
            py[k] = y
            pth[k] = th
            x += cos(th) * ds
            y = min(98f, y + sin(th) * ds)
        }
        // Tip to base, so the thick root lies over the thin end.
        for (k in STEPS - 1 downTo 0) {
            val s = k / STEPS.toFloat()
            val r = 5.8f * (1f - s).pow(0.85f) + 0.8f
            val shade = if (j % 2 == 0) 0.92f else 1f
            frame.ellipsoid(
                px[k],
                py[k],
                r,
                r * 0.95f,
                0f,
                top.scale(shade).mix(scol("#ffe0d0"), 0.12f),
                bot.mix(top, 0.4f),
                lx = -0.4f,
                ly = -0.7f,
                ambient = 0.42f,
                rim = scol("#ffb890"),
                rimK = 0.4f,
            )
        }
        for (k in 6 until STEPS - 1 step 3) {
            val s = k / STEPS.toFloat()
            val r = 5.8f * (1f - s).pow(0.85f) + 0.8f
            if (r < 1.9f) continue
            val nx = -sin(pth[k])
            val ny = cos(pth[k])
            frame.put(
                (px[k] + nx * r * 0.5f).toInt(),
                floor((py[k] + ny * r * 0.5f) / S_ROW_U).toInt(),
                sucker,
                2f,
                '•',
            )
        }
    }

    private fun bubbles(
        t: Float,
        sway: Float,
    ) {
        for (k in 0 until BUBBLES) {
            val u = sfract(t / LOOP * 2f + bubP[k])
            val x = 120f + sway + bubX[k] + 5f * sin(STAU * (u * 3f + bubP[k]))
            val y = 58f - u * 62f
            val g =
                if (bubSize[k] == 0) {
                    'O'
                } else if (bubSize[k] == 1) {
                    'o'
                } else {
                    '.'
                }
            frame.put(x.toInt(), (y / S_ROW_U).toInt(), scol("#c8f0f0"), 1f, g)
        }
    }

    private fun fish(t: Float) {
        for (k in 0 until FISH) {
            val u = sfract(t / LOOP + fishX[k] / 260f)
            val x = -14f + 220f * u
            val y = fishY[k] + 1.8f * sin(STAU * (u * 3f + k * 0.3f))
            val c = scol("#c8e0e8").mix(scol("#6aa8c0"), (k % 3) / 3f)
            val cx = x.toInt()
            val cy = (y / S_ROW_U).toInt()
            frame.put(cx, cy, c, 2f, '>')
            frame.put(cx + 1, cy, c, 2f, '<')
            frame.put(cx + 2, cy, c, 2f, '>')
        }
    }
}

/**
 * An octopus on a rock mound in a reef, seen through shafts of light: the mantle breathes and the siphon opens
 * with it, the skin drifts between orange and violet, mottled and speckled with flecks that pulse, eight arms undulate
 * along the sand with suckers showing, one reaches up and searches, the eyes look about and blink. Caustics play on
 * the sand, kelp sways, a school of fish crosses overhead and bubbles rise from the siphon. The seed sets the arm
 * lengths and waves, the coral colour and the fish.
 */
public fun octopusPiece(seed: Int = 0): AsciiPiece {
    val scene = Octo(seed)
    return asciiPiece(
        name = "octopus",
        ground = Rgb.fromHex("#02101e"),
        category = "creatures",
        cols = SCOLS,
        rows = SROWS,
        fps = 24,
        still = 4f,
        loop = LOOP,
        note = "an octopus on a reef with undulating arms, shifting skin colour, light shafts, kelp, fish and bubbles",
    ) { time, grid -> scene.draw(sLoopTime(time, LOOP), grid) }
}

/**
 * An octopus breathing and reaching on a reef.
 *
 * @param seed sets the arm waves, the coral colour and the fish.
 */
@Composable
public fun AsciiOctopus(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "An octopus on a reef, its arms undulating and its skin changing colour",
) {
    val piece = remember(seed) { octopusPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
