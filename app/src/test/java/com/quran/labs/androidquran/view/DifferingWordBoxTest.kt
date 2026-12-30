package com.quran.labs.androidquran.view

import android.app.Application
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.widget.ImageView
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.quran.data.model.AyahGlyph.WordGlyph
import com.quran.data.model.SuraAyah
import com.quran.data.model.highlight.HighlightType
import com.quran.labs.androidquran.base.TestApplication
import com.quran.labs.androidquran.ui.helpers.AyahHighlight.SingleAyahHighlight
import com.quran.labs.androidquran.ui.helpers.HighlightTypes
import com.quran.page.common.data.AyahCoordinates
import com.quran.page.common.data.PageCoordinates
import com.quran.page.common.data.coordinates.GlyphCoords
import com.quran.page.common.data.coordinates.PageGlyphsCoords
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.TreeMap

@Config(application = TestApplication::class, sdk = [33], qualifiers = "mdpi")
@RunWith(RobolectricTestRunner::class)
class DifferingWordBoxTest {
  private val ayah = SuraAyah(1, 1)
  private val glyphs = PageGlyphsCoords(
    1,
    listOf(
      GlyphCoords(WordGlyph(ayah, 1, 1), 1, RectF(300f, 0f, 400f, 50f)),
      GlyphCoords(WordGlyph(ayah, 2, 2), 1, RectF(200f, 5f, 300f, 45f)),
      GlyphCoords(WordGlyph(ayah, 3, 3), 1, RectF(100f, 0f, 200f, 50f)),
      GlyphCoords(WordGlyph(ayah, 4, 4), 2, RectF(300f, 50f, 400f, 100f))
    )
  )

  @Test
  fun `words beside each other share a box and others have their own`() {
    assertThat(boxes(1, 2)).containsExactly(RectF(200.5f, 0.5f, 399.5f, 49.5f))
    assertThat(boxes(1, 3)).hasSize(2)
    assertThat(boxes(1, 4)).hasSize(2)
  }

  private fun boxes(vararg words: Int): Set<RectF> {
    val drawn = mutableSetOf<RectF>()
    val canvas = object : Canvas() {
      override fun drawRoundRect(rect: RectF, rx: Float, ry: Float, paint: Paint) {
        drawn += RectF(rect)
      }
    }
    val highlights = words.map { SingleAyahHighlight(1, 1, it) }.toSet()
    val drawer = HighlightsDrawer(
      { AyahCoordinates(1, emptyMap(), glyphs) },
      { emptyMap() },
      { TreeMap(mapOf(HighlightTypes.DIFFERING_WORD to highlights)) },
      {},
      { false },
      HighlightType.Mode.WORD_BOX
    )
    val image = ImageView(ApplicationProvider.getApplicationContext<Application>())
    drawer.draw(PageCoordinates(1, RectF(), emptyList(), emptyList()), canvas, image)
    return drawn
  }
}
