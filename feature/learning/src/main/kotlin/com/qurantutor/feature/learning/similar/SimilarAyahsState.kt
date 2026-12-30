package com.qurantutor.feature.learning.similar

import androidx.compose.runtime.Immutable
import com.quran.data.model.SuraAyah
import com.qurantutor.learning.similar.AyahSpan
import com.qurantutor.learning.similar.ComparedWord
import kotlinx.collections.immutable.ImmutableList

@Immutable
sealed interface SimilarAyahsState {
  data object Loading : SimilarAyahsState

  /** The Arabic text isn't on the device yet, so there is nothing to show an ayah from. */
  data object MissingText : SimilarAyahsState

  /**
   * [identical] holds the places where the wording is exactly the same, which need no comparing.
   * [othersOnPage] are the other ayahs of the page that have similar ones.
   */
  data class Loaded(
    val start: SuraAyah,
    val end: SuraAyah,
    val comparisons: ImmutableList<AyahComparison>,
    val identical: ImmutableList<AyahSpan>,
    val othersOnPage: ImmutableList<SuraAyah>
  ) : SimilarAyahsState
}

@Immutable
data class AyahComparison(val here: ComparedPassage, val there: ComparedPassage)

/** [following] is the ayah after the passage, if what comes next is what learners confuse. */
@Immutable
data class ComparedPassage(
  val span: AyahSpan,
  val verses: ImmutableList<ComparedVerse>,
  val following: String? = null
)

@Immutable
data class ComparedVerse(val ayah: Int, val words: ImmutableList<ComparedWord>)
