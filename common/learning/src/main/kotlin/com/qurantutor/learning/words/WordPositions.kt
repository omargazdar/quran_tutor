package com.qurantutor.learning.words

import com.quran.data.di.AppScope
import com.quran.data.model.SuraAyah
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Where a word is on a page. [line] counts from 0, and [left] and [right] are shares of the page's width. */
data class PositionedWord(val ayah: SuraAyah, val line: Int, val left: Float, val right: Float)

interface WordPositions {
  /** Every word of [page], in the order of the Quran. Pause marks aren't words. */
  suspend fun wordsOn(page: Int): List<PositionedWord>
}

/**
 * The positions that ship with the app, as the line-by-line pages it downloads only have those of whole ayahs.
 * They fit the 604 Madani pages. See word-positions/README.md in this module for where they come from.
 */
@ContributesBinding(AppScope::class)
class BundledWordPositions @Inject constructor() : WordPositions {

  override suspend fun wordsOn(page: Int): List<PositionedWord> = withContext(Dispatchers.IO) {
    val stream = checkNotNull(BundledWordPositions::class.java.getResourceAsStream(LIST_PATH)) {
      "The word positions are missing from the app"
    }
    val prefix = "$page "
    stream.bufferedReader().useLines { lines ->
      // the pages are in order, so there's no need to read on after this one
      lines.dropWhile { !it.startsWith(prefix) }
        .takeWhile { it.startsWith(prefix) }
        .flatMap { parseWords(it) }
        .toList()
    }
  }

  private companion object {
    // the full path, because a release build renames packages but not the files in them
    const val LIST_PATH = "/com/qurantutor/learning/word_positions.txt"
  }
}

/** Reads a line such as "3 0 2:6 1174-1400 1080-1165", with the page, the line on it, the ayah and its words. */
internal fun parseWords(line: String): List<PositionedWord> {
  val parts = line.split(' ')
  val (sura, ayah) = parts[2].split(':').map { it.toInt() }
  return parts.drop(3).map { word ->
    val (left, right) = word.split('-').map { it.toInt() / PAGE_WIDTH }
    PositionedWord(SuraAyah(sura, ayah), parts[1].toInt(), left, right)
  }
}

/** The width that the positions were measured at. */
private const val PAGE_WIDTH = 1440f
