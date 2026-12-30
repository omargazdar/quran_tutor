package com.qurantutor.learning.revision

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOneOrNull
import com.quran.data.di.AppScope
import com.quran.data.model.SuraAyah
import com.qurantutor.learning.db.LearningDatabase
import com.qurantutor.learning.db.Memorized_range
import com.qurantutor.learning.db.Review_item
import com.qurantutor.learning.db.RevisionQueries
import com.qurantutor.learning.similar.AyahSpan
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.time.Instant

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class RevisionDaoImpl @Inject constructor(database: LearningDatabase) : RevisionDao {
  private val queries = database.revisionQueries

  override fun memorized(): Flow<List<MemorizedRange>> =
    queries.ranges().asFlow().mapToList(Dispatchers.IO).map { rows -> rows.map { it.toRange() } }

  override suspend fun addMemorized(spans: List<AyahSpan>, addedAt: Instant, isNew: Boolean) =
    updateRanges { it.adding(spans, addedAt, isNew) }

  override suspend fun removeMemorized(spans: List<AyahSpan>) = updateRanges { it.removing(spans) }

  private suspend fun updateRanges(change: (List<MemorizedRange>) -> List<MemorizedRange>) =
    withContext(Dispatchers.IO) {
      queries.transaction {
        queries.replaceRanges(change(queries.ranges().executeAsList().map { it.toRange() }))
      }
    }

  override suspend fun reviews(): List<Review> = withContext(Dispatchers.IO) {
    queries.reviews().executeAsList().map { it.toReview() }
  }

  override suspend fun saveReview(review: Review, grade: Grade, logId: String) = withContext(Dispatchers.IO) {
    queries.transaction {
      save(review)
      queries.addToLog(
        id = logId,
        sura = review.ayah.sura.toLong(),
        ayah = review.ayah.ayah.toLong(),
        grade = grade.storedName,
        reviewed_at = review.lastReviewedAt.toEpochMilliseconds()
      )
    }
  }

  override suspend fun undoReview(ayah: SuraAyah, before: Review?, logId: String) = withContext(Dispatchers.IO) {
    queries.transaction {
      if (before == null) queries.deleteReview(ayah.sura.toLong(), ayah.ayah.toLong()) else save(before)
      queries.deleteFromLog(logId)
    }
  }

  private fun save(review: Review) {
    queries.saveReview(
      sura = review.ayah.sura.toLong(),
      ayah = review.ayah.ayah.toLong(),
      stage = review.stage.toLong(),
      due_day = review.dueDay,
      last_reviewed_at = review.lastReviewedAt.toEpochMilliseconds(),
      times_failed = review.timesFailed.toLong()
    )
  }

  override fun settings(): Flow<RevisionSettings> =
    queries.settings().asFlow().mapToOneOrNull(Dispatchers.IO).map { row ->
      if (row == null) {
        RevisionSettings()
      } else {
        RevisionSettings(row.ayahs_per_day.toInt(), row.reminder_minute?.toInt())
      }
    }

  override suspend fun saveSettings(settings: RevisionSettings) {
    withContext(Dispatchers.IO) {
      queries.saveSettings(settings.ayahsPerDay.toLong(), settings.reminderMinute?.toLong())
    }
  }
}

/** Call it in a transaction. */
internal fun RevisionQueries.replaceRanges(ranges: List<MemorizedRange>) {
  deleteRanges()
  ranges.forEach { (span, addedAt, isNew) ->
    addRange(
      sura = span.sura.toLong(),
      first_ayah = span.firstAyah.toLong(),
      last_ayah = span.lastAyah.toLong(),
      added_at = addedAt.toEpochMilliseconds(),
      is_new = if (isNew) 1 else 0
    )
  }
}

internal fun Memorized_range.toRange() = MemorizedRange(
  span = AyahSpan(sura.toInt(), first_ayah.toInt(), last_ayah.toInt()),
  addedAt = Instant.fromEpochMilliseconds(added_at),
  isNew = is_new != 0L
)

private fun Review_item.toReview() = Review(
  ayah = SuraAyah(sura.toInt(), ayah.toInt()),
  stage = stage.toInt(),
  dueDay = due_day,
  lastReviewedAt = Instant.fromEpochMilliseconds(last_reviewed_at),
  timesFailed = times_failed.toInt()
)
