package com.qurantutor.learning.revision

import com.quran.data.model.SuraAyah
import com.qurantutor.learning.mistakes.MistakesDao
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.TimeZone
import java.util.UUID
import kotlin.time.Clock

/** What it takes to undo an answer. */
data class RecordedAnswer(val ayah: SuraAyah, val before: Review?, val logId: String)

/** Plans sessions from the learner's records, and records the answers. */
class DailyRevision(
  private val revisionDao: RevisionDao,
  private val mistakesDao: MistakesDao,
  private val planner: RevisionPlanner,
  private val clock: Clock,
  private val zone: () -> TimeZone,
  private val dispatcher: CoroutineDispatcher
) {
  @Inject constructor(revisionDao: RevisionDao, mistakesDao: MistakesDao, planner: RevisionPlanner) :
    this(revisionDao, mistakesDao, planner, Clock.System, TimeZone::getDefault, Dispatchers.Default)

  suspend fun plan(isExtra: Boolean = false): RevisionPlan = withContext(dispatcher) {
    val zone = zone()
    val ayahsPerDay = revisionDao.settings().first().ayahsPerDay
    planner.plan(revisionRecords(revisionDao, mistakesDao), clock.now().localDay(zone), zone, ayahsPerDay, isExtra)
  }

  /** For [ayahs] that the learner chose to work on, whether or not they're due. */
  suspend fun planFor(ayahs: List<SuraAyah>): RevisionPlan = withContext(dispatcher) {
    val zone = zone()
    val records = revisionRecords(revisionDao, mistakesDao)
    planner.planFor(ayahs, records, mistakesDao.history(), clock.now().localDay(zone), zone)
  }

  suspend fun record(ayah: SuraAyah, grade: Grade): RecordedAnswer {
    val zone = zone()
    val before = revisionDao.reviews().find { it.ayah == ayah }
    val mistakes = mistakesDao.currentMistakes().first().filter { it.ayah == ayah }
    val standing = before?.let { RevisionSchedule.withMistakes(it, mistakes, zone) }
    val answer = RecordedAnswer(ayah, before, UUID.randomUUID().toString())
    revisionDao.saveReview(RevisionSchedule.after(standing, ayah, grade, clock.now(), zone), grade, answer.logId)
    return answer
  }

  suspend fun undo(answer: RecordedAnswer) = revisionDao.undoReview(answer.ayah, answer.before, answer.logId)
}
