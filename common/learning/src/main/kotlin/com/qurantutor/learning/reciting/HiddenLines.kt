package com.qurantutor.learning.reciting

import com.quran.data.model.SuraAyah

/** The part of a line that an ayah or a word takes up, in any unit that grows from left to right. */
data class LinePart(val ayah: SuraAyah, val line: Int, val left: Float, val right: Float)

/** How to hide ayahs on the lines of a page. */
data class HiddenLines(
  /**
   * For each line with something hidden, where that ends. What's hidden is always to the left of what's shown,
   * and a line with nothing to show is hidden up to [Float.POSITIVE_INFINITY].
   */
  val hiddenUpTo: Map<Int, Float>,
  /** What to put a blank in place of, with one for each line of an ayah. */
  val blanks: List<LinePart>
)

/** Without [words], the next ayah is only ever hidden or shown as a whole. They're in the order of the Quran. */
fun Hiding.linesToHide(page: Int, ayahs: List<LinePart>, words: List<LinePart> = emptyList()): HiddenLines {
  val shown = mutableListOf<LinePart>()
  val hidden = mutableListOf<LinePart>()
  val wordsOfNext = if (nextWords > 0) words.filter { it.ayah == next } else emptyList()
  val lastWord = wordsOfNext.getOrNull(nextWords - 1)

  ayahs.forEach { part ->
    when {
      !isHidden(page, part.ayah) -> shown += part
      lastWord == null || part.ayah != next || part.line > lastWord.line -> hidden += part
      part.line < lastWord.line -> shown += part
      else -> {
        val following = wordsOfNext.getOrNull(nextWords)?.takeIf { it.line == lastWord.line }
        val edge = if (following == null) part.left else (lastWord.left + following.right) / 2
        shown += part.copy(left = edge)
        if (edge > part.left) hidden += part.copy(right = edge)
      }
    }
  }

  val shownByLine = shown.groupBy { it.line }
  return HiddenLines(
    hidden.map { it.line }.distinct().associateWith { line ->
      shownByLine[line]?.minOf { it.left } ?: Float.POSITIVE_INFINITY
    },
    hidden
  )
}
