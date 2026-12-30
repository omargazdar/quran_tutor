package com.qurantutor.feature.learning.similar

import com.google.common.truth.Truth.assertThat
import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.pages.data.madani.MadaniDataSource
import com.qurantutor.learning.similar.AyahSpan
import com.qurantutor.learning.similar.SimilarAyah
import com.qurantutor.learning.similar.WordMatch
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SimilarAyahsLoaderTest {
  private val quranInfo = QuranInfo(MadaniDataSource())
  private val naml = SuraAyah(27, 10)

  @Test
  fun `different wording is compared and the same wording is only listed`() = runTest {
    val state = load(
      FakeSimilarAyahs(
        SimilarAyah(ayah(27, 10), ayah(26, 5)),
        SimilarAyah(ayah(27, 10), ayah(28, 31))
      ),
      FakeTextSource(naml to "a b c", SuraAyah(26, 5) to "a b c", SuraAyah(28, 31) to "a b x")
    )
    assertThat(state.identical).containsExactly(ayah(26, 5))
    val comparison = state.comparisons.single()
    assertThat(comparison.there.span).isEqualTo(ayah(28, 31))
    assertThat(comparison.here.different()).containsExactly("c")
    assertThat(comparison.there.different()).containsExactly("x")
    assertThat(comparison.there.following).isNull()
  }

  @Test
  fun `the next ayah is shown when that is what gets confused`() = runTest {
    val state = load(
      FakeSimilarAyahs(SimilarAyah(ayah(27, 10), ayah(28, 88), isAboutWhatFollows = true)),
      FakeTextSource(naml to "a b", SuraAyah(27, 11) to "next", SuraAyah(28, 88) to "a b", SuraAyah(29, 1) to "other")
    )
    assertThat(state.identical).isEmpty()
    val comparison = state.comparisons.single()
    assertThat(comparison.here.following).isEqualTo("next")
    // 28:88 ends its sura
    assertThat(comparison.there.following).isNull()
  }

  @Test
  fun `a passage keeps the words of each ayah apart`() = runTest {
    val state = load(
      FakeSimilarAyahs(SimilarAyah(AyahSpan(27, 10, 11), ayah(28, 31))),
      FakeTextSource(naml to "a b", SuraAyah(27, 11) to "c d e", SuraAyah(28, 31) to "a b c d x")
    )
    val here = state.comparisons.single().here
    assertThat(here.verses.map { verse -> verse.ayah to verse.words.map { it.text } })
      .containsExactly(10 to listOf("a", "b"), 11 to listOf("c", "d", "e")).inOrder()
  }

  @Test
  fun `other ayahs of the page with similar ones are offered`() = runTest {
    val state = load(
      FakeSimilarAyahs(
        SimilarAyah(ayah(27, 8), ayah(28, 30)),
        SimilarAyah(ayah(27, 8), ayah(28, 31)),
        SimilarAyah(ayah(27, 60), ayah(28, 31))
      ),
      FakeTextSource()
    )
    assertThat(state.comparisons).isEmpty()
    assertThat(state.othersOnPage).containsExactly(SuraAyah(27, 8))
  }

  @Test
  fun `nothing is shown if any ayah's text is missing`() = runTest {
    val loader = SimilarAyahsLoader(
      FakeSimilarAyahs(SimilarAyah(ayah(27, 10), AyahSpan(28, 31, 32))),
      FakeTextSource(naml to "a", SuraAyah(28, 31) to "a"),
      quranInfo
    )
    assertThat(loader.load(naml, naml)).isEqualTo(SimilarAyahsState.MissingText)
  }

  private suspend fun load(similar: FakeSimilarAyahs, text: FakeTextSource) =
    SimilarAyahsLoader(similar, text, quranInfo).load(naml, naml) as SimilarAyahsState.Loaded

  private fun ComparedPassage.different() =
    verses.flatMap { it.words }.filter { it.match == WordMatch.DIFFERENT }.map { it.text }
}
