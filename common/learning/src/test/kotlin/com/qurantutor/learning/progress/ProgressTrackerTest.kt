package com.qurantutor.learning.progress

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.google.common.truth.Truth.assertThat
import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.pages.data.madani.MadaniDataSource
import com.qurantutor.learning.db.LearningDatabase
import com.qurantutor.learning.mistakes.Mistake
import com.qurantutor.learning.mistakes.MistakeKind
import com.qurantutor.learning.mistakes.MistakesDaoImpl
import com.qurantutor.learning.revision.DailyRevision
import com.qurantutor.learning.revision.Grade
import com.qurantutor.learning.revision.RevisionDaoImpl
import com.qurantutor.learning.revision.RevisionPlanner
import com.qurantutor.learning.revision.localDay
import com.qurantutor.learning.similar.AyahSpan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.TimeZone
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** A learner whose records are made the way the app makes them, on a clock that the tests move. */
class ProgressTrackerTest {
  private val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
  private val quranInfo = QuranInfo(MadaniDataSource())
  private lateinit var dao: RevisionDaoImpl
  private lateinit var mistakes: MistakesDaoImpl
  private lateinit var revision: DailyRevision
  private lateinit var tracker: ProgressTracker

  private val utc = TimeZone.getTimeZone("UTC")
  private var now = Instant.parse("2027-01-01T09:00:00Z")
  private val clock = object : Clock {
    override fun now() = now
  }

  @Before
  fun setUp() {
    LearningDatabase.Schema.create(driver)
    val database = LearningDatabase(driver)
    dao = RevisionDaoImpl(database)
    mistakes = MistakesDaoImpl(database)
    revision = DailyRevision(dao, mistakes, RevisionPlanner(quranInfo), clock, { utc }, Dispatchers.Unconfined)
    tracker = ProgressTracker(dao, mistakes, quranInfo, clock, { utc }, Dispatchers.Unconfined)
  }

  @After
  fun tearDown() = driver.close()

  @Test
  fun `every page of the Quran is on the map, and only what was memorized has a strength`() = runTest {
    dao.addMemorized(listOf(AyahSpan(1, 1, 7)), now, isNew = false)
    val pages = tracker.progress().pages
    assertThat(pages.map { it.page }).isEqualTo((1..604).toList())
    assertThat(pages.map { it.juz }.distinct()).isEqualTo((1..30).toList())
    assertThat(pages.first().strength).isEqualTo(Strength.NOT_REVISED)
    assertThat(pages.first().ayahs).hasSize(7)
    assertThat(pages.drop(1).mapNotNull { it.strength }).isEmpty()
  }

  @Test
  fun `one weak ayah makes its page weak, until it's right again`() = runTest {
    dao.addMemorized(listOf(AyahSpan(112, 1, 4)), now, isNew = false)
    (1..3).forEach { revision.record(SuraAyah(112, it), Grade.CORRECT) }
    assertThat(page(604).strength).isEqualTo(Strength.FAIR)
    revision.record(SuraAyah(112, 4), Grade.WRONG)
    assertThat(page(604).strength).isEqualTo(Strength.WEAK)
    assertThat(tracker.progress().weakAyahs).containsExactly(SuraAyah(112, 4))

    now += 1.days
    revision.record(SuraAyah(112, 4), Grade.CORRECT)
    assertThat(page(604).strength).isEqualTo(Strength.FAIR)
  }

  @Test
  fun `a page is strong once all of it has been right for weeks`() = runTest {
    dao.addMemorized(listOf(AyahSpan(112, 1, 2)), now, isNew = false)
    repeat(4) {
      assertThat(page(604).strength).isNotEqualTo(Strength.STRONG)
      (1..2).forEach { revision.record(SuraAyah(112, it), Grade.CORRECT) }
      now += 14.days
    }
    assertThat(page(604).strength).isEqualTo(Strength.STRONG)

    // a slip while reading counts too
    val slip = Mistake("a", SuraAyah(112, 1), MistakeKind.FORGOT, now)
    mistakes.add(slip)
    assertThat(page(604).strength).isEqualTo(Strength.WEAK)
    assertThat(page(604).mistakes).isEqualTo(1)
    now += 1.minutes
    revision.record(slip.ayah, Grade.CORRECT)
    assertThat(page(604).strength).isEqualTo(Strength.FAIR)
  }

