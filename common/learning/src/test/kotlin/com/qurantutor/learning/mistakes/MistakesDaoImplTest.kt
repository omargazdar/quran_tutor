package com.qurantutor.learning.mistakes

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.google.common.truth.Truth.assertThat
import com.quran.data.model.SuraAyah
import com.qurantutor.learning.db.LearningDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.time.Instant

class MistakesDaoImplTest {
  private val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
  private lateinit var dao: MistakesDaoImpl

  private val forgot = Mistake("a", SuraAyah(27, 10), MistakeKind.FORGOT, Instant.fromEpochSeconds(1))
  private val wrongWord =
    Mistake("b", SuraAyah(27, 10), MistakeKind.WRONG_WORD, Instant.fromEpochSeconds(2), word = MarkedWord(3, 20))
  private val jumped =
    Mistake("c", SuraAyah(27, 10), MistakeKind.JUMPED, Instant.fromEpochSeconds(3), jumpedTo = SuraAyah(28, 31))

  @Before
  fun setUp() {
    LearningDatabase.Schema.create(driver)
    dao = MistakesDaoImpl(LearningDatabase(driver))
  }

  @After
  fun tearDown() = driver.close()

  @Test
  fun `mistakes come back as they were marked, newest first`() = runTest {
    listOf(forgot, wrongWord, jumped).forEach { dao.add(it) }
    assertThat(current()).containsExactly(jumped, wrongWord, forgot).inOrder()
  }

  @Test
  fun `a cleared mistake is no longer current but keeps its row`() = runTest {
    dao.add(forgot)
    dao.clear(forgot.id)
    assertThat(current()).isEmpty()

    dao.undoClear(forgot.id)
    assertThat(current()).containsExactly(forgot)
  }

  @Test
  fun `a deleted mistake can be put back`() = runTest {
    dao.add(jumped)
    dao.delete(jumped.id)
    assertThat(current()).isEmpty()

    dao.add(jumped)
    assertThat(current()).containsExactly(jumped)
  }

  @Test
  fun `the names in learners' databases never change`() {
    assertThat(MistakeKind.entries.map { it.storedName })
      .containsAtLeast("forgot", "wrong_word", "wrong_vowel", "jumped")
  }

  private suspend fun current() = dao.currentMistakes().first()
}
