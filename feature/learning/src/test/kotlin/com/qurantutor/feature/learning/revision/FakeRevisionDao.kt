package com.qurantutor.feature.learning.revision

import com.quran.data.model.SuraAyah
import com.qurantutor.learning.revision.Grade
import com.qurantutor.learning.revision.MemorizedRange
import com.qurantutor.learning.revision.Review
import com.qurantutor.learning.revision.RevisionDao
import com.qurantutor.learning.revision.RevisionSettings
import com.qurantutor.learning.revision.adding
import com.qurantutor.learning.revision.removing
import com.qurantutor.learning.similar.AyahSpan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Instant

internal class FakeRevisionDao : RevisionDao {
  val memorized = MutableStateFlow<List<MemorizedRange>>(emptyList())
  val settings = MutableStateFlow(RevisionSettings())
  val reviews = mutableMapOf<SuraAyah, Review>()

  /** The answers in the learner's history, by id. */
  val log = mutableMapOf<String, Pair<SuraAyah, Grade>>()
  var isStorageFull = false

  override fun memorized() = memorized
  override fun settings() = settings
  override suspend fun reviews() = reviews.values.toList()

  override suspend fun addMemorized(spans: List<AyahSpan>, addedAt: Instant, isNew: Boolean) = write {
    memorized.update { it.adding(spans, addedAt, isNew) }
  }

  override suspend fun removeMemorized(spans: List<AyahSpan>) = write { memorized.update { it.removing(spans) } }

  override suspend fun saveReview(review: Review, grade: Grade, logId: String) = write {
    reviews[review.ayah] = review
    log[logId] = review.ayah to grade
  }

  override suspend fun undoReview(ayah: SuraAyah, before: Review?, logId: String) = write {
    if (before == null) reviews -= ayah else reviews[ayah] = before
    log -= logId
  }

  override suspend fun saveSettings(settings: RevisionSettings) = write { this.settings.value = settings }

  private fun write(block: () -> Unit) {
    check(!isStorageFull) { "Storage is full" }
    block()
  }
}
