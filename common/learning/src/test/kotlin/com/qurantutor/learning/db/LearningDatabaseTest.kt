package com.qurantutor.learning.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.google.common.truth.Truth.assertThat
import com.quran.data.model.SuraAyah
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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.time.Instant

class LearningDatabaseTest {
  @get:Rule val folder = TemporaryFolder()

  private val mistake =
    Mistake("a", SuraAyah(27, 10), MistakeKind.JUMPED, Instant.fromEpochSeconds(1), jumpedTo = SuraAyah(28, 31))

  @Test
  fun `mistakes survive closing and reopening the app`() = runTest {
    val file = folder.newFile("learning.db")
    open(file) { driver ->
      LearningDatabase.Schema.create(driver)
      MistakesDaoImpl(LearningDatabase(driver)).add(mistake)
    }
    open(file) { driver -> assertThat(mistakesIn(driver)).containsExactly(mistake) }
  }

  @Test
  fun `mistakes marked in the first version survive updating to this one`() = runTest {
    // the first version's database, as it shipped
    val file = File("src/main/sqldelight/databases/1.db").copyTo(File(folder.root, "learning.db"))
    open(file) { driver ->
      // in SQL, because the generated code only knows the latest version
      driver.execute(
        null,
        """
        INSERT INTO mistake(id, sura, ayah, kind, jumped_to_sura, jumped_to_ayah, marked_at)
        VALUES ('a', 27, 10, 'jumped', 28, 31, 1000)
        """.trimIndent(),
        0
      )
    }
    open(file) { driver ->
      LearningDatabase.Schema.migrate(driver, 1, LearningDatabase.Schema.version)
      assertThat(mistakesIn(driver)).containsExactly(mistake)
      // and what was added since works
      val revision = RevisionDaoImpl(LearningDatabase(driver))
      val review = Review(mistake.ayah, stage = 1, dueDay = 2, Instant.fromEpochSeconds(3), timesFailed = 1)
      revision.addMemorized(listOf(AyahSpan(27, 1, 93)), Instant.fromEpochSeconds(2), isNew = true)
      revision.saveReview(review, Grade.WRONG, logId = "b")
      revision.saveSettings(RevisionSettings(ayahsPerDay = 10))
      assertThat(revision.reviews()).containsExactly(review)
      assertThat(revision.memorized().first()).hasSize(1)
    }
  }

  private suspend fun mistakesIn(driver: JdbcSqliteDriver) =
    MistakesDaoImpl(LearningDatabase(driver)).currentMistakes().first()

  private suspend fun open(file: File, block: suspend (JdbcSqliteDriver) -> Unit) {
    val driver = JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}")
    try {
      block(driver)
    } finally {
      driver.close()
    }
  }
}
