package com.qurantutor.feature.learning.revision

import com.quran.data.model.SuraAyah
import com.qurantutor.learning.revision.Grade
import com.qurantutor.learning.revision.RevisionPlan
import com.qurantutor.learning.revision.RevisionSettings

/** [marking] is an ayah that was just answered wrong, for the learner to say what went wrong. */
data class RevisionState(
  val screen: RevisionScreenState,
  val marking: SuraAyah?,
  val isSaveFailed: Boolean,
  val eventSink: (RevisionEvent) -> Unit
)

sealed interface RevisionScreenState {
  data object Loading : RevisionScreenState

  /** The Arabic text isn't on the device yet, so there is nothing to revise from. */
  data class MissingText(val isDownloading: Boolean) : RevisionScreenState

  data class Overview(
    val plan: RevisionPlan,
    val memorizedAyahs: Int,
    val settings: RevisionSettings
  ) : RevisionScreenState

  /**
   * [ayahs] are those of the page, with the last one before it if that's needed as a cue.
   * [current] is null once all of the page's ayahs have been answered.
   */
  data class Reciting(
    val page: Int,
    val ayahs: List<PageAyah>,
    val isRevealed: Boolean,
    val answered: Int,
    val total: Int,
    val canUndo: Boolean
  ) : RevisionScreenState {
    val current: PageAyah? get() = ayahs.firstOrNull { it.isAsked && it.grade == null }

    fun isVisible(ayah: PageAyah): Boolean =
      !ayah.isAsked || ayah.grade != null || (isRevealed && ayah == current)
  }

  /** [chosen] is null until the learner answers. */
  data class Drilling(val drill: Drill, val chosen: Int?, val number: Int, val total: Int) : RevisionScreenState

  data class Summary(
    val grades: Map<Grade, Int>,
    val drillsRight: Int,
    val drills: Int,
    val waiting: Int
  ) : RevisionScreenState
}

/** [isAsked] is false for ayahs that are only there to be read. */
data class PageAyah(val ayah: SuraAyah, val text: String, val isAsked: Boolean, val grade: Grade? = null)

sealed interface RevisionEvent {
  /** The records may have changed while another screen was open. */
  data object Refresh : RevisionEvent
  data class Start(val isExtra: Boolean) : RevisionEvent

  /** A session of the ayahs that the learner chose, whether or not they're due. */
  data class StartWith(val ayahs: List<SuraAyah>) : RevisionEvent
  data object Reveal : RevisionEvent
  data class Answer(val grade: Grade) : RevisionEvent
  data object UndoAnswer : RevisionEvent
  data class ChooseInDrill(val choice: Int) : RevisionEvent

  /** To the next page, drill or the summary. */
  data object Continue : RevisionEvent
  data object Leave : RevisionEvent
  data object DoneMarking : RevisionEvent
  data object DownloadText : RevisionEvent
  data class ChangeSettings(val settings: RevisionSettings) : RevisionEvent
  data object DismissError : RevisionEvent
}
