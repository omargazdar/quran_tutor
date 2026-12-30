package com.qurantutor.learning.revision

import com.quran.data.model.SuraAyah
import com.qurantutor.learning.mistakes.Mistake
import java.util.TimeZone
import kotlin.time.Instant

/** Each answer moves an ayah along a ladder of waiting times. */
object RevisionSchedule {
  /** How many days an ayah waits at each stage. The stages count from 1. */
  private val DAYS_UNTIL_NEXT = listOf(1, 2, 4, 7, 14, 30, 60, 120)
  const val FIRST_STAGE = 1

  /** [before] is null the first time. */
  fun after(before: Review?, ayah: SuraAyah, grade: Grade, at: Instant, zone: TimeZone): Review {
    val today = at.localDay(zone)
    val stage = before?.stage ?: FIRST_STAGE
    val timesFailed = before?.timesFailed ?: 0
    // knowing an ayah before it was due doesn't show that it can be left for longer
    val earlyDueDay = before?.dueDay?.takeIf { it > today }
    return when (grade) {
      Grade.CORRECT -> {
        val next = if (earlyDueDay == null) minOf(stage + 1, DAYS_UNTIL_NEXT.size) else stage
        Review(ayah, next, earlyDueDay ?: (today + daysAt(next)), at, timesFailed)
      }
      Grade.HESITATED -> {
        val dueDay = today + daysAt(stage)
        Review(ayah, stage, minOf(earlyDueDay ?: dueDay, dueDay), at, timesFailed)
      }
      Grade.WRONG -> Review(ayah, FIRST_STAGE, today + daysAt(FIRST_STAGE), at, timesFailed + 1)
    }
  }

  /** A mistake marked while reading, after the last review, counts like a wrong answer in it. */
  fun withMistakes(review: Review, mistakes: List<Mistake>, zone: TimeZone): Review =
    if (mistakes.any { it.markedAt > review.lastReviewedAt }) {
      val dayAfter = review.lastReviewedAt.localDay(zone) + daysAt(FIRST_STAGE)
      review.copy(stage = FIRST_STAGE, dueDay = minOf(review.dueDay, dayAfter))
    } else {
      review
    }

  private fun daysAt(stage: Int): Int = DAYS_UNTIL_NEXT[stage.coerceIn(1, DAYS_UNTIL_NEXT.size) - 1]
}
