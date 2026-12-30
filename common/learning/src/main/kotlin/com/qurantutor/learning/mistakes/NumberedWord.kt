package com.qurantutor.learning.mistakes

import com.qurantutor.learning.similar.comparisonKey
import com.qurantutor.learning.similar.splitIntoWords

/** [text] is exactly as it was given. [position] counts from 1, and is null for a pause mark on its own. */
data class NumberedWord(val text: String, val position: Int?)

fun String.numberedWords(): List<NumberedWord> {
  var position = 0
  return splitIntoWords().map { word ->
    NumberedWord(word, if (word.comparisonKey().isEmpty()) null else ++position)
  }
}
