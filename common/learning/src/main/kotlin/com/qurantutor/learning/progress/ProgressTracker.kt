package com.qurantutor.learning.progress

import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.qurantutor.learning.mistakes.Mistake
import com.qurantutor.learning.mistakes.MistakesDao
import com.qurantutor.learning.revision.Review
import com.qurantutor.learning.revision.RevisionDao
import com.qurantutor.learning.revision.RevisionRecords
import com.qurantutor.learning.revision.RevisionSchedule
import com.qurantutor.learning.revision.localDay
import com.qurantutor.learning.revision.mixUp
import com.qurantutor.learning.revision.revisionRecords
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.TimeZone
import kotlin.time.Clock

/** Works out how the learner is doing from their mistakes and their answers in revision. */
class ProgressTracker(
  private val revisionDao: RevisionDao,
  private val mistakesDao: MistakesDao,
  private val quranInfo: QuranInfo,
  private val clock: Clock,
  private val zone: () -> TimeZone,
  private val dispatcher: CoroutineDispatcher
) {
  @Inject constructor(revisionDao: RevisionDao, mistakesDao: MistakesDao, quranInfo: QuranInfo) :
    this(revisionDao, mistakesDao, quranInfo, Clock.System, TimeZone::getDefault, Dispatchers.Default)

  suspend fun progress(): Progress = withContext(dispatcher) {
    val zone = zone()
    val records = revisionRecords(revisionDao, mistakesDao)
    val history = mistakesDao.history()
    val strengths = strengths(records, zone)
    val reviewedAt = records.reviews.associate { it.ayah to it.lastReviewedAt }
    Progress(
      pages = pages(strengths, records.mistakes),
      weakAyahs = strengths.filterValues { it == Strength.WEAK }.keys
        .sortedWith(compareBy<SuraAyah> { reviewedAt[it] }.thenBy { it }),
      confusedPairs = confusedPairs(history),
      weeks = weeks(history, clock.now().localDay(zone), zone)
    )
  }

  private fun strengths(records: RevisionRecords, zone: TimeZone): Map<SuraAyah, Strength> {
    val reviews = records.reviews.associateBy { it.ayah }
    val mistakes = records.mistakes.groupBy { it.ayah }
    val memorized = records.ranges.flatMap { (span) ->
      (span.firstAyah..span.lastAyah).map { SuraAyah(span.sura, it) }
    }
    return (memorized + mistakes.keys).associateWith {
      strengthOf(reviews[it], mistakes[it].orEmpty(), zone)
    }
  }

  private fun strengthOf(lastReview: Review?, mistakes: List<Mistake>, zone: TimeZone): Strength {
    if (lastReview == null) return if (mistakes.isEmpty()) Strength.NOT_REVISED else Strength.WEAK
    val review = RevisionSchedule.withMistakes(lastReview, mistakes, zone)
    return when {
      review.stage == RevisionSchedule.FIRST_STAGE && (review.timesFailed > 0 || mistakes.isNotEmpty()) -> Strength.WEAK
      review.stage >= STRONG_STAGE && mistakes.isEmpty() -> Strength.STRONG
      else -> Strength.FAIR
    }
  }

  private fun pages(strengths: Map<SuraAyah, Strength>, mistakes: List<Mistake>): List<PageProgress> {
    val ayahsByPage = strengths.keys.sorted().groupBy { pageOf(it) }
    val mistakesByPage = mistakes.groupingBy { pageOf(it.ayah) }.eachCount()
    return (1 + quranInfo.skip..quranInfo.numberOfPages).map { page ->
      PageProgress(
        page = page,
        juz = quranInfo.getJuzFromPage(page),
        ayahs = ayahsByPage[page].orEmpty().associateWith { strengths.getValue(it) },
        mistakes = mistakesByPage[page] ?: 0
      )
    }
  }

  private fun pageOf(ayah: SuraAyah) = quranInfo.getPageFromSuraAyah(ayah.sura, ayah.ayah)

  /** The most confused first, and the latest first among those confused as often. */
  private fun confusedPairs(history: List<Mistake>): List<ConfusedPair> =
    history.mapNotNull { it.mixUp() }
      .groupingBy { (from, to) -> minOf(from, to) to maxOf(from, to) }
      .eachCount()
      .map { (pair, times) -> ConfusedPair(pair.first, pair.second, times) }
      .sortedByDescending { it.times }

  /** The oldest first, ending with the seven days up to [today]. */
  private fun weeks(history: List<Mistake>, today: Long, zone: TimeZone): List<MistakeWeek> {
    val days = history.map { it.markedAt.localDay(zone) }
    return (WEEKS - 1 downTo 0).map { weeksAgo ->
      val lastDay = today - weeksAgo * 7
      val firstDay = lastDay - 6
      MistakeWeek(firstDay, days.count { it in firstDay..lastDay })
    }
  }

  private companion object {
    /** Where an ayah is left for two weeks. */
    const val STRONG_STAGE = 5
    const val WEEKS = 8
  }
}
