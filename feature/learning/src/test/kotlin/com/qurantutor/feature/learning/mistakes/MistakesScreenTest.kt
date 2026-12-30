package com.qurantutor.feature.learning.mistakes

import android.graphics.Typeface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.common.ui.core.QuranTheme
import com.quran.labs.test.FakeMistakesDao
import com.qurantutor.feature.learning.similar.FakeQuranNaming
import com.qurantutor.feature.learning.similar.FakeTextSource
import com.qurantutor.learning.mistakes.MarkedWord
import com.qurantutor.learning.mistakes.Mistake
import com.qurantutor.learning.mistakes.MistakeKind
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
@Config(sdk = [33], qualifiers = "en-w400dp-h1200dp")
class MistakesScreenTest {
  @get:Rule val compose = createComposeRule()

  private val dao = FakeMistakesDao()
  private val scope = MainScope()
  private val opened = mutableListOf<SuraAyah>()

  // made-up words
  private val texts = FakeTextSource(SuraAyah(2, 5) to "one two three", SuraAyah(27, 10) to "four five")
  private val word =
    Mistake("a", SuraAyah(2, 5), MistakeKind.WRONG_WORD, Clock.System.now(), word = MarkedWord(2, 3))
  private val jump =
    Mistake("b", SuraAyah(27, 10), MistakeKind.JUMPED, Clock.System.now(), jumpedTo = SuraAyah(28, 31))

  @After
  fun tearDown() = scope.cancel()

  @Test
  fun `mistakes are grouped by surah in the order of the Quran`() {
    dao.mistakes.value = listOf(jump, word)
    show()
    val first = compose.onNodeWithText("Sura 2").getUnclippedBoundsInRoot().top
    val second = compose.onNodeWithText("Sura 27").getUnclippedBoundsInRoot().top
    assertThat(first.value).isLessThan(second.value)
    compose.onNodeWithText("two").assertIsDisplayed()
    compose.onNodeWithText("four five").assertIsDisplayed()

    compose.onNodeWithText("Jumped to Sura 28, 31").performClick()
    compose.runOnIdle { assertThat(opened).containsExactly(SuraAyah(27, 10)) }
  }

  @Test
  fun `a deleted mistake can be brought back`() {
    dao.mistakes.value = listOf(word)
    show()
    compose.onNodeWithContentDescription("Options").performClick()
    compose.onNodeWithText("Delete").performClick()
    compose.onNodeWithText("Mistake deleted").assertIsDisplayed()
    compose.runOnIdle { assertThat(dao.mistakes.value).isEmpty() }

    compose.onNodeWithText("Undo").performClick()
    compose.runOnIdle { assertThat(dao.mistakes.value).containsExactly(word) }
  }

  @Test
  fun `an empty list explains how to mark one`() {
    show()
    compose.onNodeWithText("Nothing marked yet.", substring = true).assertIsDisplayed()
  }

  private fun show() {
    val presenter = MistakesPresenter(dao, texts, scope)
    compose.setContent {
      QuranTheme {
        MistakesScreen(presenter.present(), FakeQuranNaming, Typeface.DEFAULT, { opened += it }, onBack = {})
      }
    }
  }
}
