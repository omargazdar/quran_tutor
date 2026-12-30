package com.qurantutor.learning.mistakes

import com.google.common.truth.Truth.assertThat
import com.quran.data.model.SuraAyah
import org.junit.Test
import kotlin.time.Instant

class MistakeWordsTest {
  @Test
  fun `pause marks on their own aren't numbered`() {
    // made-up words, with a pause mark after the first
    assertThat("abc \u06D6 def ghi".numberedWords()).containsExactly(
      NumberedWord("abc", 1),
      NumberedWord("\u06D6", null),
      NumberedWord("def", 2),
      NumberedWord("ghi", 3)
    ).inOrder()
  }

  @Test
  fun `only the marked words are marked`() {
    assertThat(wordsToMark(listOf(mistake(2), mistake(5), mistake(2)), wordsOnPage = 9)).containsExactly(2, 5)
  }

  @Test
  fun `a mistake about the ayah marks all of it`() {
    assertThat(wordsToMark(listOf(mistake(2), mistake(null)), wordsOnPage = 9)).isNull()
  }

  @Test
  fun `a page that counts words differently marks the ayah and not another word`() {
    assertThat(wordsToMark(listOf(mistake(2)), wordsOnPage = 10)).isNull()
    assertThat(wordsToMark(listOf(mistake(2)), wordsOnPage = 0)).isNull()
  }

  private fun mistake(word: Int?) = Mistake(
    "id", SuraAyah(1, 1), MistakeKind.WRONG_WORD, Instant.DISTANT_PAST, word?.let { MarkedWord(it, 9) }
  )
}
