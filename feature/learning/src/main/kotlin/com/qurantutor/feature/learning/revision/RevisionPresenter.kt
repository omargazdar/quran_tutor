package com.qurantutor.feature.learning.revision

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.quran.data.source.UthmaniAyahTextSource
import com.qurantutor.feature.learning.mistakes.textOf
import com.qurantutor.feature.learning.revision.RevisionScreenState.Drilling
import com.qurantutor.feature.learning.revision.RevisionScreenState.MissingText
import com.qurantutor.feature.learning.revision.RevisionScreenState.Overview
import com.qurantutor.feature.learning.revision.RevisionScreenState.Reciting
import com.qurantutor.feature.learning.revision.RevisionScreenState.Summary
import com.qurantutor.learning.revision.DailyRevision
import com.qurantutor.learning.revision.Grade
import com.qurantutor.learning.revision.PlannedPage
import com.qurantutor.learning.revision.RecordedAnswer
import com.qurantutor.learning.revision.RevisionDao
import com.qurantutor.learning.revision.RevisionPlan
import com.qurantutor.learning.revision.RevisionSettings
import com.qurantutor.learning.revision.size
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

/** [scope] has to outlive the screen, so that answers are saved even if the learner leaves right away. */
class RevisionPresenter(
  private val revision: DailyRevision,
  private val revisionDao: RevisionDao,
  private val textSource: UthmaniAyahTextSource,
  private val drillBuilder: DrillBuilder,
  private val quranInfo: QuranInfo,
  private val reminders: RevisionReminders,
  private val downloader: ArabicTextDownloader,
  private val scope: CoroutineScope
) {
  private var screen by mutableStateOf<RevisionScreenState>(RevisionScreenState.Loading)
  private var marking by mutableStateOf<SuraAyah?>(null)
  private var isSaveFailed by mutableStateOf(false)

  // a second tap before the first is done would count twice
  private var isBusy = false

  private var plan: RevisionPlan? = null
  private var pageIndex = 0
  private val grades = mutableMapOf<SuraAyah, Grade>()
  private var lastAnswer: RecordedAnswer? = null
  private var drills = emptyList<Drill>()
  private var drillsRight = 0

  /** Reads snapshot state, so call it from a composition. */
  fun state(): RevisionState = RevisionState(screen, marking, isSaveFailed, ::onEvent)

  private fun onEvent(event: RevisionEvent) {
    when (event) {
      // a session goes on as it was
      RevisionEvent.Refresh -> if (screen is Overview || screen is RevisionScreenState.Loading) run { showOverview() }
      is RevisionEvent.Start -> run { start(revision.plan(event.isExtra)) }
      is RevisionEvent.StartWith -> run { start(revision.planFor(event.ayahs)) }
      RevisionEvent.Reveal -> (screen as? Reciting)?.let { screen = it.copy(isRevealed = true) }
      is RevisionEvent.Answer -> run { answer(event.grade) }
      RevisionEvent.UndoAnswer -> run { undoAnswer() }
      is RevisionEvent.ChooseInDrill -> choose(event.choice)
      RevisionEvent.Continue -> run { goOn() }
      RevisionEvent.Leave -> run { showOverview() }
      RevisionEvent.DoneMarking -> marking = null
      RevisionEvent.DownloadText -> downloadText()
      is RevisionEvent.ChangeSettings -> run { changeSettings(event.settings) }
      RevisionEvent.DismissError -> isSaveFailed = false
    }
  }

  private suspend fun showOverview() {
    val settings = revisionDao.settings().first()
    marking = null
    screen = Overview(revision.plan(), revisionDao.memorized().first().sumOf { it.span.size }, settings)
    // the clock or the time zone may have changed since it was set
    settings.reminderMinute?.let { reminders.schedule(it) }
  }

  private suspend fun changeSettings(settings: RevisionSettings) {
    revisionDao.saveSettings(settings)
    reminders.schedule(settings.reminderMinute)
    showOverview()
  }

  private suspend fun start(planned: RevisionPlan) {
    if (planned.pages.isEmpty()) return showOverview()
    plan = planned
    grades.clear()
    drillsRight = 0
    drills = drillBuilder.drillsFor(planned.mixUps)
    openPage(0)
  }

  private suspend fun openPage(index: Int) {
    val plan = plan ?: return
    val page = plan.pages[index]
    val verses = versesOf(page)
    if (!verses.map { it.ayah }.containsAll(page.ayahs)) {
      screen = MissingText(isDownloading = false)
      return
    }
    pageIndex = index
    lastAnswer = null
    screen = Reciting(page.page, verses, isRevealed = false, grades.size, plan.ayahCount, canUndo = false)
  }

  private suspend fun versesOf(page: PlannedPage): List<PageAyah> {
    val (startSura, startAyah, endSura, endAyah) = quranInfo.getPageBounds(page.page)
    val firstOnPage = SuraAyah(startSura, startAyah)
    // reciting from the top of a page needs the end of the one before it
    val needsCue = firstOnPage == page.ayahs.first() && startAyah > 1
    val start = if (needsCue) SuraAyah(startSura, startAyah - 1) else firstOnPage
    return textSource.getUthmaniVerses(start, SuraAyah(endSura, endAyah)).map { verse ->
      val ayah = SuraAyah(verse.sura, verse.ayah)
      PageAyah(ayah, verse.text.trim(), isAsked = ayah in page.ayahs)
    }
  }

  private suspend fun answer(grade: Grade) {
    val reciting = screen as? Reciting ?: return
    val ayah = reciting.current?.ayah ?: return
    if (!reciting.isRevealed) return
    lastAnswer = revision.record(ayah, grade)
    grades[ayah] = grade
    screen = reciting.withGrade(ayah, grade).copy(isRevealed = false, answered = grades.size, canUndo = true)
    if (grade == Grade.WRONG) marking = ayah
  }

  private suspend fun undoAnswer() {
    val reciting = screen as? Reciting ?: return
    val answer = lastAnswer ?: return
    revision.undo(answer)
    lastAnswer = null
    grades -= answer.ayah
    screen = reciting.withGrade(answer.ayah, null)
      .copy(isRevealed = true, answered = grades.size, canUndo = false)
  }

  private fun Reciting.withGrade(ayah: SuraAyah, grade: Grade?): Reciting =
    copy(ayahs = ayahs.map { if (it.ayah == ayah) it.copy(grade = grade) else it })

  private fun choose(choice: Int) {
    val drilling = screen as? Drilling ?: return
    if (drilling.chosen != null) return
    if (choice == drilling.drill.answer) drillsRight++
    screen = drilling.copy(chosen = choice)
  }

  private suspend fun goOn() {
    when (val current = screen) {
      is Reciting -> when {
        current.current != null -> Unit
        pageIndex < plan?.pages.orEmpty().lastIndex -> openPage(pageIndex + 1)
        else -> openDrill(0)
      }
      is Drilling -> if (current.chosen != null) openDrill(current.number)
      else -> Unit
    }
  }

  private suspend fun openDrill(index: Int) {
    screen = drills.getOrNull(index)?.let { Drilling(it, chosen = null, number = index + 1, total = drills.size) }
      ?: Summary(grades.values.groupingBy { it }.eachCount(), drillsRight, drills.size, revision.plan().waiting)
  }

  private fun downloadText() {
    downloader.download()
    screen = MissingText(isDownloading = true)
    scope.launch(Dispatchers.Main.immediate) {
      repeat(DOWNLOAD_CHECKS) {
        delay(1.seconds)
        // the learner may have left this screen since
        if (screen != MissingText(isDownloading = true)) return@launch
        if (textSource.textOf(SuraAyah(1, 1)) != null) {
          run { showOverview() }
          return@launch
        }
      }
      screen = MissingText(isDownloading = false)
    }
  }

  private fun run(block: suspend () -> Unit) {
    if (isBusy) return
    isBusy = true
    scope.launch(Dispatchers.Main.immediate) {
      try {
        block()
      } catch (exception: CancellationException) {
        throw exception
      } catch (_: Exception) {
        // storage can be full
        isSaveFailed = true
      } finally {
        isBusy = false
      }
    }
  }

  private companion object {
    const val DOWNLOAD_CHECKS = 120
  }
}

fun interface ArabicTextDownloader {
  /** Starts downloading the app's Arabic text in the background. */
  fun download()
}
