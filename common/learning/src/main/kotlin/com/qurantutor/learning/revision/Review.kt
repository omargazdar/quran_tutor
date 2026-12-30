package com.qurantutor.learning.revision

import com.quran.data.model.SuraAyah
import java.util.TimeZone
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** [storedName] is what learners' databases hold, so it can never change. */
enum class Grade(val storedName: String) {
  CORRECT("correct"),
  HESITATED("hesitated"),
  WRONG("wrong")
}

/** Where an ayah stands after its last review. [dueDay] is as in [localDay]. */
data class Review(
  val ayah: SuraAyah,
  val stage: Int,
  val dueDay: Long,
  val lastReviewedAt: Instant,
  val timesFailed: Int
)

/** How many days had passed since 1970 on a calendar in [zone]. */
fun Instant.localDay(zone: TimeZone): Long {
  val milliseconds = toEpochMilliseconds()
  return Math.floorDiv(milliseconds + zone.getOffset(milliseconds), 1.days.inWholeMilliseconds)
}
