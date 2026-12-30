package com.qurantutor.learning.words

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.pages.data.madani.MadaniDataSource
import kotlinx.coroutines.test.runTest
import org.junit.Test

class BundledWordPositionsTest {
  private val positions = BundledWordPositions()

  @Test
  fun `every ayah of the Quran has its words in order`() = runTest {
    val words = (1..PAGES).flatMap { page -> positions.wordsOn(page).map { page to it } }
    val ayahCounts = MadaniDataSource().numberOfAyahsForSuraArray
    val ayahs = ayahCounts.flatMapIndexed { index, count -> (1..count).map { SuraAyah(index + 1, it) } }
    assertThat(words.map { (_, word) -> word.ayah }.distinct()).containsExactlyElementsIn(ayahs).inOrder()
    assertThat(words).hasSize(77_428)

    for ((page, word) in words) {
      assertWithMessage("$page $word").that(word.line).isIn(0..14)
      assertWithMessage("$page $word").that(word.left).isAtLeast(0f)
      assertWithMessage("$page $word").that(word.right).isGreaterThan(word.left)
      assertWithMessage("$page $word").that(word.right).isAtMost(1f)
    }
    words.zipWithNext { (page, word), (nextPage, next) ->
      if (page == nextPage && word.line == next.line) {
        assertWithMessage("$page $word $next").that(next.left).isLessThan(word.left)
        assertWithMessage("$page $word $next").that(next.right).isLessThan(word.right)
      }
    }
  }

  @Test
  fun `a page starts where the newer Madani edition's does`() = runTest {
    // that edition's page list isn't visible here, so this goes by the pages where it differs from the older one
    val older = MadaniDataSource()
    val differing = (1..PAGES).filter { page ->
      val start = SuraAyah(older.suraForPageArray[page - 1], older.ayahForPageArray[page - 1])
      positions.wordsOn(page).first().ayah != start
    }
    assertThat(differing).containsExactly(
      121, 122, 123, 145, 532, 533, 534, 565, 568, 570, 576, 584, 586, 588, 589, 590, 592, 593, 594, 595, 596, 597,
      598, 599, 600
    ).inOrder()
    assertThat(positions.wordsOn(532).first().ayah).isEqualTo(SuraAyah(55, 19))
    assertThat(positions.wordsOn(PAGES + 1)).isEmpty()
  }

  private companion object {
    const val PAGES = 604
  }
}
