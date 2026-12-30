package com.qurantutor.learning.mistakes

import com.quran.data.model.SuraAyah
import kotlin.time.Instant

/** [storedName] is what learners' databases hold, so it can never change. */
enum class MistakeKind(val storedName: String) {
  FORGOT("forgot"),
  WRONG_WORD("wrong_word"),
  WRONG_VOWEL("wrong_vowel"),

  /** Carried on from another place, usually one that's worded alike. */
  JUMPED("jumped")
}

/**
 * [word] is null if the mistake is about the whole ayah.
 * [jumpedTo] is null unless the kind is [MistakeKind.JUMPED], and also if the learner wasn't sure where.
 */
data class Mistake(
  val id: String,
  val ayah: SuraAyah,
  val kind: MistakeKind,
  val markedAt: Instant,
  val word: MarkedWord? = null,
  val jumpedTo: SuraAyah? = null
)

/** [position] counts from 1 and leaves out pause marks, out of [wordsInAyah]. */
data class MarkedWord(val position: Int, val wordsInAyah: Int)

/**
 * Which words of an ayah to mark on a page that splits it into [wordsOnPage] words.
 * Null means the whole ayah, which is also the answer if the page counts words differently, rather than
 * marking the wrong one.
 */
fun wordsToMark(mistakes: List<Mistake>, wordsOnPage: Int): Set<Int>? {
  val words = mistakes.map { mistake -> mistake.word?.takeIf { it.wordsInAyah == wordsOnPage }?.position }
  return if (null in words) null else words.filterNotNull().toSet()
}
