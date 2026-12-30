package com.qurantutor.learning.similar

import com.google.common.truth.Truth.assertThat
import com.quran.data.model.QuranText
import com.quran.data.model.SuraAyah
import com.quran.data.source.UthmaniAyahTextSource
import com.quran.labs.test.FakeSettings
import com.qurantutor.learning.text.ArabicTextStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Test

/** Uses made-up letters rather than ayahs, so no Quran text is typed by hand. */
class DifferingWordsTest {
  private val ayah = SuraAyah(2, 1)
  private val isTextReady = MutableStateFlow(true)

  @Test
  fun `only the words that change are marked`() {
    assertThat(marked("a b c d", "a b x d")).containsExactly(3)
    assertThat(marked("a b c", "a b new c")).isEmpty()
    assertThat(marked("a b new c", "a b c")).containsExactly(3)
    assertThat(marked("a b c", "a b c")).isEmpty()
  }

  @Test
  fun `short ayahs with one word in common are marked`() {
    assertThat(marked("a p q r s", "a x y z")).containsExactly(2, 3, 4, 5)
  }

  @Test
  fun `where long texts part for good only a lookalike or the first word is marked`() {
    // the last letter of a word is all that changes, then the two go their own ways
    assertThat(marked("a b c رسول d e", "a b c رسولا p q r s t u v w")).containsExactly(4)
    assertThat(marked("a b c d e f", "a b c p q r s t u v w")).containsExactly(4)
    // nothing before it is shared, so its first word isn't where they part
    assertThat(marked("p q r s t u a b c", "d e f a b c")).isEmpty()
  }

  @Test
  fun `texts with nothing in common are left alone`() {
    assertThat(marked("a b c", "x y z")).isEmpty()
  }

  @Test
  fun `the most alike ayahs come first when there is too much to mark`() {
    val here = words("a b c d e f g h i j")
    val near = Difference(setOf(3), likeness = 0.9f, from = AyahSpan(9, 1, 1))
    val far = Difference(setOf(5, 6, 7, 8), likeness = 0.5f, from = AyahSpan(3, 1, 1))
    val farther = Difference(setOf(3, 4), likeness = 0.4f, from = AyahSpan(4, 1, 1))
    assertThat(closestDifferences(listOf(farther, far, near), here.size)).containsExactly(3, 4)
  }

  @Test
  fun `each ayah of a passage counts its own words`() {
    val here = words("a b c") + words("\u06DE d e", SuraAyah(2, 2))
    val differences = differences(here, words("a b c x e"), AyahSpan(3, 1, 1))
    assertThat(differences.keys).containsExactly(SuraAyah(2, 2))
    assertThat(differences.getValue(SuraAyah(2, 2)).positions).containsExactly(1)
  }

  @Test
  fun `a refrain is only marked against its own sura`() = runTest {
    val refrain = listOf(1, 3, 5).map { SuraAyah(55, it) to "a b c" }
    val texts = refrain + listOf(SuraAyah(55, 2) to "a b x", SuraAyah(53, 1) to "a z c", SuraAyah(55, 4) to "a b")
    assertThat(find(texts, SimilarAyah(span(55, 1), span(53, 1)))).isEmpty()
    assertThat(find(texts, SimilarAyah(span(55, 1), span(55, 2))))
      .containsExactly(SuraAyah(55, 1), MarkedWords(setOf(3), wordCount = 3))
    assertThat(find(texts, SimilarAyah(span(55, 2), span(53, 1))).keys).containsExactly(SuraAyah(55, 2))
  }

  @Test
  fun `nothing is marked without the Arabic text`() = runTest {
    assertThat(find(emptyList(), SimilarAyah(span(55, 1), span(55, 2)))).isEmpty()
  }

  @Test
  fun `turning the setting off clears the marks`() = runTest {
    val texts = listOf(SuraAyah(55, 1) to "a b c", SuraAyah(55, 2) to "a b x")
    val settings = FakeSettings()
    val marked = finder(texts, listOf(SimilarAyah(span(55, 1), span(55, 2))), settings)
      .between(SuraAyah(55, 1), SuraAyah(55, 1))
      .onEach { if (it.isNotEmpty()) settings.markDifferingWords.value = false }
      .take(3)
      .toList()
    assertThat(marked.map { it.size }).containsExactly(0, 1, 0).inOrder()
  }

  @Test
  fun `marks appear once the Arabic text is there`() = runTest {
    isTextReady.value = false
    val texts = listOf(SuraAyah(55, 1) to "a b c", SuraAyah(55, 2) to "a b x")
    val marked = finder(texts, listOf(SimilarAyah(span(55, 1), span(55, 2))), FakeSettings())
      .between(SuraAyah(55, 1), SuraAyah(55, 1))
      .onEach { isTextReady.value = true }
      .take(2)
      .toList()
    assertThat(marked.map { it.size }).containsExactly(0, 1).inOrder()
  }

  private suspend fun find(texts: List<Pair<SuraAyah, String>>, vararg similar: SimilarAyah) =
    finder(texts, similar.toList(), FakeSettings()).find(SuraAyah(55, 1), SuraAyah(55, 5))

  private fun finder(texts: List<Pair<SuraAyah, String>>, similar: List<SimilarAyah>, settings: FakeSettings) =
    DifferingWords(
      object : SimilarAyahsSource {
        override suspend fun similarTo(start: SuraAyah, end: SuraAyah) = similar.filter { it.here.overlaps(start, end) }
      },
      object : UthmaniAyahTextSource {
        override suspend fun getUthmaniVerses(start: SuraAyah, end: SuraAyah) =
          texts.filter { it.first in start..end }.map { (ayah, text) -> QuranText(ayah.sura, ayah.ayah, text) }
      },
      object : ArabicTextStatus {
        override val isReady = isTextReady
      },
      settings
    )

  private fun span(sura: Int, ayah: Int) = AyahSpan(sura, ayah, ayah)

  @Test
  fun `only words beside each other share a box`() {
    val joined = joinNeighbors(listOf(6f..8f, 0f..2f, 2.5f..4f), gap = 0.5f)
    assertThat(joined).containsExactly(0f..4f, 6f..8f).inOrder()
  }

  private fun marked(here: String, there: String): Set<Int> =
    tellingWords(words(here).map { it.key }, words(there).map { it.key }).map { it + 1 }.toSet()

  private fun words(text: String, ayah: SuraAyah = this.ayah) = numberedWords(ayah, text)
}
