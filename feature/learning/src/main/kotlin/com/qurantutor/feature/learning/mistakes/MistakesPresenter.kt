package com.qurantutor.feature.learning.mistakes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.quran.data.model.SuraAyah
import com.quran.data.source.UthmaniAyahTextSource
import com.qurantutor.learning.mistakes.Mistake
import com.qurantutor.learning.mistakes.MistakesDao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** [suras] is null until the mistakes have loaded. */
data class MistakesState(
  val suras: List<SuraMistakes>?,
  val removed: RemovedMistake?,
  val isSaveFailed: Boolean,
  val eventSink: (MistakesEvent) -> Unit
)

data class SuraMistakes(val sura: Int, val items: List<MistakeItem>)

/** [ayahText] is null if the Arabic text isn't on the device. */
data class MistakeItem(val mistake: Mistake, val ayahText: String?)

data class RemovedMistake(val mistake: Mistake, val wasDeleted: Boolean)

sealed interface MistakesEvent {
  data class Clear(val mistake: Mistake) : MistakesEvent
  data class Delete(val mistake: Mistake) : MistakesEvent
  data class Undo(val removed: RemovedMistake) : MistakesEvent
  data class DismissUndo(val removed: RemovedMistake) : MistakesEvent
  data object DismissError : MistakesEvent
}

/** [scope] has to outlive the screen, so that changes are saved even if the learner leaves right away. */
class MistakesPresenter(
  private val mistakesDao: MistakesDao,
  private val textSource: UthmaniAyahTextSource,
  private val scope: CoroutineScope
) {
  private val texts = mutableMapOf<SuraAyah, String>()
  private var removed by mutableStateOf<RemovedMistake?>(null)
  private var isSaveFailed by mutableStateOf(false)

  @Composable
  fun present(): MistakesState {
    val suras by remember { mistakesDao.currentMistakes().map(::groupBySura) }.collectAsState(null)
    return MistakesState(suras, removed, isSaveFailed, ::onEvent)
  }

  private suspend fun groupBySura(mistakes: List<Mistake>): List<SuraMistakes> =
    mistakes
      // sorting keeps the newest first within each ayah
      .sortedBy { it.ayah }
      .map { MistakeItem(it, textOf(it.ayah)) }
      .groupBy { it.mistake.ayah.sura }
      .map { (sura, items) -> SuraMistakes(sura, items) }

  private suspend fun textOf(ayah: SuraAyah): String? =
    texts[ayah] ?: textSource.textOf(ayah)?.also { texts[ayah] = it }

  private fun onEvent(event: MistakesEvent) {
    when (event) {
      is MistakesEvent.Clear -> write {
        mistakesDao.clear(event.mistake.id)
        removed = RemovedMistake(event.mistake, wasDeleted = false)
      }
      is MistakesEvent.Delete -> write {
        mistakesDao.delete(event.mistake.id)
        removed = RemovedMistake(event.mistake, wasDeleted = true)
      }
      is MistakesEvent.Undo -> {
        dismiss(event.removed)
        write {
          val mistake = event.removed.mistake
          if (event.removed.wasDeleted) mistakesDao.add(mistake) else mistakesDao.undoClear(mistake.id)
        }
      }
      is MistakesEvent.DismissUndo -> dismiss(event.removed)
      MistakesEvent.DismissError -> isSaveFailed = false
    }
  }

  /** Does nothing if another mistake has been removed since. */
  private fun dismiss(old: RemovedMistake) {
    if (removed == old) removed = null
  }

  private fun write(block: suspend () -> Unit) {
    scope.launch(Dispatchers.Main.immediate) {
      try {
        block()
      } catch (exception: CancellationException) {
        throw exception
      } catch (_: Exception) {
        // storage can be full
        isSaveFailed = true
      }
    }
  }
}
