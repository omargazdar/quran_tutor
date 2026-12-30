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
import com.quran.data.model.bookmark.ReadingBookmarkType
import com.quran.data.model.highlight.HighlightType
import com.quran.labs.androidquran.base.TestApplication
import com.quran.labs.androidquran.ui.helpers.AyahHighlight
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
class MistakeUnderlineTest {
  private val ayah = SuraAyah(1, 1)
  private val word = SingleAyahHighlight(1, 1, 2)
  private val glyphs = PageGlyphsCoords(
    1,
    listOf(
      GlyphCoords(WordGlyph(ayah, 1, 1), 1, RectF(200f, 0f, 300f, 50f)),
      GlyphCoords(WordGlyph(ayah, 2, 2), 1, RectF(100f, 0f, 200f, 50f))
    )
  )

  @Test
  fun `dashes stay under the marked word`() {
    val dashes = draw(HighlightTypes.MISTAKE to word)
    assertThat(dashes.size).isAtLeast(3)
    assertThat(dashes.maxOf { it.right }).isEqualTo(200f)
    assertThat(dashes.minOf { it.left }).isAtLeast(100f)
    assertThat(dashes.minOf { it.top }).isEqualTo(50f)
  }

  @Test
  fun `dashes go below a reading bookmark's line`() {
    val bookmark = HighlightTypes[ReadingBookmarkType.RED] to SingleAyahHighlight(1, 1)
    val drawn = draw(bookmark, HighlightTypes.MISTAKE to word)
    val line = drawn.first()
    assertThat(drawn.drop(1).minOf { it.top }).isGreaterThan(line.bottom)
  }

  private fun draw(vararg highlights: Pair<HighlightType, AyahHighlight>): List<RectF> {
    val drawn = mutableListOf<RectF>()
    val canvas = object : Canvas() {
      override fun drawRect(rect: RectF, paint: Paint) {
        drawn += RectF(rect)
      }

      override fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) {
        drawn += RectF(left, top, right, bottom)
      }
    }
    val drawer = HighlightsDrawer(
      { AyahCoordinates(1, emptyMap(), glyphs) },
      { emptyMap() },
      { TreeMap(highlights.associate { (type, highlight) -> type to setOf(highlight) }) },
      {},
      { false },
      HighlightType.Mode.UNDERLINE, HighlightType.Mode.DASHED_UNDERLINE
    )
    val image = ImageView(ApplicationProvider.getApplicationContext<Application>())
    drawer.draw(PageCoordinates(1, RectF(), emptyList(), emptyList()), canvas, image)
    return drawn
  }
}
