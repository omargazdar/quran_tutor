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
  fun `a page starts and ends where the app's own pages do`() = runTest {
    val data = MadaniDataSource()
    for (page in 1..PAGES) {
      assertWithMessage("page $page").that(positions.wordsOn(page).first().ayah)
        .isEqualTo(SuraAyah(data.suraForPageArray[page - 1], data.ayahForPageArray[page - 1]))
    }
    assertThat(positions.wordsOn(PAGES + 1)).isEmpty()
  }

  private companion object {
    const val PAGES = 604
  }
}
