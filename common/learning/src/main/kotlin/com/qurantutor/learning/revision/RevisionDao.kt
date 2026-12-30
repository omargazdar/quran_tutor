package com.qurantutor.learning.revision

import com.quran.data.model.SuraAyah
import com.qurantutor.learning.similar.AyahSpan
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/** [reminderMinute] counts from midnight, and is null for no reminder. */
data class RevisionSettings(val ayahsPerDay: Int = 20, val reminderMinute: Int? = null)

interface RevisionDao {
  fun memorized(): Flow<List<MemorizedRange>>
  suspend fun addMemorized(spans: List<AyahSpan>, addedAt: Instant, isNew: Boolean)

  /** What is known about the ayahs stays, in case they're added again. */
  suspend fun removeMemorized(spans: List<AyahSpan>)

  suspend fun reviews(): List<Review>

  /** Also keeps the answer in the learner's history, under [logId]. */
  suspend fun saveReview(review: Review, grade: Grade, logId: String)

  /** Goes back to [before], which is null if there was no review before it. */
  suspend fun undoReview(ayah: SuraAyah, before: Review?, logId: String)

  fun settings(): Flow<RevisionSettings>
  suspend fun saveSettings(settings: RevisionSettings)
}