  @Test
  fun `a mistake counts on a page that isn't memorized, and stops counting once it's cleared`() = runTest {
    mistakes.add(Mistake("a", SuraAyah(27, 10), MistakeKind.WRONG_WORD, now))
    assertThat(page(377).strength).isEqualTo(Strength.WEAK)
    mistakes.clear("a")
    assertThat(page(377).strength).isNull()
  }

  @Test
  fun `the weak ayahs start with those left longest`() = runTest {
    dao.addMemorized(listOf(AyahSpan(112, 1, 3)), now, isNew = false)
    revision.record(SuraAyah(112, 3), Grade.WRONG)
    now += 1.minutes
    revision.record(SuraAyah(112, 1), Grade.WRONG)
    mistakes.add(Mistake("a", SuraAyah(112, 2), MistakeKind.FORGOT, now))
    assertThat(tracker.progress().weakAyahs)
      .containsExactly(SuraAyah(112, 2), SuraAyah(112, 3), SuraAyah(112, 1)).inOrder()
  }

  @Test
  fun `a pair counts whichever ayah the learner was at, and even after it's cleared`() = runTest {
    val naml = SuraAyah(27, 10)
    val qasas = SuraAyah(28, 31)
    mistakes.add(Mistake("a", SuraAyah(2, 5), MistakeKind.JUMPED, now, jumpedTo = SuraAyah(31, 5)))
    mistakes.add(Mistake("b", naml, MistakeKind.JUMPED, now, jumpedTo = qasas))
    mistakes.add(Mistake("c", qasas, MistakeKind.JUMPED, now, jumpedTo = naml))
    mistakes.add(Mistake("d", naml, MistakeKind.JUMPED, now))
    mistakes.clear("b")
    assertThat(tracker.progress().confusedPairs)
      .containsExactly(ConfusedPair(naml, qasas, 2), ConfusedPair(SuraAyah(2, 5), SuraAyah(31, 5), 1)).inOrder()
  }

  @Test
  fun `mistakes are counted by week, with this one last`() = runTest {
    listOf(0, 6, 7, 55, 56).forEach { daysAgo ->
      mistakes.add(Mistake("$daysAgo", SuraAyah(1, 2), MistakeKind.FORGOT, now - daysAgo.days))
    }
    val weeks = tracker.progress().weeks
    assertThat(weeks.map { it.mistakes }).containsExactly(1, 0, 0, 0, 0, 0, 1, 2).inOrder()
    assertThat(weeks.last().firstDay).isEqualTo(now.localDay(utc) - 6)
  }

  @Test
  fun `a page can be revised before it's due, and a confused pair comes with its questions`() = runTest {
    dao.addMemorized(listOf(AyahSpan(112, 1, 4)), now, isNew = false)
    (1..4).forEach { revision.record(SuraAyah(112, it), Grade.CORRECT) }
    assertThat(revision.plan().pages).isEmpty()
    val plan = revision.planFor(page(604).ayahs.keys.toList())
    assertThat(plan.pages.single().ayahs).hasSize(4)

    val pair = listOf(SuraAyah(27, 10), SuraAyah(28, 31))
    mistakes.add(Mistake("a", pair[0], MistakeKind.JUMPED, now, jumpedTo = pair[1]))
    mistakes.clear("a")
    val pairPlan = revision.planFor(pair)
    assertThat(pairPlan.pages.flatMap { it.ayahs }).isEqualTo(pair)
    assertThat(pairPlan.mixUps).hasSize(1)
    // but it doesn't follow either of them around any more
    assertThat(revision.planFor(pair.take(1)).pages.flatMap { it.ayahs }).isEqualTo(pair.take(1))
  }

  private suspend fun page(number: Int) = tracker.progress().pages.single { it.page == number }
}
