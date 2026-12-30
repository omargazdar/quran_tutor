package com.qurantutor.feature.learning.mistakes

import com.google.common.truth.Truth.assertThat
import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.pages.data.madani.MadaniDataSource
import kotlinx.coroutines.test.runTest
import org.junit.Test

class AyahFinderTest {
  private val searches = mutableListOf<String>()
  private val finder = AyahFinder(QuranInfo(MadaniDataSource())) { text ->
    searches += text
    listOf(SuraAyah(2, 5), SuraAyah(2, 5), SuraAyah(31, 5))
  }

  @Test
  fun `numbers go straight to an ayah`() = runTest {
    for (query in listOf("28:31", " 28 31 ", "28 : 31", "\u0662\u0668:\u0663\u0661")) {
      assertThat(find(query)).isEqualTo(FoundPlaces(ayahs = listOf(SuraAyah(28, 31))))
    }
  }

  @Test
  fun `an ayah that doesn't exist isn't found`() = runTest {
    for (query in listOf("28:89", "28:0", "115:1", "0:1", "115", "naml 94")) {
      assertThat(find(query).isEmpty).isTrue()
    }
  }

  @Test
  fun `a surah's number asks for the ayah`() = runTest {
    assertThat(find("28")).isEqualTo(FoundPlaces(needsAyahOf = 28))
    assertThat(find("28:")).isEqualTo(FoundPlaces(needsAyahOf = 28))
  }

  @Test
  fun `a surah's name works with and without an ayah`() = runTest {
    assertThat(find("naml")).isEqualTo(FoundPlaces(suras = listOf(27)))
    assertThat(find("naml 10")).isEqualTo(FoundPlaces(ayahs = listOf(SuraAyah(27, 10))))
    assertThat(find("naml: 10")).isEqualTo(FoundPlaces(ayahs = listOf(SuraAyah(27, 10))))
  }

  @Test
  fun `only a few Arabic letters or more search the text`() = runTest {
    // letters in alphabetical order, not words
    assertThat(find("\u0628\u062A").ayahs).isEmpty()
    assertThat(find("abc").ayahs).isEmpty()
    assertThat(searches).isEmpty()

    assertThat(find("\u0628\u062A\u062B").ayahs).containsExactly(SuraAyah(2, 5), SuraAyah(31, 5)).inOrder()
  }

  private suspend fun find(query: String) =
    finder.find(query) { name -> if (name == "naml") listOf(27) else emptyList() }
}
