package com.qurantutor.feature.learning.similar

import androidx.compose.runtime.Immutable
import com.quran.data.model.SuraAyah
import com.qurantutor.learning.similar.AyahSpan
import com.qurantutor.learning.similar.ComparedWord
import com.qurantutor.learning.similar.WordMatch
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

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

/** The learner's own passage and up to this many others can be compared at once. */
internal const val MAXIMUM_COMPARED = 2

/** Whether [other] can go under what is already being compared, which has to be about the same passage. */
internal fun List<AyahComparison>.canAdd(other: AyahComparison): Boolean =
  isEmpty() || (size < MAXIMUM_COMPARED && other !in this && other.here.span == first().here.span)

/**
 * The passages of a comparison one under the other, the learner's own first.
 * A word of it is marked if it differs from any of the others. They are each marked against it.
 */
internal fun List<AyahComparison>.stacked(): List<ComparedPassage> {
  val here = first().here
  val verses = here.verses.mapIndexed { verseIndex, verse ->
    val words = verse.words.mapIndexed { index, word ->
      val matches = map { it.here.verses[verseIndex].words[index].match }
      val match = listOf(WordMatch.DIFFERENT, WordMatch.UNRELATED).firstOrNull { it in matches } ?: WordMatch.SAME
      word.copy(match = match)
    }
    verse.copy(words = words.toImmutableList())
  }
  val following = firstNotNullOfOrNull { it.here.following }
  return listOf(here.copy(verses = verses.toImmutableList(), following = following)) + map { it.there }
}

/** [following] is the ayah after the passage, if what comes next is what learners confuse. */
@Immutable
data class ComparedPassage(
  val span: AyahSpan,
  val verses: ImmutableList<ComparedVerse>,
  val following: String? = null
)

@Immutable
data class ComparedVerse(val ayah: Int, val words: ImmutableList<ComparedWord>)
