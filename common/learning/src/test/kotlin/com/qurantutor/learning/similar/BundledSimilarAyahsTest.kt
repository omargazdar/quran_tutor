package com.qurantutor.learning.similar

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.pages.data.madani.MadaniDataSource
import kotlinx.coroutines.test.runTest
import org.junit.Test

class BundledSimilarAyahsTest {
  private val source = BundledSimilarAyahs()

  @Test
  fun `every reference is a real ayah`() = runTest {
    val ayahCounts = MadaniDataSource().numberOfAyahsForSuraArray
    val spans = all().flatMap { listOf(it.here, it.there) }
    assertThat(spans.size).isGreaterThan(2_000)
    for (span in spans) {
      assertWithMessage("$span").that(span.sura).isIn(1..114)
      assertWithMessage("$span").that(span.firstAyah).isAtLeast(1)
      assertWithMessage("$span").that(span.lastAyah).isIn(span.firstAyah..ayahCounts[span.sura - 1])
    }
  }

  @Test
  fun `every link works from both sides and appears once`() = runTest {
    val similar = all()
    assertThat(similar).containsNoDuplicates()
    assertThat(similar.map { it.copy(here = it.there, there = it.here) }).containsExactlyElementsIn(similar)
    assertThat(similar.filter { it.here == it.there }).isEmpty()
  }

  @Test
  fun `known pairs in Ash-Shuara, An-Naml and Al-Qasas are linked`() = runTest {
    assertThat(similarTo(27, 10)).contains(ayah(28, 31))
    assertThat(similarTo(28, 31)).contains(ayah(27, 10))
    assertThat(similarTo(26, 173)).contains(ayah(27, 58))
    assertThat(similarTo(27, 7)).contains(ayah(28, 29))
    assertThat(similarTo(27, 12)).contains(ayah(28, 32))
  }

  @Test
  fun `the places of a refrain are not similar to each other`() = runTest {
    // Ar-Rahman, Al-Mursalat, Al-Qamar and Ash-Shuara
    assertThat(similarTo(55, 16)).isEmpty()
    assertThat(similarTo(77, 19)).isEmpty()
    assertThat(similarTo(54, 22)).isEmpty()
    assertThat(similarTo(26, 67)).isEmpty()
  }

  @Test
  fun `ayahs at the same point of a story are linked`() = runTest {
    // Musa and Harun are sent to Pharaoh, and the staff is thrown
    assertThat(similarTo(26, 16)).contains(ayah(20, 47))
    assertThat(similarTo(26, 45)).contains(AyahSpan(7, 117, 118))
  }

  @Test
  fun `candidates stay out until a reviewer approves them`() = runTest {
    assertThat(similarTo(6, 152)).doesNotContain(ayah(6, 151))
    assertThat(similarTo(19, 8)).doesNotContain(ayah(3, 40))
    assertThat(similarTo(55, 52)).doesNotContain(ayah(55, 68))
  }

  @Test
  fun `any ayah of a longer passage finds the passage it resembles`() = runTest {
    val passage = AyahSpan(2, 122, 123)
    assertThat(similarTo(2, 47)).contains(passage)
    assertThat(similarTo(2, 48)).contains(passage)
  }

  @Test
  fun `a selection across suras finds what is similar to each ayah in it`() = runTest {
    val similar = source.similarTo(SuraAyah(26, 200), SuraAyah(27, 5))
    assertThat(similar.map { it.here.sura }.toSet()).containsExactly(26, 27)
    assertThat(similar.filter { it.here.sura == 27 }.maxOf { it.here.firstAyah }).isAtMost(5)
  }

  @Test
  fun `lines are read with ranges and the mark for what follows`() {
    assertThat(parseSimilarAyahs(listOf("2:47-48 2:122-123 n", ""))).containsExactly(
      SimilarAyah(AyahSpan(2, 47, 48), AyahSpan(2, 122, 123), true),
      SimilarAyah(AyahSpan(2, 122, 123), AyahSpan(2, 47, 48), true)
    ).inOrder()
  }

  private suspend fun all() = source.similarTo(SuraAyah(1, 1), SuraAyah(114, 6))

  private suspend fun similarTo(sura: Int, ayah: Int) =
    source.similarTo(SuraAyah(sura, ayah), SuraAyah(sura, ayah)).map { it.there }

  private fun ayah(sura: Int, ayah: Int) = AyahSpan(sura, ayah, ayah)
}
