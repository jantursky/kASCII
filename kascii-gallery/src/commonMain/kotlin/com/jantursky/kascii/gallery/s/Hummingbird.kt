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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

private const val LOOP = 12f
private const val FLAPS = 60
private const val BOKEH = 22
private const val MOTES = 18
private const val LEAVES = 16

private class Hummer(
    seed: Int,
) {
    private val bg = SFrame()
    private val frame = SFrame()
    private val palette: SPalette
    private val bokX = FloatArray(BOKEH)
    private val bokY = FloatArray(BOKEH)
    private val bokR = FloatArray(BOKEH)
    private val bokP = FloatArray(BOKEH)
    private val bokW = FloatArray(BOKEH)
    private val moteX = FloatArray(MOTES)
    private val moteY = FloatArray(MOTES)
    private val moteP = FloatArray(MOTES)
    private val moteN = IntArray(MOTES)
    private val petalTop: SCol
    private val petalBot: SCol
    private val leafTop = scol("#2f8a4a")
    private val leafBot = scol("#0f4a2a")
    private val wingTop = scol("#d8ccb0")
    private val wingBot = scol("#8a7e66")
    private val sunLight = scol("#ffe9a8")
    private val eye = scol("#080808")

    init {
        val rng = sRng(seed, 81)
        for (k in 0 until BOKEH) {
            bokX[k] = rng.float() * 192f
            bokY[k] = rng.float() * 100f
            bokR[k] = 4f + rng.float() * 9f
            bokP[k] = rng.float() * STAU
            bokW[k] = 1f + rng.sIntIn(0, 2)
        }
        for (k in 0 until MOTES) {
            moteX[k] = 20f + rng.float() * 150f
            moteY[k] = 30f + rng.float() * 60f
            moteP[k] = rng.float()
            moteN[k] = 1 + rng.sIntIn(0, 2)
        }
        val hue = rng.float()
        petalTop = scol("#ff5a8a").mix(scol("#ff7a3a"), hue * 0.6f)
        petalBot = scol("#b01a58").mix(scol("#c04a1a"), hue * 0.6f)
        buildBg(seed)
        palette = SPalette(buildPalette())
    }

    private fun buildPalette(): List<SCol> =
        sramp(10, scol("#02100a"), scol("#0a2e1c"), scol("#1c6638"), scol("#58b874"), scol("#c4f0a0")) +
            sramp(8, scol("#2a0a18"), scol("#8a1a44"), scol("#e83a72"), scol("#ffa6bc"), scol("#fff0f0")) +
            sramp(8, scol("#2a1204"), scol("#a0500c"), scol("#f0a030"), scol("#ffe888")) +
            sramp(5, scol("#30040f"), scol("#a0102a"), scol("#ff3060")) +
            sramp(6, scol("#161a16"), scol("#7a8c78"), scol("#d8e8d4"), scol("#f6fff2")) +
            sramp(6, scol("#12100c"), scol("#4a4438"), scol("#8a7f68"), scol("#c8bca4")) +
            sramp(6, scol("#04281c"), scol("#0f7a4c"), scol("#2fe08a"), scol("#a8ffd0")) +
            listOf(scol("#050505"), scol("#2a2a30"))

    private fun buildBg(seed: Int) {
        val lat = SLattice(seed, 83)
        for (y in 0 until SROWS) {
            for (x in 0 until SCOLS) {
                val i = y * SCOLS + x
                val v = lat.fbm(x * 0.035f, y * 0.09f, 4)
                val t = y / 47f
                val sx = x - 178f
                val sy = y * S_ROW_U
                val sun = exp(-sqrt(sx * sx + sy * sy) / 75f)
                val r = 0.02f + 0.04f * v + 0.16f * sun * (0.4f + v)
                val g = 0.06f + 0.12f * v * (1.3f - t) + 0.28f * sun * (0.4f + v)
                val b = 0.04f + 0.05f * v + 0.1f * sun
                bg.tone(i, r, g, b, 0.2f)
            }
        }
        // Dark leaves of the garden behind the scene give the middle ground its blocks.
        val rng = sRng(seed, 85)
        for (k in 0 until LEAVES) {
            val x = rng.float() * 192f
            val y = rng.float() * 105f
            if (x in 40f..120f && y in 28f..80f) continue
            bg.ellipsoid(
                x,
                y,
                9f + rng.float() * 10f,
                3.5f + rng.float() * 3f,
                rng.float() * 3.1f,
                scol("#0f4226"),
                scol("#041a0e"),
                ambient = 0.5f,
                knee = 0.07f,
            )
        }
    }

    fun draw(
        time: Float,
        grid: Grid,
    ) {
        val t = time
        val p = STAU * t / LOOP
        frame.copyFrom(bg)
        shafts(p)
        bokeh(p)
        // Twice per loop the bird leans in and the beak slips into the bloom.
        val feed = 0.5f - 0.5f * cos(p * 2f)
        val push = 1.6f * feed * feed
        flower(p, push)
        val bx = 134f - 6f * feed + 2.2f * sin(p * 2f + 0.5f)
        val by = 56f + 2.4f * sin(p * 3f) - 1.5f * feed
        bird(t, bx, by, feed)
        motes(t)
        foreground(p)
        frame.output(grid, palette)
    }

    private fun shafts(p: Float) {
        for (y in 0 until SROWS) {
            for (x in 0 until SCOLS) {
                val u = (x * 0.9f + scy(y) * 0.6f) * 0.075f + 0.5f * sin(p)
                val s = 0.5f + 0.5f * sin(u) * sin(u * 0.37f + 1f)
                val reach = exp(-sqrt((x - 190f) * (x - 190f) + scy(y) * scy(y) * 0.4f) / 110f)
                val k = ssmooth(0.55f, 0.95f, s) * reach * 0.1f
                if (k > 0.01f) frame.haze(y * SCOLS + x, sunLight, k)
            }
        }
    }

    private fun bokeh(p: Float) {
        for (k in 0 until BOKEH) {
            val x = bokX[k] + 5f * sin(p * bokW[k] + bokP[k])
            val y = bokY[k] + 3f * cos(p + bokP[k] * 2f)
            val tw = 0.2f + 0.08f * sin(p * 2f + bokP[k])
            frame.ellipsoid(
                x,
                y,
                bokR[k],
                bokR[k] * 0.6f,
                0f,
                scol("#d8ffb0"),
                scol("#8ae0a0"),
                ambient = 0.9f,
                alpha = tw,
            )
        }
    }

    private fun flower(
        p: Float,
        push: Float,
    ) {
        val sw = 1.5f * sin(p)
        val mx = 80f + push + sw * 0.4f
        val my = 54f + sw * 0.3f
        // The stem curves up from the lower left corner to the back of the bloom.
        for (k in 0..26) {
            val q = k / 26f
            val x = 34f + 20f * q + 4f * sin(q * 3f)
            val y = 106f - 30f * q
            frame.ellipsoid(x, y, 2.8f, 3.4f, 0f, leafTop, leafBot, ambient = 0.35f)
        }
        frame.ellipsoid(48f, 94f, 15f, 3.8f, -0.55f, leafTop, leafBot)
        frame.ellipsoid(64f, 90f, 13f, 3.4f, 0.5f, leafTop, leafBot)
        frame.ellipsoid(38f, 80f, 11f, 3.2f, -0.2f, leafTop, leafBot, alpha = 0.7f)
        // Trumpet tube, then a flared lip made of five lobes.
        frame.ellipsoid(
            (52f + mx) / 2f,
            (78f + my) / 2f,
            22f,
            9.5f,
            atan2(my - 78f, mx - 52f),
            petalTop,
            petalBot,
            rim = scol("#ffc0d4"),
            rimK = 0.5f,
        )
        for (lobe in -2..2) {
            val d = lobe * 8f
            val bow = 0.4f * lobe * lobe
            frame.ellipsoid(
                mx + 1f - bow,
                my + d,
                7.2f,
                8.4f,
                lobe * 0.18f,
                petalTop,
                petalBot,
                rim = scol("#ffd0e0"),
                rimK = 0.6f,
            )
        }
        // The throat is dark with a warm glow deep inside.
        frame.ellipsoid(mx + 3f, my, 4.2f, 13f, 0f, scol("#c0500c"), scol("#3a0a10"), ambient = 0.8f, knee = 0.05f)
        frame.ellipsoid(
            mx + 4.4f,
            my + 1f,
            2.2f,
            6f,
            0f,
            scol("#ffc040"),
            scol("#e07a20"),
            ambient = 0.9f,
            alpha = 0.6f,
        )
        // A second bloom in the soft distance, and a bud.
        frame.ellipsoid(34f, 26f, 11f, 10f, 0.2f, petalTop, petalBot, alpha = 0.5f)
        frame.ellipsoid(34f, 26f, 3.6f, 3f, 0.2f, scol("#ffd060"), scol("#e09020"), alpha = 0.6f)
        frame.ellipsoid(20f, 60f, 5f, 9f, 0.3f, petalTop, petalBot, alpha = 0.45f)
    }

    private fun bird(
        t: Float,
        ox: Float,
        oy: Float,
        feed: Float,
    ) {
        val p = STAU * t / LOOP
        val flap = sin(p * FLAPS)
        val a = -1.05f + 0.75f * flap
        val k = 1.5f
        // Far wing first, dimmer, then the tail, body, throat and head, then the near wing on top.
        wing(ox + 1f * k, oy - 7f * k, a - 0.35f, 30f * k, 0.55f)
        val tailTop = scol("#2a8a5a")
        val tailBot = scol("#0a3a24")
        frame.ellipsoid(
            ox + 23f * k,
            oy + 15f * k,
            15f * k,
            3.6f * k,
            0.95f + 0.05f * sin(p * 5f),
            tailTop,
            tailBot,
            ambient = 0.4f,
        )
        frame.ellipsoid(ox + 21f * k, oy + 12f * k, 12f * k, 2.8f * k, 0.78f, tailTop, tailBot, ambient = 0.4f)
        frame.ellipsoid(
            ox,
            oy,
            16f * k,
            8f * k,
            0.72f,
            scol("#27c068"),
            scol("#e4f2dc"),
            ambient = 0.35f,
            rim = scol("#b8ffd8"),
            rimK = 0.6f,
        )
        // The gorget flashes ruby and dark as the head turns against the light.
        val flash = 0.5f + 0.5f * sin(p * 4f)
        val ruby = scol("#7a0c2a").mix(scol("#ff2a5e"), flash)
        frame.ellipsoid(ox - 11f * k, oy - 3.4f * k, 5.6f * k, 4.6f * k, 0.5f, ruby, ruby.scale(0.6f), ambient = 0.7f)
        val hx = ox - 16f * k - 2f * feed
        val hy = oy - 10f * k + 1f * feed
        frame.ellipsoid(
            hx,
            hy,
            6.4f * k,
            6f * k,
            0f,
            scol("#4ad48a"),
            scol("#14804e"),
            rim = scol("#c8ffe0"),
            rimK = 0.5f,
        )
        // The long thin bill ends inside the bloom when the bird leans in.
        val bx = hx - 6f * k
        val by = hy + 2f * k
        frame.stroke(bx, by, bx - 11f * k, by + 7f, scol("#d8d8c4"))
        frame.stroke(bx + 1f, by + 2.4f, bx - 11f * k + 1f, by + 9.4f, scol("#9a9a88"))
        val ex = floor(hx - 2.6f * k).toInt()
        val ey = floor((hy - 1.2f * k) / S_ROW_U).toInt()
        frame.put(ex, ey, eye, 2f, '●')
        frame.put(ex - 1, ey, scol("#d0e8d8"), 2f, '·')
        wing(ox - 4f * k, oy - 5f * k, a, 34f * k, 0.9f)
    }

    /** A wing at angle [a], shown as a blur over its sweep with the blade sharp at its current angle. */
    private fun wing(
        sx: Float,
        sy: Float,
        a: Float,
        len: Float,
        solid: Float,
    ) {
        val lo = a - 0.6f
        val hi = a + 0.6f
        val x0 = (sx - len).toInt().coerceAtLeast(0)
        val x1 = (sx + len).toInt().coerceAtMost(SCOLS - 1)
        val y0 = ((sy - len) / S_ROW_U).toInt().coerceAtLeast(0)
        val y1 = ((sy + len) / S_ROW_U).toInt().coerceAtMost(SROWS - 1)
        for (y in y0..y1) {
            for (x in x0..x1) {
                val dx = scx(x) - sx
                val dy = scy(y) - sy
                val r = sqrt(dx * dx + dy * dy)
                if (r > len || r < 3f) continue
                val ang = atan2(dy, dx)
                if (ang < lo || ang > hi) continue
                val edge = ssmooth(lo, lo + 0.25f, ang) * ssmooth(hi, hi - 0.25f, ang)
                frame.haze(y * SCOLS + x, wingBot, 0.4f * edge * (1f - 0.5f * r / len) * solid)
            }
        }
        val mx = sx + cos(a) * len * 0.5f
        val my = sy + sin(a) * len * 0.5f
        frame.ellipsoid(
            mx,
            my,
            len * 0.5f,
            4.4f,
            a,
            wingTop,
            wingBot,
            alpha =
                if (solid >
                    0.8f
                ) {
                    1f
                } else {
                    solid
                },
            ambient = 0.55f,
            rim = scol("#fff4d8"),
            rimK = 0.5f,
        )
    }

    private fun motes(t: Float) {
        for (k in 0 until MOTES) {
            val u = sfract(t / LOOP * moteN[k] + moteP[k])
            val x = moteX[k] + 6f * sin(STAU * (t / LOOP * moteN[k] + moteP[k]) * 2f)
            val y = moteY[k] + 20f - 40f * u
            val tw = sin(STAU * (t / LOOP * 3f + moteP[k]))
            val c = if (tw > 0.2f) scol("#fff4b0") else scol("#d8c070")
            frame.put(x.toInt(), (y / S_ROW_U).toInt(), c, 1f, if (tw > 0.7f) '*' else '·')
        }
    }

    /** Out of focus leaves at the corners close to the lens. */
    private fun foreground(p: Float) {
        val dark = scol("#04180e")
        val mid = scol("#0e4a2a")
        frame.ellipsoid(4f, 8f, 26f, 8f, 0.7f + 0.03f * sin(p), mid, dark, alpha = 0.7f)
        frame.ellipsoid(190f, 100f, 30f, 9f, -0.6f + 0.03f * sin(p + 1f), mid, dark, alpha = 0.7f)
        frame.ellipsoid(70f, 112f, 24f, 7f, 0.1f, mid, dark, alpha = 0.6f)
    }
}

