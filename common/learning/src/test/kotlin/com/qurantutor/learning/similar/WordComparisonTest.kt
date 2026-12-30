package com.qurantutor.learning.similar

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Uses made-up letters rather than ayahs, so no Quran text is typed by hand. */
class WordComparisonTest {
  @Test
  fun `a changed word is different on both sides`() {
    val result = compareWords("a b c d", "a b x d")
    assertThat(result.first.different()).containsExactly("c")
    assertThat(result.second.different()).containsExactly("x")
    assertThat(result.isIdentical).isFalse()
  }

  @Test
  fun `an added word is different on its own side only`() {
    val result = compareWords("a b c", "a b new c")
    assertThat(result.first.different()).isEmpty()
    assertThat(result.second.different()).containsExactly("new")
    assertThat(result.isIdentical).isFalse()
  }

  @Test
  fun `a different ending stands out`() {
    val result = compareWords("a b c d", "a b x y")
    assertThat(result.second.different()).containsExactly("x", "y").inOrder()
  }

  @Test
  fun `swapped words are not hidden`() {
    val result = compareWords("a b c d e", "a c b d e")
    assertThat(result.first.different()).hasSize(1)
    assertThat(result.second.different()).hasSize(1)
  }

  @Test
  fun `only words near a shared phrase of long texts are marked`() {
    val result = compareWords("p q r 1 2 3 4 5 6 7 8 z", "9 10 11 12 13 14 p q r 15 16 17 18 19 z")
    assertThat(result.first.different()).containsExactly("1", "2", "3").inOrder()
    assertThat(result.second.different()).containsExactly("12", "13", "14", "15", "16", "17").inOrder()
    assertThat(result.first.last()).isEqualTo(ComparedWord("z", WordMatch.UNRELATED))
  }

  @Test
  fun `one shared word is enough to compare very short texts`() {
    val result = compareWords("a p q r s", "a x y z")
    assertThat(result.first.different()).containsExactly("p", "q", "r", "s").inOrder()
    assertThat(result.second.different()).containsExactly("x", "y", "z").inOrder()
  }

  @Test
  fun `texts with nothing in common are left unmarked`() {
    val result = compareWords("a b c", "x y z")
    assertThat((result.first + result.second).map { it.match }.toSet()).containsExactly(WordMatch.UNRELATED)
  }

  @Test
  fun `pause marks don't count and stay in the text`() {
    val result = compareWords("ا\u06DA ب \u06D6 ج", "ا ب\u06D7 ج")
    assertThat(result.isIdentical).isTrue()
    assertThat(result.first.map { it.text }).containsExactly("ا\u06DA", "ب", "\u06D6", "ج").inOrder()
  }

  @Test
  fun `vowels count`() {
    assertThat(compareWords("ب\u064E", "ب\u0650").isIdentical).isFalse()
    assertThat(compareWords("ا ب\u064B", "ا ب\u064C").isIdentical).isFalse()
  }

  @Test
  fun `how a word joins its neighbours doesn't count`() {
    // madd before a hamza, both shapes of tanween, shadda from the word before, and the sukun
    assertThat("ى\u0670\u0653".comparisonKey()).isEqualTo("ى\u0670".comparisonKey())
    assertThat("ب\u08F0".comparisonKey()).isEqualTo("ب\u064B".comparisonKey())
    assertThat("م\u0651\u0650ن".comparisonKey()).isEqualTo("م\u0650ن\u06E1".comparisonKey())
    assertThat("م\u0650\u0651ن".comparisonKey()).isEqualTo("م\u0650ن".comparisonKey())
    assertThat("ه\u0650\u06E6".comparisonKey()).isEqualTo("ه\u0650".comparisonKey())
    // but a shadda inside the word does
    assertThat("كذ\u0651ب".comparisonKey()).isNotEqualTo("كذب".comparisonKey())
  }

  private fun List<ComparedWord>.different() = filter { it.match == WordMatch.DIFFERENT }.map { it.text }
}
