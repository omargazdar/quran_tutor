package com.qurantutor.learning.revision

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.google.common.truth.Truth.assertThat
import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.pages.data.madani.MadaniDataSource
import com.qurantutor.learning.db.LearningDatabase
import com.qurantutor.learning.mistakes.Mistake
import com.qurantutor.learning.mistakes.MistakeKind
import com.qurantutor.learning.mistakes.MistakesDaoImpl
import com.qurantutor.learning.similar.AyahSpan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.TimeZone
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Uses a real database, and a clock that the tests move. */
class DailyRevisionTest {
  private val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
  private lateinit var database: LearningDatabase
  private lateinit var dao: RevisionDaoImpl
  private lateinit var mistakes: MistakesDaoImpl
  private lateinit var revision: DailyRevision

  private val utc = TimeZone.getTimeZone("UTC")
  private var now = Instant.parse("2027-01-01T09:00:00Z")
  private val clock = object : Clock {
    override fun now() = now
  }

  @Before
  fun setUp() {
    LearningDatabase.Schema.create(driver)
    database = LearningDatabase(driver)
    dao = RevisionDaoImpl(database)
    mistakes = MistakesDaoImpl(database)
    revision = DailyRevision(
      dao, mistakes, RevisionPlanner(QuranInfo(MadaniDataSource())), clock, { utc }, Dispatchers.Unconfined
    )
  }

  @After
  fun tearDown() = driver.close()

  @Test
  fun `an ayah graded wrong returns the next day`() = runTest {
    dao.addMemorized(listOf(AyahSpan(112, 1, 2)), now, isNew = false)
    assertThat(planned()).containsExactly(SuraAyah(112, 1), SuraAyah(112, 2)).inOrder()
    revision.record(SuraAyah(112, 1), Grade.WRONG)
    now += 1.minutes
    // graded wrong and then marked, as the session screen does
    mistakes.add(Mistake("a", SuraAyah(112, 1), MistakeKind.FORGOT, now))
    revision.record(SuraAyah(112, 2), Grade.CORRECT)
    assertThat(planned()).isEmpty()

    now += 1.days
    assertThat(planned()).containsExactly(SuraAyah(112, 1))
    now += 1.days
    assertThat(planned()).containsExactly(SuraAyah(112, 1), SuraAyah(112, 2))
  }

  @Test
  fun `an answer can be taken back`() = runTest {
    val ayah = SuraAyah(112, 1)
    dao.addMemorized(listOf(AyahSpan(112, 1, 1)), now, isNew = false)
    val first = revision.record(ayah, Grade.CORRECT)
    val afterFirst = dao.reviews()
    now += 2.days
    revision.undo(revision.record(ayah, Grade.WRONG))
    assertThat(dao.reviews()).isEqualTo(afterFirst)
    assertThat(database.revisionQueries.log().executeAsList().map { it.grade }).containsExactly("correct")

    revision.undo(first)
    assertThat(dao.reviews()).isEmpty()
  }

  @Test
  fun `what is no longer memorized isn't revised, but isn't forgotten either`() = runTest {
    val span = listOf(AyahSpan(112, 1, 1))
    dao.addMemorized(span, now, isNew = false)
    revision.record(SuraAyah(112, 1), Grade.CORRECT)
    dao.removeMemorized(span)
    now += 30.days
    assertThat(planned()).isEmpty()
    assertThat(dao.reviews()).hasSize(1)
  }

  @Test
  fun `settings are kept`() = runTest {
    assertThat(dao.settings().first()).isEqualTo(RevisionSettings())
    val settings = RevisionSettings(ayahsPerDay = 40, reminderMinute = 390)
    dao.saveSettings(settings)
    assertThat(dao.settings().first()).isEqualTo(settings)
  }

  @Test
  fun `the names in learners' databases never change`() {
    assertThat(Grade.entries.map { it.storedName }).containsAtLeast("correct", "hesitated", "wrong")
  }

  private suspend fun planned() = revision.plan().pages.flatMap { it.ayahs }
}
