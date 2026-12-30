package com.qurantutor.feature.learning.similar

import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.common.ui.core.QuranTheme
import com.qurantutor.learning.similar.AyahSpan
import com.qurantutor.learning.similar.ComparedWord
import com.qurantutor.learning.similar.WordMatch
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "en-w400dp-h1200dp")
class SimilarAyahsContentTest {
  @get:Rule val compose = createComposeRule()

  private val wentTo = mutableListOf<AyahSpan>()
  private val selected = mutableListOf<SuraAyah>()
  private var downloads = 0

  private val here = passage(ayah(27, 10), "same" to WordMatch.SAME, "here" to WordMatch.DIFFERENT)
  private val there = passage(ayah(28, 31), "same" to WordMatch.SAME, "there" to WordMatch.DIFFERENT)
  private val loaded = SimilarAyahsState.Loaded(
    start = SuraAyah(27, 10),
    end = SuraAyah(27, 10),
    comparisons = persistentListOf(AyahComparison(here, there)),
    identical = persistentListOf(),
    othersOnPage = persistentListOf()
  )

  @Test
  fun `the only similar ayah opens side by side with this one`() {
    show(loaded)
    compose.onNodeWithText("Sura 28, 31").assertIsDisplayed()
    compose.onNodeWithText("same there").assertIsDisplayed()
    compose.onNodeWithText("same here").assertIsDisplayed()

    compose.onNodeWithText("Hide comparison").performClick()
    compose.onNodeWithText("same here").assertDoesNotExist()

    compose.onNodeWithText("Go to ayah").performClick()
    compose.runOnIdle { assertThat(wentTo).containsExactly(ayah(28, 31)) }
  }

  @Test
  fun `two similar ayahs can be compared with this one`() {
    val hereAgain = passage(ayah(27, 10), "same" to WordMatch.DIFFERENT, "here" to WordMatch.SAME)
    val others = listOf(there, there.copy(span = ayah(20, 14)), there.copy(span = ayah(7, 144)))
    val comparisons = others.mapIndexed { index, other -> AyahComparison(if (index == 1) hereAgain else here, other) }
    show(loaded.copy(comparisons = comparisons.toImmutableList()))
    compose.onNodeWithText("same here").assertDoesNotExist()

    compose.onAllNodesWithText("Compare")[0].performClick()
    compose.onNodeWithText("same here").assertIsDisplayed()
    compose.onAllNodesWithText("Compare this too")[0].performClick()
    compose.onAllNodesWithText("Remove").assertCountEquals(2)
    compose.onAllNodesWithText("same there").assertCountEquals(3)
    // three is the most
    compose.onNodeWithText("Compare this too").assertDoesNotExist()

    compose.onAllNodesWithText("Remove")[0].performClick()
    compose.onNodeWithText("Hide comparison").assertIsDisplayed()
    compose.onAllNodesWithText("Compare this too").assertCountEquals(2)
  }

  @Test
  fun `a word is marked if it differs from either of the others`() {
    val hereAgain = passage(ayah(27, 10), "same" to WordMatch.UNRELATED, "here" to WordMatch.SAME)
    val chosen = listOf(AyahComparison(here, there), AyahComparison(hereAgain, there.copy(span = ayah(20, 14))))
    val stacked = chosen.stacked()
    assertThat(stacked.map { it.span }).containsExactly(ayah(27, 10), ayah(28, 31), ayah(20, 14)).inOrder()
    assertThat(stacked.first().verses.single().words.map { it.match })
      .containsExactly(WordMatch.UNRELATED, WordMatch.DIFFERENT).inOrder()
  }

  @Test
  fun `only similar ayahs of the same passage are compared together`() {
    val first = AyahComparison(here, there)
    val ofLongerPassage = AyahComparison(here.copy(span = AyahSpan(27, 10, 11)), there.copy(span = ayah(20, 14)))
    assertThat(listOf(first).canAdd(ofLongerPassage)).isFalse()
    assertThat(listOf(first).canAdd(first)).isFalse()
    assertThat(emptyList<AyahComparison>().canAdd(ofLongerPassage)).isTrue()
  }

  @Test
  fun `same wording and other ayahs of the page can be tapped`() {
    show(
      loaded.copy(
        comparisons = persistentListOf(),
        identical = persistentListOf(AyahSpan(26, 5, 6)),
        othersOnPage = persistentListOf(SuraAyah(27, 8))
      )
    )
    compose.onNodeWithText("Sura 26, 5–6").performClick()
    compose.onNodeWithText("Sura 27, 8").performClick()
    compose.runOnIdle {
      assertThat(wentTo).containsExactly(AyahSpan(26, 5, 6))
      assertThat(selected).containsExactly(SuraAyah(27, 8))
    }
  }

  @Test
  fun `an ayah without similar ones says so`() {
    show(loaded.copy(comparisons = persistentListOf()))
    compose.onNodeWithText("No similar ayahs are listed for this one.").assertIsDisplayed()
  }

  @Test
  fun `missing text offers the download`() {
    show(SimilarAyahsState.MissingText)
    compose.onNodeWithText("Download").performClick()
    compose.runOnIdle { assertThat(downloads).isEqualTo(1) }
  }

  @Test
  fun `only the words that differ are highlighted`() {
    val text = here.styledText(differentColor = Color.Red, unrelatedColor = Color.Gray)
    assertThat(text.text).isEqualTo("same here")
    val style = text.spanStyles.single()
    assertThat(text.text.substring(style.start, style.end)).isEqualTo("here")
    assertThat(style.item.color).isEqualTo(Color.Red)
  }

  private fun show(state: SimilarAyahsState) {
    compose.setContent {
      QuranTheme {
        SimilarAyahsContent(
          state = state,
          quranNaming = FakeQuranNaming,
          mushafTypeface = Typeface.DEFAULT,
          onGoTo = { wentTo += it },
          onSelect = { selected += it },
          onDownloadText = { downloads++ }
        )
      }
    }
  }

  private fun passage(span: AyahSpan, vararg words: Pair<String, WordMatch>) = ComparedPassage(
    span = span,
    verses = persistentListOf(
      ComparedVerse(span.firstAyah, words.map { (text, match) -> ComparedWord(text, match) }.toImmutableList())
    )
  )
}
