package com.qurantutor.feature.learning.progress

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.google.common.truth.Truth.assertThat
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.common.ui.core.QuranTheme
import com.qurantutor.feature.learning.similar.FakeQuranNaming
import com.qurantutor.learning.progress.ConfusedPair
import com.qurantutor.learning.progress.MistakeWeek
import com.qurantutor.learning.progress.PageProgress
import com.qurantutor.learning.progress.Progress
import com.qurantutor.learning.progress.Strength
import com.qurantutor.learning.revision.RevisionPlan
import com.qurantutor.learning.similar.AyahSpan
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "en-w400dp-h1200dp")
class LearningScreenTest {
  @get:Rule val compose = createComposeRule()

  private val actions = RecordingActions()
  private val weakPage = PageProgress(
    page = 604,
    juz = 30,
    ayahs = mapOf(
      SuraAyah(112, 1) to Strength.WEAK,
      SuraAyah(112, 2) to Strength.WEAK,
      SuraAyah(112, 4) to Strength.WEAK,
      SuraAyah(113, 1) to Strength.STRONG
    ),
    mistakes = 3
  )
  private val progress = Progress(
    pages = listOf(PageProgress(1, 1, emptyMap(), 0), PageProgress(603, 30, emptyMap(), 0), weakPage),
    weakAyahs = weakPage.ayahs.keys.take(3),
    confusedPairs = listOf(ConfusedPair(SuraAyah(27, 10), SuraAyah(28, 31), 2)),
    weeks = List(8) { MistakeWeek(it * 7L, it) }
  )

  @Test
  fun `the map opens a juz into its pages, and a page says what's weak`() {
    show(progress)
    compose.onNodeWithText("Juz 1").assertDoesNotExist()
    compose.onNodeWithContentDescription("Page 604, Weak").assertDoesNotExist()
    compose.onNodeWithText("Juz 30", substring = true).performClick()
    compose.onNodeWithContentDescription("Page 603, Not memorized").assertIsDisplayed()
    compose.onNodeWithContentDescription("Page 604, Weak").assertIsDisplayed()
  }

  @Test
  fun `a page's weak ayahs are named, and it can be revised or opened`() {
    var revised = 0
    var opened = 0
    compose.setContent {
      QuranTheme { PageDetails(weakPage, FakeQuranNaming, onRevise = { revised++ }, onOpen = { opened++ }) }
    }
    compose.onNodeWithText("Sura 112, 1–2").assertIsDisplayed()
    compose.onNodeWithText("Sura 112, 4").assertIsDisplayed()
    compose.onNodeWithText("Mistakes marked: 3").assertIsDisplayed()
    compose.onNodeWithText("Revise this page").performClick()
    compose.onNodeWithText("Open page").performClick()
    compose.runOnIdle { assertThat(revised to opened).isEqualTo(1 to 1) }
  }

  @Test
  fun `weak ayahs and confused pairs can be revised, and records saved and restored`() {
    show(progress)
    compose.onNodeWithText("Ayahs that need work: 3").assertIsDisplayed()
    tap("Revise weak ayahs")
    tap("Revise together")
    tap("Save a copy")
    tap("Restore a copy")
    compose.runOnIdle { assertThat(actions.taken).containsExactly("weak", "pair", "save", "restore").inOrder() }
  }

  @Test
  fun `the weeks say how many mistakes there were`() {
    show(progress)
    compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Mistakes each week"))
    compose.onNodeWithContentDescription("1 Jan: 0", substring = true).assertExists()
  }

  @Test
  fun `someone new is told how to begin`() {
    show(Progress(listOf(PageProgress(1, 1, emptyMap(), 0)), emptyList(), emptyList(), List(8) { MistakeWeek(it * 7L, 0) }))
    compose.onNodeWithText("Choose what you've memorized or mark a mistake, and your pages will show here.")
      .assertIsDisplayed()
    compose.onNodeWithText("Revise weak ayahs").assertDoesNotExist()
    compose.onNodeWithText("Mistakes each week").assertDoesNotExist()
    tap("What I've memorized")
    compose.runOnIdle { assertThat(actions.taken).containsExactly("choose") }
  }

  @Test
  fun `ayahs join up only within a surah`() {
    val ayahs = listOf(SuraAyah(112, 3), SuraAyah(112, 4), SuraAyah(113, 5), SuraAyah(114, 6))
    assertThat(ayahs.inSpans())
      .containsExactly(AyahSpan(112, 3, 4), AyahSpan(113, 5, 5), AyahSpan(114, 6, 6)).inOrder()
  }

  private fun tap(text: String) {
    compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
    compose.onNodeWithText(text).performClick()
  }

  private fun show(progress: Progress) {
    val plan = RevisionPlan(emptyList(), waiting = 0, revisedToday = 0, mixUps = emptyList())
    val state = LearningState(plan, memorizedAyahs = 0, ayahsPerDay = 20, progress)
    compose.setContent {
      QuranTheme { LearningScreen(state, FakeQuranNaming, actions) }
    }
  }

  private class RecordingActions : LearningActions {
    val taken = mutableListOf<String>()

    override fun startToday(isExtra: Boolean) = record("today")
    override fun chooseMemorized() = record("choose")
    override fun reviseWeak() = record("weak")
    override fun revisePage(page: PageProgress) = record("page")
    override fun revisePair(pair: ConfusedPair) = record("pair")
    override fun openPage(page: PageProgress) = record("open")
    override fun openMistakes() = record("mistakes")
    override fun saveRecords() = record("save")
    override fun restoreRecords() = record("restore")

    private fun record(action: String) {
      taken += action
    }
  }
}
