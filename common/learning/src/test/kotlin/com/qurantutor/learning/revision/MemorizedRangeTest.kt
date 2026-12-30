package com.qurantutor.learning.revision

import com.google.common.truth.Truth.assertThat
import com.quran.data.core.QuranInfo
import com.quran.labs.androidquran.pages.data.madani.MadaniDataSource
import com.qurantutor.learning.similar.AyahSpan
import org.junit.Test
import kotlin.time.Instant

class MemorizedRangeTest {
  private val quranInfo = QuranInfo(MadaniDataSource())
  private val old = Instant.fromEpochSeconds(1)
  private val now = Instant.fromEpochSeconds(2)

  @Test
  fun `adding around a range keeps the date it had`() {
    val ranges = listOf(MemorizedRange(AyahSpan(2, 10, 20), old, isNew = false))
      .adding(listOf(AyahSpan(2, 1, 30)), now, isNew = true)
    assertThat(ranges).containsExactly(
      MemorizedRange(AyahSpan(2, 1, 9), now, isNew = true),
      MemorizedRange(AyahSpan(2, 10, 20), old, isNew = false),
      MemorizedRange(AyahSpan(2, 21, 30), now, isNew = true)
    ).inOrder()
  }

  @Test
  fun `removing the middle leaves both ends`() {
    val ranges = listOf(MemorizedRange(AyahSpan(2, 1, 30), old, isNew = false)).removing(listOf(AyahSpan(2, 10, 20)))
    assertThat(ranges.map { it.span }).containsExactly(AyahSpan(2, 1, 9), AyahSpan(2, 21, 30)).inOrder()
  }

  @Test
  fun `coverage tells part from all`() {
    val ranges = emptyList<MemorizedRange>().adding(quranInfo.spansOfJuz(30), now, isNew = false)
    assertThat(ranges.coverageOf(quranInfo.spansOfJuz(30))).isEqualTo(Coverage.ALL)
    assertThat(ranges.coverageOf(quranInfo.spansOfJuz(29))).isEqualTo(Coverage.NONE)
    assertThat(ranges.coverageOf(quranInfo.spansOfPages(581, 582))).isEqualTo(Coverage.PART)
  }

  @Test
  fun `the juz and the pages each make up the whole Quran`() {
    val whole = (1..SURA_COUNT).map { quranInfo.spanOfSura(it) }.flatMap { it.ayahs() }
    assertThat(whole).hasSize(6236)
    assertThat((1..JUZ_COUNT).flatMap { quranInfo.spansOfJuz(it) }.flatMap { it.ayahs() }).isEqualTo(whole)
    assertThat((1..604).flatMap { quranInfo.spansOfPages(it, it) }.flatMap { it.ayahs() }).isEqualTo(whole)
    assertThat(quranInfo.spansOfPages(1, 604).flatMap { it.ayahs() }).isEqualTo(whole)
  }

  private fun AyahSpan.ayahs() = (firstAyah..lastAyah).map { sura to it }
}