/**
 * A ruby-throated hummingbird hovering at a trumpet flower: the wings beat as a blur with a sharp blade, the body
 * rocks in the air, twice a loop the bird leans in so the bill slips into the bloom, and the throat flashes between
 * ruby and black. Dappled sun and bokeh drift behind. The seed sets the garden, the bloom colour and the pollen.
 */
public fun hummingbirdPiece(seed: Int = 0): AsciiPiece {
    val scene = Hummer(seed)
    return asciiPiece(
        name = "hummingbird",
        ground = Rgb.fromHex("#02100a"),
        category = "creatures",
        cols = SCOLS,
        rows = SROWS,
        fps = 24,
        still = 3f,
        loop = LOOP,
        note = "a hummingbird hovering at a trumpet flower with blurred wings, a flashing throat and a green garden",
    ) { time, grid -> scene.draw(sLoopTime(time, LOOP), grid) }
}

/**
 * A hummingbird hovering at a flower in a sunlit garden.
 *
 * @param seed sets the garden layout, the bloom colour and the pollen.
 */
@Composable
public fun AsciiHummingbird(
    modifier: Modifier = Modifier,
    seed: Int = 0,
    speed: Float = 1f,
    motion: Motion = Motion.System,
    renderer: AsciiRenderer = AsciiRenderer.Auto,
    contentDescription: String? = "A hummingbird hovering at a trumpet flower in a sunlit garden",
) {
    val piece = remember(seed) { hummingbirdPiece(seed) }
    AsciiPieceView(piece, modifier, speed, motion, renderer, contentDescription = contentDescription)
}
