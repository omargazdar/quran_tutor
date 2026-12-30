package com.qurantutor.learning.revision

import com.google.common.truth.Truth.assertThat
import com.quran.data.model.SuraAyah
import com.qurantutor.learning.mistakes.Mistake
import com.qurantutor.learning.mistakes.MistakeKind
import org.junit.Test
import java.util.TimeZone
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class RevisionScheduleTest {
  private val ayah = SuraAyah(27, 10)
  private val utc = TimeZone.getTimeZone("UTC")

  private fun day(day: Int) = Instant.fromEpochSeconds(0) + day.days + 9.hours

  @Test
  fun `an ayah that is always known waits longer and longer`() {
    var review = answer(null, Grade.CORRECT, day = 0)
    val waits = mutableListOf(review.dueDay)
    repeat(8) {
      val today = review.dueDay
      review = answer(review, Grade.CORRECT, today.toInt())
      waits += review.dueDay - today
    }
    assertThat(waits).containsExactly(2L, 4L, 7L, 14L, 30L, 60L, 120L, 120L, 120L).inOrder()
  }

  @Test
  fun `a hesitation keeps the ayah at its stage`() {
    val review = answer(Review(ayah, stage = 4, dueDay = 10, day(3), timesFailed = 1), Grade.HESITATED, day = 12)
    assertThat(review).isEqualTo(Review(ayah, stage = 4, dueDay = 19, day(12), timesFailed = 1))
  }

  @Test
  fun `a wrong answer brings the ayah back the next day`() {
    val review = answer(Review(ayah, stage = 7, dueDay = 100, day(40), timesFailed = 0), Grade.WRONG, day = 100)
    assertThat(review).isEqualTo(Review(ayah, stage = 1, dueDay = 101, day(100), timesFailed = 1))
  }

  @Test
  fun `knowing an ayah before it is due doesn't put it off`() {
    val before = Review(ayah, stage = 3, dueDay = 10, day(6), timesFailed = 0)
    assertThat(answer(before, Grade.CORRECT, day = 8)).isEqualTo(before.copy(lastReviewedAt = day(8)))
    assertThat(answer(before, Grade.HESITATED, day = 8).dueDay).isEqualTo(10)
    assertThat(answer(before, Grade.WRONG, day = 8).dueDay).isEqualTo(9)
  }

  @Test
  fun `a mistake marked after the last review brings the ayah back`() {
    val review = Review(ayah, stage = 6, dueDay = 50, day(20), timesFailed = 0)
    fun with(markedAt: Instant) =
      RevisionSchedule.withMistakes(review, listOf(Mistake("a", ayah, MistakeKind.FORGOT, markedAt)), utc)
    assertThat(with(day(30))).isEqualTo(review.copy(stage = 1, dueDay = 21))
    assertThat(with(day(10))).isEqualTo(review)
  }

  @Test
  fun `days change at the learner's own midnight`() {
    val riyadh = TimeZone.getTimeZone("Asia/Riyadh")
    val evening = Instant.parse("2027-01-01T20:59:00Z")
    val afterMidnight = Instant.parse("2027-01-01T21:01:00Z")
    assertThat(afterMidnight.localDay(riyadh)).isEqualTo(evening.localDay(riyadh) + 1)
    assertThat(afterMidnight.localDay(utc)).isEqualTo(evening.localDay(utc))
  }

  private fun answer(before: Review?, grade: Grade, day: Int) =
    RevisionSchedule.after(before, ayah, grade, day(day), utc)
}
