package com.qurantutor.feature.learning.reciting

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.common.ui.core.QuranTheme
import com.quran.labs.androidquran.pages.data.madani.MadaniDataSource
import com.qurantutor.learning.reciting.HiddenAyahs
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "en-w360dp-h640dp")
class RecitingBarTest {
  @get:Rule val compose = createComposeRule()

  private val hiddenAyahs = HiddenAyahs(QuranInfo(MadaniDataSource()))
  private val marked = mutableListOf<SuraAyah>()
  private var timesWithoutWords = 0

  @Test
  fun `a mistake is marked on the ayah just shown`() {
    show(page = 2)
    compose.onNodeWithText("Mistake").assertIsNotEnabled()
    compose.onNodeWithText("Hide again").assertIsNotEnabled()

    repeat(2) { compose.onNodeWithText("Next ayah").performClick() }
    compose.onNodeWithText("Mistake").performClick()
    compose.runOnIdle { assertThat(marked).containsExactly(SuraAyah(2, 2)) }

    compose.onNodeWithText("Hide again").performClick()
    compose.onNodeWithText("Mistake").performClick()
    compose.runOnIdle { assertThat(marked.last()).isEqualTo(SuraAyah(2, 1)) }
  }

  @Test
  fun `asking for a word says so where the page has no word positions`() {
    show(page = 2)
    compose.onNodeWithText("One word").performClick()
    compose.runOnIdle {
      assertThat(timesWithoutWords).isEqualTo(1)
      assertThat(hiddenAyahs.hiding.value?.nextWords).isEqualTo(0)
      hiddenAyahs.onWordCounts(mapOf(SuraAyah(2, 1) to 3))
    }
    compose.onNodeWithText("One word").performClick()
    compose.runOnIdle {
      assertThat(timesWithoutWords).isEqualTo(1)
      assertThat(hiddenAyahs.hiding.value?.nextWords).isEqualTo(1)
    }
  }

  @Test
  fun `the button says what comes once the page is shown`() {
    show(page = 2)
    repeat(5) { compose.onNodeWithText("Next ayah").performClick() }
    compose.onNodeWithText("Next page").assertIsDisplayed()

    compose.runOnIdle { hiddenAyahs.onPagesChanged(listOf(604)) }
    repeat(15) { compose.onNodeWithText("Next ayah").performClick() }
    compose.onNodeWithText("Finish").assertIsDisplayed()
  }

  private fun show(page: Int) {
    hiddenAyahs.start(listOf(page))
    compose.setContent {
      val hiding by hiddenAyahs.hiding.collectAsState()
      val wordCounts by hiddenAyahs.wordCounts.collectAsState()
      QuranTheme {
        RecitingBar(
          hiding = checkNotNull(hiding),
          canShowWord = hiding?.next in wordCounts,
          onHideLast = hiddenAyahs::hideLast,
          onShowWord = hiddenAyahs::showNextWord,
          actions = RecitingBarActions(
            onNext = { hiddenAyahs.showNext() },
            onMarkMistake = { marked += it },
            onStop = {},
            onNoWords = { timesWithoutWords++ },
            isLastPage = { it == 604 }
          )
        )
      }
    }
  }
}
