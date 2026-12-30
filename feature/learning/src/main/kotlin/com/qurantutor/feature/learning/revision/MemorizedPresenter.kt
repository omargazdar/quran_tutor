package com.qurantutor.feature.learning.revision

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.quran.data.core.QuranInfo
import com.qurantutor.learning.revision.Coverage
import com.qurantutor.learning.revision.JUZ_COUNT
import com.qurantutor.learning.revision.MemorizedRange
import com.qurantutor.learning.revision.RevisionDao
import com.qurantutor.learning.revision.SURA_COUNT
import com.qurantutor.learning.revision.coverageOf
import com.qurantutor.learning.revision.size
import com.qurantutor.learning.revision.spanOfSura
import com.qurantutor.learning.revision.spansOfJuz
import com.qurantutor.learning.revision.spansOfPages
import com.qurantutor.learning.similar.AyahSpan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.time.Clock

/**
 * [suras] and [juz] are in order, and empty until they have loaded.
 * [pages] is how much is memorized of the pages in the two fields, or null if those aren't pages.
 */
data class MemorizedState(
  val memorizedAyahs: Int,
  val suras: List<Coverage>,
  val juz: List<Coverage>,
  val firstPage: TextFieldState,
  val lastPage: TextFieldState,
  val pages: Coverage?,
  val lastPageOfQuran: Int,
  val isAddingNew: Boolean,
  val isSaveFailed: Boolean,
  val eventSink: (MemorizedEvent) -> Unit
)

sealed interface MemorizedEvent {
  data class ToggleSura(val sura: Int) : MemorizedEvent
  data class ToggleJuz(val juz: Int) : MemorizedEvent
  data object TogglePages : MemorizedEvent
  data class SetAddingNew(val isNew: Boolean) : MemorizedEvent
}

/** [scope] has to outlive the screen, so that changes are saved even if the learner leaves right away. */
class MemorizedPresenter(
  private val revisionDao: RevisionDao,
  private val quranInfo: QuranInfo,
  private val scope: CoroutineScope
) {
  private val firstPage = TextFieldState()
  private val lastPage = TextFieldState()
  private var isAddingNew by mutableStateOf(false)
  private var isSaveFailed by mutableStateOf(false)

  @Composable
  fun present(): MemorizedState {
    val ranges by remember { revisionDao.memorized() }.collectAsState(null)
    val suras = remember(ranges) {
      ranges?.let { ranges -> (1..SURA_COUNT).map { ranges.coverageOf(listOf(quranInfo.spanOfSura(it))) } }
    }
    val juz = remember(ranges) {
      ranges?.let { ranges -> (1..JUZ_COUNT).map { ranges.coverageOf(quranInfo.spansOfJuz(it)) } }
    }
    val memorized = ranges.orEmpty()
    val pageSpans = enteredPages()
    return MemorizedState(
      memorizedAyahs = memorized.sumOf { it.span.size },
      suras = suras.orEmpty(),
      juz = juz.orEmpty(),
      firstPage = firstPage,
      lastPage = lastPage,
      pages = pageSpans?.let { memorized.coverageOf(it) },
      lastPageOfQuran = quranInfo.numberOfPages,
      isAddingNew = isAddingNew,
      isSaveFailed = isSaveFailed
    ) { event -> onEvent(event, memorized) }
  }

  private fun onEvent(event: MemorizedEvent, memorized: List<MemorizedRange>) {
    when (event) {
      is MemorizedEvent.ToggleSura -> toggle(listOf(quranInfo.spanOfSura(event.sura)), memorized)
      is MemorizedEvent.ToggleJuz -> toggle(quranInfo.spansOfJuz(event.juz), memorized)
      MemorizedEvent.TogglePages -> enteredPages()?.let { toggle(it, memorized) }
      is MemorizedEvent.SetAddingNew -> isAddingNew = event.isNew
    }
  }

  /** Only the first page is needed for a single one. */
  private fun enteredPages(): List<AyahSpan>? {
    val pages = 1..quranInfo.numberOfPages
    val first = firstPage.text.toString().trim().toIntOrNull()?.takeIf { it in pages } ?: return null
    val lastText = lastPage.text.toString().trim()
    val last = if (lastText.isEmpty()) first else lastText.toIntOrNull()?.takeIf { it in pages && it >= first }
    return last?.let { quranInfo.spansOfPages(first, it) }
  }

  private fun toggle(spans: List<AyahSpan>, memorized: List<MemorizedRange>) {
    isSaveFailed = false
    scope.launch(Dispatchers.Main.immediate) {
      try {
        if (memorized.coverageOf(spans) == Coverage.ALL) {
          revisionDao.removeMemorized(spans)
        } else {
          revisionDao.addMemorized(spans, Clock.System.now(), isAddingNew)
        }
      } catch (exception: CancellationException) {
        throw exception
      } catch (_: Exception) {
        // storage can be full
        isSaveFailed = true
      }
    }
  }
}
