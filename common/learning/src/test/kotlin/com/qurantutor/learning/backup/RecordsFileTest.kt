package com.qurantutor.learning.backup

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.google.common.truth.Truth.assertThat
import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.pages.data.madani.MadaniDataSource
import com.qurantutor.learning.db.LearningDatabase
import com.qurantutor.learning.mistakes.MarkedWord
import com.qurantutor.learning.mistakes.Mistake
import com.qurantutor.learning.mistakes.MistakeKind
import com.qurantutor.learning.mistakes.MistakesDaoImpl
import com.qurantutor.learning.revision.Grade
import com.qurantutor.learning.revision.Review
import com.qurantutor.learning.revision.RevisionDaoImpl
import com.qurantutor.learning.revision.RevisionSettings
import com.qurantutor.learning.similar.AyahSpan
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import kotlin.time.Instant

class RecordsFileTest {
  private class Phone {
    val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { LearningDatabase.Schema.create(it) }
    val database = LearningDatabase(driver)
    val mistakes = MistakesDaoImpl(database)
    val revision = RevisionDaoImpl(database)
    val file = RecordsFile(database, QuranInfo(MadaniDataSource()))

    /** Every row of every table. */
    fun everything() = listOf(
      database.mistakeQueries.history().executeAsList(),
      database.revisionQueries.ranges().executeAsList(),
      database.revisionQueries.reviews().executeAsList(),
      database.revisionQueries.log().executeAsList(),
      database.revisionQueries.settings().executeAsList()
    )
  }

  private val phone = Phone()
  private val other = Phone()

  @After
  fun tearDown() {
    phone.driver.close()
    other.driver.close()
  }

  @Test
  fun `a file restores everything on a second phone`() = runTest {
    phone.fill()
    assertThat(phone.everything().map { it.size }).containsExactly(3, 2, 1, 1, 1).inOrder()
    other.file.restore(phone.file.save())
    assertThat(other.everything()).isEqualTo(phone.everything())
  }

  @Test
  fun `a file from a phone with nothing on it can be restored`() = runTest {
    phone.fill()
    val before = phone.everything()
    phone.file.restore(other.file.save())
    assertThat(phone.everything()).isEqualTo(before)
  }

  @Test
  fun `restoring twice changes nothing the second time`() = runTest {
    phone.fill()
    val before = phone.everything()
    phone.file.restore(phone.file.save())
    assertThat(phone.everything()).isEqualTo(before)
  }

  @Test
  fun `what's already on the phone is kept, and the later review wins`() = runTest {
    phone.fill()
    val here = Mistake("z", SuraAyah(3, 7), MistakeKind.FORGOT, at(9))
    val later = Review(SuraAyah(27, 10), stage = 4, dueDay = 40, at(30), timesFailed = 2)
    other.mistakes.add(here)
    other.revision.saveReview(later, Grade.CORRECT, "later")
    other.revision.addMemorized(listOf(AyahSpan(27, 5, 15)), at(8), isNew = false)
    other.revision.saveSettings(RevisionSettings(ayahsPerDay = 80))
    // the same mistake, from before it was cleared
    other.mistakes.add(CLEARED)

    other.file.restore(phone.file.save())
    assertThat(other.mistakes.history()).hasSize(4)
    assertThat(other.mistakes.currentMistakes().first().map { it.id }).containsExactly("z", "a", "b")
    assertThat(other.revision.reviews()).containsExactly(later)
    assertThat(other.revision.settings().first().ayahsPerDay).isEqualTo(80)
    assertThat(other.revision.memorized().first().map { it.span })
      .containsExactly(AyahSpan(27, 1, 4), AyahSpan(27, 5, 15), AyahSpan(27, 16, 93), AyahSpan(112, 1, 4))

    other.file.restore(other.file.save())
    phone.file.restore(other.file.save())
    assertThat(phone.revision.reviews()).containsExactly(later)
  }

