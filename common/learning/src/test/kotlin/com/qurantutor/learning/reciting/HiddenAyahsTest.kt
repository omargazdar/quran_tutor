package com.qurantutor.learning.reciting

import com.google.common.truth.Truth.assertThat
import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.pages.data.madani.MadaniDataSource
import org.junit.Test

/** Page 1 has 1:1 to 1:7, page 2 has 2:1 to 2:5, and page 604 has the last three surahs. */
class HiddenAyahsTest {
  private val hiddenAyahs = HiddenAyahs(QuranInfo(MadaniDataSource()))
  private val hiding get() = hiddenAyahs.hiding.value!!

  @Test
  fun `a page starts hidden and is shown ayah by ayah`() {
    hiddenAyahs.start(listOf(2))
    assertThat(hidden(2, 2, 1..5)).containsExactly(1, 2, 3, 4, 5)
    assertThat(hiding.lastShown).isNull()

    assertThat(hiddenAyahs.showNext()).isTrue()
    assertThat(hiddenAyahs.showNext()).isTrue()
    assertThat(hidden(2, 2, 1..5)).containsExactly(3, 4, 5)
    assertThat(hiding.lastShown).isEqualTo(SuraAyah(2, 2))

    hiddenAyahs.hideLast()
    assertThat(hidden(2, 2, 1..5)).containsExactly(2, 3, 4, 5)
  }

  @Test
  fun `the next page is hidden too, and the one before stays as it was`() {
    hiddenAyahs.start(listOf(2))
    repeat(5) { assertThat(hiddenAyahs.showNext()).isTrue() }
    assertThat(hiding.next).isNull()
    assertThat(hiddenAyahs.showNext()).isFalse()

    hiddenAyahs.onPagesChanged(listOf(3))
    assertThat(hiding.next).isEqualTo(SuraAyah(2, 6))
    assertThat(hiding.lastShown).isNull()
    // nothing of this page is shown, so there's nothing to hide again
    hiddenAyahs.hideLast()
    assertThat(hidden(2, 2, 1..5)).isEmpty()

    hiddenAyahs.onPagesChanged(listOf(2))
    hiddenAyahs.hideLast()
    assertThat(hiding.next).isEqualTo(SuraAyah(2, 5))
  }

  @Test
  fun `a page with several surahs goes through all of them`() {
    hiddenAyahs.start(listOf(604))
    repeat(4) { hiddenAyahs.showNext() }
    assertThat(hiding.next).isEqualTo(SuraAyah(113, 1))
    repeat(11) { assertThat(hiddenAyahs.showNext()).isTrue() }
    assertThat(hiding.lastShown).isEqualTo(SuraAyah(114, 6))
    assertThat(hiddenAyahs.showNext()).isFalse()
  }

  @Test
  fun `two pages side by side are shown in order`() {
    hiddenAyahs.start(listOf(1, 2))
    repeat(7) { hiddenAyahs.showNext() }
    assertThat(hiding.next).isEqualTo(SuraAyah(2, 1))
    hiddenAyahs.showNext()
    assertThat(hiding.lastShown).isEqualTo(SuraAyah(2, 1))
    repeat(2) { hiddenAyahs.hideLast() }
    assertThat(hiding.next).isEqualTo(SuraAyah(1, 7))
  }

  @Test
  fun `starting further down shows only what comes before`() {
    hiddenAyahs.start(listOf(1, 2))
    hiddenAyahs.startFrom(SuraAyah(2, 3))
    assertThat(hiding.next).isEqualTo(SuraAyah(2, 3))
    assertThat(hidden(1, 1, 1..7)).isEmpty()
    assertThat(hidden(2, 2, 1..5)).containsExactly(3, 4, 5)

    hiddenAyahs.startFrom(SuraAyah(1, 1))
    assertThat(hidden(1, 1, 1..7)).hasSize(7)
    assertThat(hidden(2, 2, 1..5)).hasSize(5)
  }

  @Test
  fun `words of the next ayah can be shown one by one`() {
    hiddenAyahs.start(listOf(2))
    hiddenAyahs.showNextWord()
    assertThat(hiding.nextWords).isEqualTo(0)

    hiddenAyahs.onWordCounts(mapOf(SuraAyah(2, 1) to 3))
    repeat(2) { hiddenAyahs.showNextWord() }
    assertThat(hiding.nextWords).isEqualTo(2)
    assertThat(hiding.next).isEqualTo(SuraAyah(2, 1))
    hiddenAyahs.hideLast()
    assertThat(hiding.nextWords).isEqualTo(0)

    // the last word shows the whole ayah
    repeat(3) { hiddenAyahs.showNextWord() }
    assertThat(hiding.lastShown).isEqualTo(SuraAyah(2, 1))
    assertThat(hiding.nextWords).isEqualTo(0)
  }

  @Test
  fun `nothing is hidden once it's stopped`() {
    hiddenAyahs.start(listOf(2))
    hiddenAyahs.stop()
    hiddenAyahs.onPagesChanged(listOf(3))
    assertThat(hiddenAyahs.isOn).isFalse()
    assertThat(hiddenAyahs.showNext()).isFalse()
  }

  private fun hidden(page: Int, sura: Int, ayahs: IntRange): List<Int> =
    ayahs.filter { hiding.isHidden(page, SuraAyah(sura, it)) }
}
