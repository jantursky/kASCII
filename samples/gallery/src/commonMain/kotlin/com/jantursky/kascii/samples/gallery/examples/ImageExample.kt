package com.jantursky.kascii.samples.gallery.examples

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jantursky.kascii.components.AsciiRadioGroup
import com.jantursky.kascii.components.AsciiSlider
import com.jantursky.kascii.components.AsciiToggle
import com.jantursky.kascii.compose.AsciiImage
import com.jantursky.kascii.compose.ImageAdjust
import com.jantursky.kascii.compose.ImageFit
import com.jantursky.kascii.compose.ProvideKasciiTheme
import com.jantursky.kascii.core.Charset
import com.jantursky.kascii.core.ColorMode
import com.jantursky.kascii.core.KasciiTheme
import com.jantursky.kascii.samples.gallery.sampleArt

// AsciiImage samples a bitmap once and draws it as glyphs. The bitmap here is drawn in code; any ImageBitmap works.
// `adjust` changes the tones before glyphs are chosen, so the controls below never sample the bitmap again, and
// `fit` says how the image sits in a modifier of another shape.
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImageExample(
    charset: Charset,
    cell: Dp,
    colorMode: ColorMode,
    theme: KasciiTheme,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember { sampleArt() }
    var brightness by remember { mutableFloatStateOf(0.5f) }
    var invert by remember { mutableStateOf(false) }
    var fit by remember { mutableIntStateOf(0) }
    val fits = ImageFit.entries
    ProvideKasciiTheme(theme) {
        Column(modifier, Arrangement.spacedBy(16.dp)) {
            AsciiImage(
                bitmap,
                Modifier.fillMaxWidth().height(220.dp),
                charset = charset,
                cell = cell,
                colorMode = colorMode,
                contentDescription = "Overlapping discs and a diagonal band, drawn in code and shown as ASCII",
                adjust = ImageAdjust(brightness = brightness - 0.5f, invert = invert),
                fit = fits[fit],
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AsciiSlider(brightness, { brightness = it }, cols = 24, label = "Brightness")
                AsciiToggle(invert, { invert = it }, "Invert")
                AsciiRadioGroup(fits.map { it.name }, fit) { fit = it }
            }
        }
    }
}
