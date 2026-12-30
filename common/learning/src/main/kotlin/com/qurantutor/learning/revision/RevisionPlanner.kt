package com.qurantutor.learning.revision

import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.qurantutor.learning.mistakes.Mistake
import com.qurantutor.learning.mistakes.MistakeKind
import com.qurantutor.learning.mistakes.MistakesDao
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.first
import java.util.TimeZone

/** [mistakes] are only the current ones. */
data class RevisionRecords(
  val ranges: List<MemorizedRange>,
  val reviews: List<Review>,
  val mistakes: List<Mistake>
)

internal suspend fun revisionRecords(revisionDao: RevisionDao, mistakesDao: MistakesDao) = RevisionRecords(
  ranges = revisionDao.memorized().first(),
  reviews = revisionDao.reviews(),
  mistakes = mistakesDao.currentMistakes().first()
)

/**
 * [pages] are in the order of the Quran.
 * [waiting] is how many ayahs could be revised today, including those left out to keep the session short.
 * [mixUps] are the ayahs of the session that the learner has confused with each other.
 */
data class RevisionPlan(
  val pages: List<PlannedPage>,
  val waiting: Int,
  val revisedToday: Int,
  val mixUps: List<MixUp>
) {
  val ayahCount: Int get() = pages.sumOf { it.ayahs.size }
}

data class PlannedPage(val page: Int, val ayahs: List<SuraAyah>)

/** The learner was at [from] and carried on from [to]. */
data class MixUp(val from: SuraAyah, val to: SuraAyah)

internal fun Mistake.mixUp(): MixUp? =
  jumpedTo?.takeIf { kind == MistakeKind.JUMPED && it != ayah }?.let { MixUp(ayah, it) }

/** Picks what to revise from what is memorized and from every ayah with a mistake, memorized or not. */
class RevisionPlanner @Inject constructor(private val quranInfo: QuranInfo) {

  // in the order they're taken
  private enum class Reason { WEAK, NEW, DUE, NEVER_REVISED }

  private data class Candidate(val ayah: SuraAyah, val reason: Reason, val dueDay: Long)

  /** [isExtra] is for a learner who wants to go on after finishing the day's [ayahsPerDay]. */
  fun plan(
    records: RevisionRecords,
    today: Long,
    zone: TimeZone,
    ayahsPerDay: Int,
    isExtra: Boolean = false
  ): RevisionPlan {
    val reviews = records.reviews.associateBy { it.ayah }
    val mistakes = records.mistakes.groupBy { it.ayah }
    val revisedToday = records.revisedOn(today, zone)

    val ranges = records.ranges.flatMap { range ->
      (range.span.firstAyah..range.span.lastAyah).map { SuraAyah(range.span.sura, it) to range }
    }.toMap()
    val candidates = (ranges.keys + mistakes.keys)
      .filter { it !in revisedToday }
      .mapNotNull { candidate(it, ranges[it], reviews[it], mistakes[it].orEmpty(), today, zone) }
      .sortedWith(compareBy(Candidate::reason, Candidate::dueDay, Candidate::ayah))

    val limit = if (isExtra) ayahsPerDay else (ayahsPerDay - revisedToday.size).coerceAtLeast(0)
    val picked = candidates.take(limit).mapTo(mutableSetOf()) { it.ayah }
    return planOf(picked, records.mistakes.mapNotNull { it.mixUp() }, revisedToday, waiting = candidates.size)
  }

  /** [history] is every mistake, as a pair that was confused before is asked about again if both are in [ayahs]. */
  fun planFor(
    ayahs: List<SuraAyah>,
    records: RevisionRecords,
    history: List<Mistake>,
    today: Long,
    zone: TimeZone
  ): RevisionPlan {
    val chosen = ayahs.toSet()
    val mixUps = records.mistakes.mapNotNull { it.mixUp() } +
      history.mapNotNull { it.mixUp() }.filter { it.from in chosen && it.to in chosen }
    return planOf(chosen, mixUps, records.revisedOn(today, zone), waiting = chosen.size)
  }

  private fun planOf(
    picked: Set<SuraAyah>,
    mixUps: List<MixUp>,
    revisedToday: Set<SuraAyah>,
    waiting: Int
  ): RevisionPlan {
    val confused = mixUps.distinct()
    val partners = confused
      .filter { it.from in picked || it.to in picked }
      .flatMap { listOf(it.from, it.to) }
      .filter { it !in revisedToday }
    val ayahs = picked + partners

    return RevisionPlan(
      pages = ayahs.sorted()
        .groupBy { quranInfo.getPageFromSuraAyah(it.sura, it.ayah) }
        .map { (page, ayahs) -> PlannedPage(page, ayahs) },
      waiting = waiting,
      revisedToday = revisedToday.size,
      mixUps = confused.filter { it.from in ayahs || it.to in ayahs }
    )
  }

  private fun RevisionRecords.revisedOn(day: Long, zone: TimeZone): Set<SuraAyah> =
    reviews.filter { it.lastReviewedAt.localDay(zone) == day }.mapTo(mutableSetOf()) { it.ayah }

  /** Null if [ayah] can wait. */
  private fun candidate(
    ayah: SuraAyah,
    range: MemorizedRange?,
    lastReview: Review?,
    mistakes: List<Mistake>,
    today: Long,
    zone: TimeZone
  ): Candidate? {
    if (lastReview == null) {
      return if (mistakes.isNotEmpty()) {
        Candidate(ayah, Reason.WEAK, mistakes.minOf { it.markedAt.localDay(zone) })
      } else {
        val addedDay = checkNotNull(range).addedAt.localDay(zone)
        Candidate(ayah, if (range.isNewOn(today, zone)) Reason.NEW else Reason.NEVER_REVISED, addedDay)
      }
    }
    val review = RevisionSchedule.withMistakes(lastReview, mistakes, zone)
    val isDue = review.dueDay <= today
    val hasFailed = review.stage == RevisionSchedule.FIRST_STAGE && review.timesFailed > 0
    return when {
      isDue && (mistakes.isNotEmpty() || hasFailed) -> Candidate(ayah, Reason.WEAK, review.dueDay)
      range != null && range.isNewOn(today, zone) -> Candidate(ayah, Reason.NEW, review.dueDay)
      isDue -> Candidate(ayah, Reason.DUE, review.dueDay)
      else -> null
    }
  }

  private fun MemorizedRange.isNewOn(today: Long, zone: TimeZone): Boolean =
    isNew && today - addedAt.localDay(zone) < DAYS_NEW

  private companion object {
    /** How long something just memorized comes back every day. */
    const val DAYS_NEW = 7
  }
}
