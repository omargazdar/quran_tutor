package com.qurantutor.feature.learning.revision

import android.graphics.Typeface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.google.common.truth.Truth.assertThat
import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.common.ui.core.QuranTheme
import com.quran.labs.androidquran.pages.data.madani.MadaniDataSource
import com.qurantutor.feature.learning.similar.FakeQuranNaming
import com.qurantutor.learning.revision.Grade
import com.qurantutor.learning.revision.MixUp
import com.qurantutor.learning.revision.PlannedPage
import com.qurantutor.learning.revision.RevisionPlan
import com.qurantutor.learning.revision.RevisionSettings
import com.qurantutor.learning.revision.SessionPart
import com.qurantutor.learning.similar.AyahSpan
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.TimeZone
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "en-w400dp-h1200dp")
class RevisionScreensTest {
  @get:Rule val compose = createComposeRule()

  private val scope = MainScope()
  private val events = mutableListOf<RevisionEvent>()

  @After
  fun tearDown() = scope.cancel()

  @Test
  fun `the overview says what is due and starts it`() {
    val pages = listOf(PlannedPage(604, listOf(SuraAyah(112, 1), SuraAyah(112, 2))))
    val plan = RevisionPlan(pages, waiting = 42, revisedToday = 1, mixUps = emptyList<MixUp>(), parts = mapOf(SessionPart.NEW to 2))
    show(RevisionScreenState.Overview(plan, memorizedAyahs = 50, RevisionSettings()))
    compose.onNodeWithText("2 ayahs").assertIsDisplayed()
    compose.onNodeWithText("New: 2").assertIsDisplayed()
    compose.onNodeWithText("Recent", substring = true).assertDoesNotExist()
    compose.onNodeWithText("1 ayah revised so far today").assertIsDisplayed()
    compose.onNodeWithText("40 ayahs more waiting for another day").assertIsDisplayed()
    compose.onNodeWithText("Start").performClick()
    compose.runOnIdle { assertThat(events).containsExactly(RevisionEvent.Start(isExtra = false)) }
  }

  @Test
  fun `a hidden ayah's text isn't on the screen at all`() {
    // made-up words
    val ayahs = listOf(
      PageAyah(SuraAyah(112, 1), "one", isAsked = false),
      PageAyah(SuraAyah(112, 2), "two", isAsked = true)
    )
    show(RevisionScreenState.Reciting(604, ayahs, isRevealed = false, answered = 0, total = 1, canUndo = false))
    compose.onNodeWithText("one").assertIsDisplayed()
    compose.onNodeWithText("two").assertDoesNotExist()
    compose.onNodeWithText("Correct").assertDoesNotExist()
    compose.onNodeWithText("Show ayah").performClick()
    compose.runOnIdle { assertThat(events).containsExactly(RevisionEvent.Reveal) }
  }

  @Test
  fun `a revealed ayah is shown and can be graded`() {
    val ayahs = listOf(PageAyah(SuraAyah(112, 2), "two", isAsked = true))
    show(RevisionScreenState.Reciting(604, ayahs, isRevealed = true, answered = 0, total = 1, canUndo = false))
    compose.onNodeWithText("two").assertIsDisplayed()
    compose.onNodeWithText("Hesitated").performClick()
    compose.runOnIdle { assertThat(events).containsExactly(RevisionEvent.Answer(Grade.HESITATED)) }
  }

  @Test
  fun `a question says which answer was right`() {
    val choices = listOf(DrillChoice(SuraAyah(27, 10), "a"), DrillChoice(SuraAyah(28, 31), "b"))
    val drill = Drill(DrillKind.WHICH_SURA, SuraAyah(27, 10), "a", choices, answer = 0)
    show(RevisionScreenState.Drilling(drill, chosen = 1, number = 1, total = 1))
    compose.onNodeWithText("Which surah is this from?").assertIsDisplayed()
    compose.onNodeWithText("The answer is Sura 27, 10").assertIsDisplayed()
    compose.onNodeWithText("Continue").performClick()
    compose.runOnIdle { assertThat(events).containsExactly(RevisionEvent.Continue) }
  }

  @Test
  fun `what is memorized can be chosen by surah, juz or page`() {
    val dao = FakeRevisionDao()
    val presenter = MemorizedPresenter(dao, QuranInfo(MadaniDataSource()), scope)
    compose.setContent {
      QuranTheme { MemorizedScreen(presenter.present(), FakeQuranNaming, onBack = {}) }
    }
    compose.onNodeWithText("1. Sura 1").performClick()
    compose.onNodeWithText("7 ayahs").assertIsDisplayed()
    compose.onNodeWithText("1. Sura 1").performClick()
    compose.onNodeWithText("0 ayahs").assertIsDisplayed()

    compose.onNodeWithText("Juz").performClick()
    compose.onNodeWithText("Juz 1").performClick()
    compose.runOnIdle {
      assertThat(dao.memorized.value.map { it.span }).containsExactly(AyahSpan(1, 1, 7), AyahSpan(2, 1, 141))
    }

    compose.onNodeWithText("Pages").performClick()
    compose.onNodeWithText("Add").assertIsNotEnabled()
    compose.onNodeWithText("From page").performTextInput("1")
    // already there, from the juz
    compose.onNodeWithText("Remove").assertIsEnabled().performClick()
    compose.runOnIdle { assertThat(dao.memorized.value.map { it.span }).containsExactly(AyahSpan(2, 1, 141)) }
  }

  @Test
  fun `the reminder comes at the next time the clock shows it`() {
    val riyadh = TimeZone.getTimeZone("Asia/Riyadh")
    val halfPastEight = Instant.parse("2027-01-01T05:30:00Z")
    assertThat(timeUntil(9 * 60, halfPastEight, riyadh)).isEqualTo(30.minutes)
    assertThat(timeUntil(8 * 60 + 30, halfPastEight, riyadh)).isEqualTo(24.hours)
    assertThat(timeUntil(6 * 60, halfPastEight, riyadh)).isEqualTo(21.hours + 30.minutes)
  }

  private fun show(screen: RevisionScreenState) {
    val state = RevisionState(screen, marking = null, isSaveFailed = false) { events += it }
    compose.setContent {
      QuranTheme {
        RevisionScreen(state, FakeQuranNaming, Typeface.DEFAULT, {}, { _, _ -> }, onBack = {})
      }
    }
  }
}
