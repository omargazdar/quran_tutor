package com.qurantutor.learning.revision

import com.google.common.truth.Truth.assertThat
import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.pages.data.madani.MadaniDataSource
import com.qurantutor.learning.mistakes.Mistake
import com.qurantutor.learning.mistakes.MistakeKind
import com.qurantutor.learning.similar.AyahSpan
import org.junit.Test
import java.util.TimeZone
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class RevisionPlannerTest {
  private val utc = TimeZone.getTimeZone("UTC")
  private val planner = RevisionPlanner(QuranInfo(MadaniDataSource()))

  private fun day(day: Int) = Instant.fromEpochSeconds(0) + day.days
  private fun mistake(ayah: SuraAyah, day: Int, jumpedTo: SuraAyah? = null): Mistake {
    val kind = if (jumpedTo == null) MistakeKind.FORGOT else MistakeKind.JUMPED
    return Mistake("$ayah", ayah, kind, day(day), jumpedTo = jumpedTo)
  }
  private fun range(sura: Int, first: Int, last: Int, addedOn: Int = 0, isNew: Boolean = false) =
    MemorizedRange(AyahSpan(sura, first, last), day(addedOn), isNew)
  private fun review(ayah: SuraAyah, dueDay: Long, on: Int, stage: Int = 3, timesFailed: Int = 0) =
    Review(ayah, stage, dueDay, day(on), timesFailed)

  @Test
  fun `a mistake is enough to have something to revise`() {
    val plan = plan(today = 5, mistakes = listOf(mistake(SuraAyah(27, 10), day = 5)))
    assertThat(plan.pages).containsExactly(PlannedPage(377, listOf(SuraAyah(27, 10))))
  }

  @Test
  fun `weak ayahs come before new ones, then those due, then those never revised`() {
    val plan = { limit: Int ->
      plan(
        today = 20,
        limit = limit,
        ranges = listOf(range(2, 1, 3), range(3, 1, 1, addedOn = 18, isNew = true)),
        reviews = listOf(
          review(SuraAyah(2, 2), dueDay = 15, on = 11),
          review(SuraAyah(2, 3), dueDay = 20, on = 19, stage = 1, timesFailed = 1)
        )
      ).ayahs()
    }
    assertThat(plan(1)).containsExactly(SuraAyah(2, 3))
    assertThat(plan(2)).containsExactly(SuraAyah(2, 3), SuraAyah(3, 1))
    assertThat(plan(3)).containsExactly(SuraAyah(2, 2), SuraAyah(2, 3), SuraAyah(3, 1)).inOrder()
    assertThat(plan(4)).hasSize(4)
  }

  @Test
  fun `something just memorized comes back every day for a week`() {
    val ranges = listOf(range(112, 1, 1, addedOn = 10, isNew = true))
    val reviews = listOf(review(SuraAyah(112, 1), dueDay = 40, on = 15))
    assertThat(plan(today = 16, ranges = ranges, reviews = reviews).ayahs()).hasSize(1)
    assertThat(plan(today = 17, ranges = ranges, reviews = reviews).ayahs()).isEmpty()
  }

  @Test
  fun `what is being memorized now comes before the rest of the week, and each part is counted`() {
    val jump = mistake(SuraAyah(27, 10), day = 18, jumpedTo = SuraAyah(28, 31))
    val plan = { limit: Int ->
      plan(
        today = 20,
        limit = limit,
        ranges = listOf(range(2, 1, 1), range(3, 1, 2, addedOn = 18, isNew = true)),
        reviews = listOf(review(SuraAyah(3, 1), dueDay = 20, on = 19), review(SuraAyah(2, 1), dueDay = 15, on = 11)),
        mistakes = listOf(jump)
      )
    }
    assertThat(plan(2).parts)
      .containsExactly(SessionPart.WEAK, 1, SessionPart.NEW, 1, SessionPart.MIXED_UP, 1)
    assertThat(plan(4).parts).containsExactly(
      SessionPart.WEAK, 1, SessionPart.NEW, 1, SessionPart.RECENT, 1, SessionPart.DUE, 1, SessionPart.MIXED_UP, 1
    )
    assertThat(plan(4).parts.values.sum()).isEqualTo(plan(4).ayahCount)
  }

  @Test
  fun `an ayah isn't asked twice in a day, and counts towards the day`() {
    val ranges = listOf(range(2, 1, 50))
    val reviews = listOf(review(SuraAyah(2, 1), dueDay = 21, on = 20), review(SuraAyah(2, 2), dueDay = 21, on = 20))
    val plan = plan(today = 20, limit = 3, ranges = ranges, reviews = reviews)
    assertThat(plan.ayahs()).containsExactly(SuraAyah(2, 3))
    assertThat(plan.revisedToday).isEqualTo(2)
    assertThat(plan.waiting).isEqualTo(48)

    assertThat(plan(today = 20, limit = 2, ranges = ranges, reviews = reviews).ayahs()).isEmpty()
    assertThat(plan(today = 20, limit = 2, ranges = ranges, reviews = reviews, isExtra = true).ayahs())
      .containsExactly(SuraAyah(2, 3), SuraAyah(2, 4))
  }

  @Test
  fun `an ayah confused with another brings it along`() {
    val jump = mistake(SuraAyah(27, 10), day = 1, jumpedTo = SuraAyah(28, 31))
    val plan = plan(today = 2, limit = 1, mistakes = listOf(jump))
    assertThat(plan.ayahs()).containsExactly(SuraAyah(27, 10), SuraAyah(28, 31)).inOrder()
    assertThat(plan.mixUps).containsExactly(MixUp(SuraAyah(27, 10), SuraAyah(28, 31)))
  }

  @Test
  fun `a mix-up waits until one of its ayahs is due`() {
    val jump = mistake(SuraAyah(27, 10), day = 1, jumpedTo = SuraAyah(28, 31))
    val reviews = listOf(review(SuraAyah(27, 10), dueDay = 9, on = 5))
    assertThat(plan(today = 8, mistakes = listOf(jump), reviews = reviews).mixUps).isEmpty()
    assertThat(plan(today = 9, mistakes = listOf(jump), reviews = reviews).mixUps).hasSize(1)
  }

  @Test
  fun `the whole Quran can be planned`() {
    val quranInfo = QuranInfo(MadaniDataSource())
    val ranges = (1..SURA_COUNT).map { MemorizedRange(quranInfo.spanOfSura(it), day(0), isNew = false) }
    val plan = plan(today = 0, limit = 7, ranges = ranges)
    assertThat(plan.waiting).isEqualTo(6236)
    assertThat(plan.pages).containsExactly(PlannedPage(1, (1..7).map { SuraAyah(1, it) }))
  }

  private fun RevisionPlan.ayahs() = pages.flatMap { it.ayahs }

  private fun plan(
    today: Long,
    limit: Int = 20,
    ranges: List<MemorizedRange> = emptyList(),
    reviews: List<Review> = emptyList(),
    mistakes: List<Mistake> = emptyList(),
    isExtra: Boolean = false
  ) = planner.plan(RevisionRecords(ranges, reviews, mistakes), today, utc, limit, isExtra)
}
