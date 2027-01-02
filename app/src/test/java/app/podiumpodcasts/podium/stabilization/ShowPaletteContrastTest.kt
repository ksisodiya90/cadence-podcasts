package app.podiumpodcasts.podium.stabilization

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import app.podiumpodcasts.podium.ui.component.common.buildVibrantShowPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class ShowPaletteContrastTest {

    private fun contrast(text: Color, background: Color) =
        (text.compositeOver(background).luminance() + 0.05f) / (background.luminance() + 0.05f)

    @Test fun textIsReadableOnEveryShowColor() {
        for (hue in 0 until 360 step 10) for (saturation in listOf(0.2f, 0.6f, 1f)) for (value in listOf(0.3f, 0.6f, 1f)) {
            val seed = android.graphics.Color.HSVToColor(floatArrayOf(hue.toFloat(), saturation, value))
            val palette = buildVibrantShowPalette(seed, enableArtworkColors = true)
            val name = "hue $hue saturation $saturation value $value"
            assertTrue(name, contrast(palette.onBackdrop, palette.backdrop) >= 4.5f)
            val (light, dark) = listOf(palette.transportSideContent, palette.transportSideContainer)
                .map { it.luminance() + 0.05f }.sortedDescending()
            assertTrue("$name skip buttons", light / dark >= 2.95f)
            assertTrue(name, contrast(palette.onBackdropMuted, palette.backdrop) >= 4.3f)
        }
    }

    @Test fun redShowsKeepTheirColor() {
        val red = buildVibrantShowPalette(0xFFB91C1C.toInt(), enableArtworkColors = true).backdrop
        assertEquals(0.72f, red.red, 0.01f)
    }
}
