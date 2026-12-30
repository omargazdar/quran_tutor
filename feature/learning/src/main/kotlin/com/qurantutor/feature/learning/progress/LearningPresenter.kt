package com.qurantutor.feature.learning.progress

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.qurantutor.learning.progress.Progress
import com.qurantutor.learning.progress.ProgressTracker
import com.qurantutor.learning.revision.DailyRevision
import com.qurantutor.learning.revision.RevisionDao
import com.qurantutor.learning.revision.RevisionPlan
import com.qurantutor.learning.revision.size
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class LearningState(
  val plan: RevisionPlan,
  val memorizedAyahs: Int,
  val ayahsPerDay: Int,
  val progress: Progress
)

/** The records only change on other screens, so [refresh] whenever this one comes back. */
class LearningPresenter(
  private val revision: DailyRevision,
  private val revisionDao: RevisionDao,
  private val tracker: ProgressTracker,
  private val scope: CoroutineScope
) {
  private var loading: Job? = null

  /** Null until the records have loaded. */
  var state by mutableStateOf<LearningState?>(null)
    private set

  fun refresh() {
    loading?.cancel()
    loading = scope.launch(Dispatchers.Main.immediate) {
      try {
        state = LearningState(
          plan = revision.plan(),
          memorizedAyahs = revisionDao.memorized().first().sumOf { it.span.size },
          ayahsPerDay = revisionDao.settings().first().ayahsPerDay,
          progress = tracker.progress()
        )
      } catch (exception: CancellationException) {
        throw exception
      } catch (_: Exception) {
        // what was there stays, and it's tried again the next time
      }
    }
  }
}
