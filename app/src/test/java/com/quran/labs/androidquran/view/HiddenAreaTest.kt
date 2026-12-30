package com.quran.labs.androidquran.view

import android.graphics.RectF
import com.google.common.truth.Truth.assertThat
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.base.TestApplication
import com.quran.page.common.data.AyahBounds
import com.qurantutor.learning.reciting.Hiding
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(application = TestApplication::class, sdk = [33])
@RunWith(RobolectricTestRunner::class)
class HiddenAreaTest {
  // a line with the end of 2:6 and the start of 2:7, then one with the rest of 2:7
  private val ayahs = mapOf(
    "2:6" to listOf(AyahBounds(1, 1, 600, 100, 1000, 200)),
    "2:7" to listOf(AyahBounds(1, 2, 0, 100, 590, 200), AyahBounds(2, 1, 0, 240, 1000, 340))
  )

  @Test
  fun `hidden lines leave no gap and go past the edges of the page`() {
    val area = HiddenArea.of(3, Hiding(listOf(3), mapOf(3 to SuraAyah(2, 6)), SuraAyah(2, 7)), ayahs, null)
    val (first, second) = area.hidden
    assertThat(first).isEqualTo(RectF(first.left, 50f, 600f, 240f))
    assertThat(second.top).isEqualTo(220f)
    assertThat(second.right).isGreaterThan(1000f)
    assertThat(first.left).isLessThan(0f)
    assertThat(second.bottom).isEqualTo(352f)
    assertThat(area.blanks).hasSize(2)
  }

  @Test
  fun `nothing is hidden once the page is shown`() {
    val area = HiddenArea.of(3, Hiding(listOf(3), mapOf(3 to SuraAyah(2, 7))), ayahs, null)
    assertThat(area.hidden).isEmpty()
    assertThat(area.blanks).isEmpty()
  }
}