  @Test
  fun `a file with something wrong in it changes nothing`() = runTest {
    phone.fill()
    val good = phone.file.save().decodeToString()
    val bad = listOf(
      "",
      "hello",
      "[]",
      "{}",
      good.dropLast(20),
      good.replace("quran-tutor-records", "something-else"),
      good.replace("\"sura\":112", "\"sura\":115"),
      good.replace("\"lastAyah\":4", "\"lastAyah\":5"),
      good.replace("\"stage\":1", "\"stage\":1.5"),
      good.replace("\"stage\":1", "\"stage\":\"one\""),
      good.replace("\"answers\"", "\"replies\"")
    )
    bad.forEach { text ->
      assertThat(text).isNotEqualTo(good)
      val failure = runCatching { other.file.restore(text.encodeToByteArray()) }.exceptionOrNull()
      assertThat(failure).isInstanceOf(NotRecordsException::class.java)
      assertThat(other.everything().flatten()).isEmpty()
    }
  }

  @Test
  fun `a file from a later version is refused`() = runTest {
    val later = phone.file.save().decodeToString().replace("\"version\":1", "\"version\":2")
    val failure = runCatching { other.file.restore(later.encodeToByteArray()) }.exceptionOrNull()
    assertThat(failure).isInstanceOf(NewerRecordsException::class.java)
  }

  @Test
  fun `files that learners have kept can still be restored`() = runTest {
    // a file as version 1 of the format saved it, so don't change this text
    val kept = """
      {"format":"quran-tutor-records","version":1,
      "mistakes":[{"id":"a","sura":27,"ayah":10,"word":3,"wordCount":20,"kind":"jumped","jumpedToSura":28,
      "jumpedToAyah":31,"markedAt":1000,"clearedAt":2000}],
      "memorized":[{"sura":27,"firstAyah":1,"lastAyah":93,"addedAt":2000,"isNew":true}],
      "reviews":[{"sura":27,"ayah":10,"stage":1,"dueDay":20,"lastReviewedAt":4000,"timesFailed":1}],
      "answers":[{"id":"r","sura":27,"ayah":10,"grade":"wrong","reviewedAt":4000}],
      "settings":{"ayahsPerDay":40,"reminderMinute":390}}
    """.trimIndent()
    phone.file.restore(kept.encodeToByteArray())
    assertThat(phone.everything().map { it.size }).containsExactly(1, 1, 1, 1, 1).inOrder()
    assertThat(phone.mistakes.history())
      .containsExactly(
        Mistake("a", SuraAyah(27, 10), MistakeKind.JUMPED, at(1), MarkedWord(3, 20), jumpedTo = SuraAyah(28, 31))
      )
    assertThat(phone.mistakes.currentMistakes().first()).isEmpty()
    assertThat(phone.revision.settings().first()).isEqualTo(RevisionSettings(40, 390))
  }

  private suspend fun Phone.fill() {
    mistakes.add(Mistake("a", SuraAyah(27, 10), MistakeKind.JUMPED, at(1), jumpedTo = SuraAyah(28, 31)))
    mistakes.add(Mistake("b", SuraAyah(27, 11), MistakeKind.WRONG_WORD, at(2), word = MarkedWord(3, 20)))
    mistakes.add(CLEARED)
    mistakes.clear(CLEARED.id)
    revision.addMemorized(listOf(AyahSpan(27, 1, 93)), at(4), isNew = true)
    revision.addMemorized(listOf(AyahSpan(112, 1, 4)), at(5), isNew = false)
    revision.saveReview(Review(SuraAyah(27, 10), stage = 1, dueDay = 20, at(6), timesFailed = 1), Grade.WRONG, "r")
    revision.saveSettings(RevisionSettings(ayahsPerDay = 40, reminderMinute = 390))
  }

  private companion object {
    fun at(seconds: Long) = Instant.fromEpochSeconds(seconds)
    val CLEARED = Mistake("c", SuraAyah(27, 12), MistakeKind.FORGOT, at(3))
  }
}
