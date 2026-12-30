package com.qurantutor.feature.learning.revision

import com.google.common.truth.Truth.assertThat
import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.pages.data.madani.MadaniDataSource
import com.quran.labs.test.FakeMistakesDao
import com.qurantutor.feature.learning.revision.RevisionScreenState.Drilling
import com.qurantutor.feature.learning.revision.RevisionScreenState.MissingText
import com.qurantutor.feature.learning.revision.RevisionScreenState.Overview
import com.qurantutor.feature.learning.revision.RevisionScreenState.Reciting
import com.qurantutor.feature.learning.revision.RevisionScreenState.Summary
import com.qurantutor.feature.learning.similar.FakeSimilarAyahs
import com.qurantutor.feature.learning.similar.FakeTextSource
import com.qurantutor.learning.mistakes.Mistake
import com.qurantutor.learning.mistakes.MistakeKind
import com.qurantutor.learning.revision.DailyRevision
import com.qurantutor.learning.revision.Grade
import com.qurantutor.learning.revision.RevisionPlanner
import com.qurantutor.learning.revision.RevisionSettings
import com.qurantutor.learning.similar.AyahSpan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.TimeZone
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class RevisionPresenterTest {
  private val dao = FakeRevisionDao()
  private val mistakes = FakeMistakesDao()
  private val scope = CoroutineScope(Job())
  private val scheduled = mutableListOf<Int?>()
  private var downloads = 0
  private var now = Instant.parse("2027-01-01T09:00:00Z")
  private val clock = object : Clock {
    override fun now() = this@RevisionPresenterTest.now
  }

  // made-up words for page 604, and for two ayahs that get confused
  private val texts = FakeTextSource(
    *(1..4).map { SuraAyah(112, it) to "ikhlas $it" }.toTypedArray(),
    *(1..5).map { SuraAyah(113, it) to "falaq $it" }.toTypedArray(),
    *(1..6).map { SuraAyah(114, it) to "nas $it" }.toTypedArray(),
    *(1..30).map { SuraAyah(27, it) to "naml $it" }.toTypedArray(),
    *(1..50).map { SuraAyah(28, it) to "qasas $it" }.toTypedArray()
  )

  @Before
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @After
  fun tearDown() {
    scope.cancel()
    Dispatchers.resetMain()
  }

  @Test
  fun `a session goes from hidden ayahs to a summary`() = runTest {
    dao.addMemorized(listOf(AyahSpan(112, 2, 3)), now, isNew = false)
    val presenter = presenter(texts)
    presenter.send(RevisionEvent.Refresh)
    assertThat((presenter.screen() as Overview).plan.ayahCount).isEqualTo(2)

    presenter.send(RevisionEvent.Start(isExtra = false))
    val page = presenter.screen() as Reciting
    assertThat(page.page).isEqualTo(604)
    assertThat(page.ayahs.filterNot(page::isVisible).map { it.ayah })
      .containsExactly(SuraAyah(112, 2), SuraAyah(112, 3))
    // an answer only counts once the ayah has been checked
    presenter.send(RevisionEvent.Answer(Grade.CORRECT))
    assertThat(dao.log).isEmpty()

    presenter.answer(Grade.CORRECT)
    presenter.answer(Grade.HESITATED)
    assertThat((presenter.screen() as Reciting).current).isNull()
    presenter.send(RevisionEvent.Continue)
    assertThat(presenter.screen())
      .isEqualTo(Summary(mapOf(Grade.CORRECT to 1, Grade.HESITATED to 1), drillsRight = 0, drills = 0, waiting = 0))
    assertThat(dao.log.values)
      .containsExactly(SuraAyah(112, 2) to Grade.CORRECT, SuraAyah(112, 3) to Grade.HESITATED)
  }

  @Test
  fun `a wrong answer asks what went wrong, and the ayah is back the next day`() = runTest {
    dao.addMemorized(listOf(AyahSpan(112, 2, 2)), now, isNew = false)
    val presenter = presenter(texts)
    presenter.send(RevisionEvent.Start(isExtra = false))
    presenter.answer(Grade.WRONG)
    assertThat(presenter.state().marking).isEqualTo(SuraAyah(112, 2))
    presenter.send(RevisionEvent.DoneMarking)
    presenter.send(RevisionEvent.Leave)
    assertThat((presenter.screen() as Overview).plan.ayahCount).isEqualTo(0)

    now += 1.days
    presenter.send(RevisionEvent.Refresh)
    assertThat((presenter.screen() as Overview).plan.ayahCount).isEqualTo(1)
  }

  @Test
  fun `an answer can be taken back`() = runTest {
    dao.addMemorized(listOf(AyahSpan(112, 2, 3)), now, isNew = false)
    val presenter = presenter(texts)
    presenter.send(RevisionEvent.Start(isExtra = false))
    presenter.answer(Grade.WRONG)
    presenter.send(RevisionEvent.UndoAnswer)
    val page = presenter.screen() as Reciting
    assertThat(page.current?.ayah).isEqualTo(SuraAyah(112, 2))
    assertThat(page.isRevealed).isTrue()
    assertThat(page.answered).isEqualTo(0)
    assertThat(dao.log).isEmpty()
    assertThat(dao.reviews).isEmpty()
  }

  @Test
  fun `confused ayahs come up together and are followed by questions`() = runTest {
    mistakes.add(Mistake("a", SuraAyah(27, 10), MistakeKind.JUMPED, now, jumpedTo = SuraAyah(28, 31)))
    val presenter = presenter(texts)
    presenter.send(RevisionEvent.Start(isExtra = false))
    presenter.answer(Grade.CORRECT)
    presenter.send(RevisionEvent.Continue)
    assertThat((presenter.screen() as Reciting).current?.ayah).isEqualTo(SuraAyah(28, 31))
    presenter.answer(Grade.CORRECT)
    presenter.send(RevisionEvent.Continue)

    repeat(2) {
      val drilling = presenter.screen() as Drilling
      presenter.send(RevisionEvent.Continue)
      assertThat(presenter.screen()).isEqualTo(drilling)
      presenter.send(RevisionEvent.ChooseInDrill(drilling.drill.answer))
      presenter.send(RevisionEvent.Continue)
    }
    val summary = presenter.screen() as Summary
    assertThat(summary.drillsRight).isEqualTo(2)
    assertThat(summary.drills).isEqualTo(2)
  }

  @Test
  fun `the ayah before is shown when the page starts with one to recite`() = runTest {
    val first = QuranInfo(MadaniDataSource()).getPageBounds(378).let { (sura, ayah) -> SuraAyah(sura, ayah) }
    assertThat(first.ayah).isGreaterThan(1)
    dao.addMemorized(listOf(AyahSpan(first.sura, first.ayah, first.ayah)), now, isNew = false)
    val presenter = presenter(texts)
    presenter.send(RevisionEvent.Start(isExtra = false))
    val page = presenter.screen() as Reciting
    assertThat(page.ayahs[0].ayah).isEqualTo(SuraAyah(first.sura, first.ayah - 1))
    assertThat(page.isVisible(page.ayahs[0])).isTrue()
    assertThat(page.current?.ayah).isEqualTo(first)
  }

  @Test
  fun `chosen ayahs can be revised even when nothing is due`() = runTest {
    val presenter = presenter(texts)
    presenter.send(RevisionEvent.StartWith(listOf(SuraAyah(112, 2), SuraAyah(112, 4))))
    // the screen refreshes as it opens, which mustn't end the session
    presenter.send(RevisionEvent.Refresh)
    val page = presenter.screen() as Reciting
    assertThat(page.ayahs.filter { it.isAsked }.map { it.ayah })
      .containsExactly(SuraAyah(112, 2), SuraAyah(112, 4)).inOrder()
    repeat(2) { presenter.answer(Grade.CORRECT) }
    assertThat(dao.log).hasSize(2)
  }

  @Test
  fun `without the Arabic text it offers the download`() = runTest {
    dao.addMemorized(listOf(AyahSpan(112, 1, 1)), now, isNew = false)
    val presenter = presenter(FakeTextSource())
    presenter.send(RevisionEvent.Start(isExtra = false))
    assertThat(presenter.screen()).isEqualTo(MissingText(isDownloading = false))
    presenter.send(RevisionEvent.DownloadText)
    assertThat(presenter.screen()).isEqualTo(MissingText(isDownloading = true))
    assertThat(downloads).isEqualTo(1)
    presenter.send(RevisionEvent.Leave)
    assertThat(presenter.screen()).isInstanceOf(Overview::class.java)
  }

  @Test
  fun `an answer that can't be saved can be given again`() = runTest {
    dao.addMemorized(listOf(AyahSpan(112, 1, 1)), now, isNew = false)
    val presenter = presenter(texts)
    presenter.send(RevisionEvent.Start(isExtra = false))
    dao.isStorageFull = true
    presenter.answer(Grade.CORRECT)
    assertThat(presenter.state().isSaveFailed).isTrue()
    dao.isStorageFull = false
    presenter.send(RevisionEvent.Answer(Grade.CORRECT))
    assertThat(dao.log).hasSize(1)
  }

  @Test
  fun `changing the reminder schedules it`() = runTest {
    val presenter = presenter(texts)
    presenter.send(RevisionEvent.ChangeSettings(RevisionSettings(reminderMinute = 390)))
    assertThat(scheduled.last()).isEqualTo(390)
    presenter.send(RevisionEvent.ChangeSettings(RevisionSettings(reminderMinute = null)))
    assertThat(scheduled.last()).isNull()
  }

  private fun RevisionPresenter.screen() = state().screen

  private fun RevisionPresenter.send(event: RevisionEvent) = state().eventSink(event)

  private fun RevisionPresenter.answer(grade: Grade) {
    send(RevisionEvent.Reveal)
    send(RevisionEvent.Answer(grade))
  }

  /** Nothing here waits for another thread, so each event is done by the time it returns. */
  private fun presenter(source: FakeTextSource): RevisionPresenter {
    val quranInfo = QuranInfo(MadaniDataSource())
    val utc = TimeZone.getTimeZone("UTC")
    return RevisionPresenter(
      revision = DailyRevision(dao, mistakes, RevisionPlanner(quranInfo), clock, { utc }, Dispatchers.Unconfined),
      revisionDao = dao,
      textSource = source,
      drillBuilder = DrillBuilder(source, FakeSimilarAyahs(), quranInfo, Random(1)),
      quranInfo = quranInfo,
      reminders = { scheduled += it },
      downloader = { downloads++ },
      scope = scope
    )
  }
}
