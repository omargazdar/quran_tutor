package com.qurantutor.feature.learning.similar

import com.quran.data.core.QuranInfo
import com.quran.data.model.QuranText
import com.quran.data.model.SuraAyah
import com.quran.data.source.UthmaniAyahTextSource
import com.qurantutor.learning.similar.AyahSpan
import com.qurantutor.learning.similar.ComparedWord
import com.qurantutor.learning.similar.SimilarAyah
import com.qurantutor.learning.similar.SimilarAyahsSource
import com.qurantutor.learning.similar.compareWords
import com.qurantutor.learning.similar.splitIntoWords
import dev.zacsweers.metro.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Finds what is similar to an ayah and compares the wording, using only the app's own Arabic text. */
class SimilarAyahsLoader @Inject constructor(
  private val similarAyahs: SimilarAyahsSource,
  private val textSource: UthmaniAyahTextSource,
  private val quranInfo: QuranInfo
) {
  suspend fun load(start: SuraAyah, end: SuraAyah): SimilarAyahsState = withContext(Dispatchers.Default) {
    val comparisons = mutableListOf<AyahComparison>()
    val identical = sortedSetOf<AyahSpan>()
    for (similar in similarAyahs.similarTo(start, end)) {
      val here = versesOf(similar.here) ?: return@withContext SimilarAyahsState.MissingText
      val there = versesOf(similar.there) ?: return@withContext SimilarAyahsState.MissingText
      val words = compareWords(here.joinedText(), there.joinedText())
      if (words.isIdentical && !similar.isAboutWhatFollows) {
        identical += similar.there
      } else {
        comparisons += AyahComparison(
          here = passage(similar.here, here, words.first, similar),
          there = passage(similar.there, there, words.second, similar)
        )
      }
    }
    SimilarAyahsState.Loaded(
      start = start,
      end = end,
      comparisons = comparisons.toImmutableList(),
      identical = identical.toList().toImmutableList(),
      othersOnPage = othersOnPage(start, end).toImmutableList()
    )
  }

  private suspend fun othersOnPage(start: SuraAyah, end: SuraAyah): List<SuraAyah> {
    val (startSura, startAyah, endSura, endAyah) =
      quranInfo.getPageBounds(quranInfo.getPageFromSuraAyah(start.sura, start.ayah))
    val first = SuraAyah(startSura, startAyah)
    val last = SuraAyah(endSura, endAyah)
    return similarAyahs.similarTo(first, last)
      .filterNot { it.here.overlaps(start, end) }
      // a passage can begin on the page before
      .map { maxOf(it.here.start, first) }
      .distinct()
      .sorted()
  }

  /** Returns null unless every ayah of [span] is there. */
  private suspend fun versesOf(span: AyahSpan): List<QuranText>? =
    textSource.getUthmaniVerses(span.start, span.end)
      .takeIf { verses -> verses.map { it.ayah } == (span.firstAyah..span.lastAyah).toList() }

  private fun List<QuranText>.joinedText(): String = joinToString(" ") { it.text }

  private suspend fun passage(
    span: AyahSpan,
    verses: List<QuranText>,
    words: List<ComparedWord>,
    similar: SimilarAyah
  ): ComparedPassage {
    val remaining = words.iterator()
    val compared = verses.map { verse ->
      ComparedVerse(verse.ayah, verse.text.splitIntoWords().map { remaining.next() }.toImmutableList())
    }
    val following = if (similar.isAboutWhatFollows && span.lastAyah < quranInfo.getNumberOfAyahs(span.sura)) {
      val next = SuraAyah(span.sura, span.lastAyah + 1)
      textSource.getUthmaniVerses(next, next).singleOrNull()?.text?.trim()
    } else {
      null
    }
    return ComparedPassage(span, compared.toImmutableList(), following)
  }
}
