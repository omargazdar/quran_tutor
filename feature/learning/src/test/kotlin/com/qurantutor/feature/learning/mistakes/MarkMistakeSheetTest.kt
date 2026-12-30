package com.qurantutor.feature.learning.mistakes

import android.graphics.Typeface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.google.common.truth.Truth.assertThat
import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.common.ui.core.QuranTheme
import com.quran.labs.androidquran.pages.data.madani.MadaniDataSource
import com.quran.labs.test.FakeMistakesDao
import com.qurantutor.feature.learning.similar.FakeQuranNaming
import com.qurantutor.feature.learning.similar.FakeSimilarAyahs
import com.qurantutor.feature.learning.similar.FakeTextSource
import com.qurantutor.learning.mistakes.MarkedWord
import com.qurantutor.learning.mistakes.Mistake
import com.qurantutor.learning.mistakes.MistakeKind
import com.qurantutor.learning.similar.AyahSpan
import com.qurantutor.learning.similar.SimilarAyah
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Clock

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "en-w400dp-h1600dp")
class MarkMistakeSheetTest {
  @get:Rule val compose = createComposeRule()

  private val ayah = SuraAyah(27, 10)
  private val dao = FakeMistakesDao()
  private val scope = MainScope()
  private val quranInfo = QuranInfo(MadaniDataSource())
  private val undos = mutableListOf<() -> Unit>()

  // made-up words, with a pause mark after the first
  private val texts = FakeTextSource(ayah to "one \u06D6 two three", SuraAyah(28, 31) to "four five")

  @After
  fun tearDown() = scope.cancel()

  @Test
  fun `one tap marks the whole ayah, which can be undone`() {
    show()
    compose.onNodeWithText("Forgot").performClick()
    compose.runOnIdle {
      val mistake = dao.mistakes.value.single()
      assertThat(mistake.ayah).isEqualTo(ayah)
      assertThat(mistake.kind).isEqualTo(MistakeKind.FORGOT)
      assertThat(mistake.word).isNull()
      undos.single()()
    }
    compose.runOnIdle { assertThat(dao.mistakes.value).isEmpty() }
  }

  @Test
  fun `a tapped word is counted without pause marks`() {
    show()
    compose.onNodeWithText("three").performClick()
    compose.onNodeWithText("two").performClick()
    compose.onNodeWithText("Wrong vowel").performClick()
    compose.runOnIdle { assertThat(dao.mistakes.value.single().word).isEqualTo(MarkedWord(2, 3)) }
  }

  @Test
  fun `a jump goes to the matching ayah of a similar passage`() {
    show(SimilarAyah(AyahSpan(27, 9, 10), AyahSpan(28, 30, 31)))
    compose.onNodeWithText("Jumped to a similar ayah").performClick()
    compose.onNodeWithText("four five").assertIsDisplayed()
    compose.onNodeWithText("Sura 28, 31").performClick()
    compose.runOnIdle {
      val mistake = dao.mistakes.value.single()
      assertThat(mistake.kind).isEqualTo(MistakeKind.JUMPED)
      assertThat(mistake.jumpedTo).isEqualTo(SuraAyah(28, 31))
    }
  }

  @Test
  fun `a jump can go to an ayah that's searched for`() {
    show()
    compose.onNodeWithText("Jumped to a similar ayah").performClick()
    compose.onNode(hasSetTextAction()).performTextInput("28:31")
    // the search waits for a pause in typing
    compose.waitUntil(5_000) {
      compose.onAllNodesWithText("Sura 28, 31").fetchSemanticsNodes().isNotEmpty()
    }
    compose.onNodeWithText("Sura 28, 31").performClick()
    compose.runOnIdle { assertThat(dao.mistakes.value.single().jumpedTo).isEqualTo(SuraAyah(28, 31)) }
  }

  @Test
  fun `a jump can be marked without knowing where`() {
    show()
    compose.onNodeWithText("Jumped to a similar ayah").performClick()
    compose.onNodeWithText("I'm not sure where").performClick()
    compose.runOnIdle {
      val mistake = dao.mistakes.value.single()
      assertThat(mistake.kind).isEqualTo(MistakeKind.JUMPED)
      assertThat(mistake.jumpedTo).isNull()
    }
  }

  @Test
  fun `an earlier mistake can be cleared`() {
    dao.mistakes.value = listOf(Mistake("a", ayah, MistakeKind.FORGOT, Clock.System.now()))
    show()
    compose.onNodeWithText("Marked before").assertIsDisplayed()
    compose.onNodeWithContentDescription("Options").performClick()
    compose.onNodeWithText("I know it now").performClick()
    compose.runOnIdle { assertThat(dao.cleared.value).containsExactly("a") }
    compose.onNodeWithText("Marked before").assertDoesNotExist()
  }

  @Test
  fun `a mistake that can't be saved says so and can be tried again`() {
    dao.isStorageFull = true
    show()
    compose.onNodeWithText("Forgot").performClick()
    compose.onNodeWithText("That couldn't be saved.", substring = true).assertIsDisplayed()
    compose.runOnIdle {
      assertThat(undos).isEmpty()
      dao.isStorageFull = false
    }
    compose.onNodeWithText("Forgot").performClick()
    compose.runOnIdle { assertThat(dao.mistakes.value).hasSize(1) }
  }

  private fun show(vararg similar: SimilarAyah) {
    val presenter = MarkMistakePresenter(
      ayah = ayah,
      mistakesDao = dao,
      textSource = texts,
      similarAyahs = FakeSimilarAyahs(*similar),
      finder = AyahFinder(quranInfo) { emptyList() },
      surasNamed = { emptyList() },
      scope = scope,
      onMarked = { undos += it }
    )
    compose.setContent {
      QuranTheme { MarkMistakeSheet(presenter.present(), FakeQuranNaming, quranInfo, Typeface.DEFAULT) }
    }
  }
}
