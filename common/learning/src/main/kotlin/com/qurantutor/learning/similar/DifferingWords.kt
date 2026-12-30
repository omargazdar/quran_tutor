package com.qurantutor.learning.similar

import com.quran.data.dao.Settings
import com.quran.data.model.SuraAyah
import com.quran.data.source.UthmaniAyahTextSource
import com.qurantutor.learning.text.ArabicTextStatus
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext

/**
 * The words of an ayah to color, counted from 1. [wordCount] is how many words the ayah has, because a page
 * that counts them differently would color the wrong ones.
 */
data class MarkedWords(val positions: Set<Int>, val wordCount: Int)

/** Finds the words that tell an ayah from the ones similar to it, to color them on the page. */
class DifferingWords @Inject constructor(
  private val similarAyahs: SimilarAyahsSource,
  private val textSource: UthmaniAyahTextSource,
  private val textStatus: ArabicTextStatus,
  private val settings: Settings
) {
  /** Starts empty, so that a page never waits for this. Fills in once the setting is on and the text is there. */
  @OptIn(ExperimentalCoroutinesApi::class)
  fun between(start: SuraAyah, end: SuraAyah): Flow<Map<SuraAyah, MarkedWords>> =
    combine(settings.shouldMarkDifferingWordsFlow(), textStatus.isReady) { shouldMark, isReady -> shouldMark && isReady }
      .distinctUntilChanged()
      .mapLatest { canMark -> if (canMark) find(start, end) else emptyMap() }
      .onStart { emit(emptyMap()) }
      .distinctUntilChanged()

  internal suspend fun find(start: SuraAyah, end: SuraAyah): Map<SuraAyah, MarkedWords> =
    withContext(Dispatchers.Default) {
      val passages = mutableMapOf<AyahSpan, List<Word>>()
      suspend fun wordsOf(span: AyahSpan) = passages.getOrPut(span) { readWords(span) }

      val refrains = (start.sura..end.sura).associateWith { refrainsOf(it) }
      // a refrain is met all through its sura, so what it's like elsewhere would only be in the way
      fun isRefrainElsewhere(similar: SimilarAyah, here: List<Word>) =
        similar.there.sura != similar.here.sura && here.map { it.key } in refrains.getValue(similar.here.sura)

      val differences = similarAyahs.similarTo(start, end).flatMap { similar ->
        val here = wordsOf(similar.here)
        if (isRefrainElsewhere(similar, here)) return@flatMap emptyList()
        differences(here, wordsOf(similar.there), similar.there).filterKeys { it in start..end }.toList()
      }
      differences.groupBy({ it.first }, { it.second })
        .mapValues { (ayah, inAyah) ->
          val wordCount = wordsOf(AyahSpan(ayah.sura, ayah.ayah, ayah.ayah)).size
          MarkedWords(closestDifferences(inAyah, wordCount), wordCount)
        }
        .filterValues { it.positions.isNotEmpty() }
    }

  /** The wording of each ayah that comes again and again in the sura. */
  private suspend fun refrainsOf(sura: Int): Set<List<String>> =
    readWords(AyahSpan(sura, 1, MOST_AYAHS))
      .groupBy { it.ayah }.values
      .groupingBy { words -> words.map { it.key } }.eachCount()
      .filterValues { it >= REFRAIN_COUNT }.keys

  private suspend fun readWords(span: AyahSpan): List<Word> =
    textSource.getUthmaniVerses(span.start, span.end).flatMap { verse ->
      numberedWords(SuraAyah(verse.sura, verse.ayah), verse.text)
    }
}

// as many ayahs as the longest sura has
private const val MOST_AYAHS = 286
private const val REFRAIN_COUNT = 3

internal fun numberedWords(ayah: SuraAyah, text: String): List<Word> =
  text.splitIntoWords()
    .map { it.comparisonKey() }
    // a pause mark on its own isn't a word
    .filter { it.isNotEmpty() }
    .mapIndexed { index, key -> Word(ayah, index + 1, key) }

internal class Word(val ayah: SuraAyah, val position: Int, val key: String)

/** The words of one ayah that differ from one similar place. [likeness] is the share of words in common. */
internal class Difference(val positions: Set<Int>, val likeness: Float, val from: AyahSpan)

internal fun differences(here: List<Word>, there: List<Word>, from: AyahSpan): Map<SuraAyah, Difference> {
  val hereKeys = here.map { it.key }
  val thereKeys = there.map { it.key }
  val likeness = 2f * sharedRuns(hereKeys, thereKeys).sumOf { it.length } / (here.size + there.size).coerceAtLeast(1)
  return tellingWords(hereKeys, thereKeys)
    .map { here[it] }
    .groupBy({ it.ayah }, { it.position })
    .mapValues { (_, positions) -> Difference(positions.toSet(), likeness, from) }
}

/**
 * An ayah can be similar to many others, and coloring every difference would color nearly all of it. So the
 * places most like it come first, and one that would color too much is left for the Similar ayahs panel.
 */
internal fun closestDifferences(differences: List<Difference>, wordCount: Int): Set<Int> {
  val limit = maxOf(MIN_LIMIT, (wordCount * MAX_SHARE).toInt())
  return differences
    .sortedWith(compareByDescending(Difference::likeness).thenBy(Difference::from))
    .fold(emptySet<Int>()) { marked, difference ->
      (marked + difference.positions).takeIf { it.size <= limit } ?: marked
    }
}

private const val MIN_LIMIT = 4
private const val MAX_SHARE = 0.4f

/**
 * The indices in [here] of the words worth coloring. Where the texts part for a few words and meet again, that is
 * all of them. Where they part for longer, it is only the words that have a lookalike, such as in 26:16 and 20:47,
 * or else the first word after what they share, such as in 55:54 and 55:76.
 */
internal fun tellingWords(here: List<String>, there: List<String>): Set<Int> {
  val runs = sharedRuns(here, there)
  if (runs.isEmpty()) return emptySet()

  val telling = mutableSetOf<Int>()
  var hereStart = 0
  var thereStart = 0
  for (run in runs + Run(here.size, there.size, 0)) {
    val hereGap = hereStart until run.first
    val thereGap = thereStart until run.second
    if (hereGap.count() <= SHORT_GAP && thereGap.count() <= SHORT_GAP) {
      telling += hereGap
    } else {
      val lookalikes = thereGap.besideSharedWords(there.size).map { there[it] }
      val withLookalike = hereGap.besideSharedWords(here.size).filter { index ->
        lookalikes.any { here[index].looksLike(it) }
      }
      telling += withLookalike.ifEmpty { listOfNotNull(hereGap.firstOrNull()?.takeIf { it > 0 }) }
    }
    hereStart = run.first + run.length
    thereStart = run.second + run.length
  }
  return telling
}

private const val SHORT_GAP = 4

/** Of a gap between shared words, the part near them. The start and end of the text aren't shared words. */
private fun IntRange.besideSharedWords(size: Int): List<Int> = filter { index ->
  (first > 0 && index < first + NEARBY_WORDS) || (last < size - 1 && index > last - NEARBY_WORDS)
}

/** Whether only the vowels, the beginning or the end differ. */
private fun String.looksLike(other: String): Boolean {
  val letters = lettersOnly()
  val otherLetters = other.lettersOnly()
  if (letters == otherLetters) return true
  val shorter = minOf(letters.length, otherLetters.length)
  val prefix = letters.commonPrefixWith(otherLetters).length
  val suffix = letters.commonSuffixWith(otherLetters).length.coerceAtMost(shorter - prefix)
  val same = prefix + suffix
  val changed = maxOf(letters.length, otherLetters.length) - same
  return same >= 2 && changed <= 2 && changed <= same
}

private val vowels = Regex("[\\u064B-\\u065F\\u0670\\u06E1\\u08F0-\\u08F2]")
private val alefs = Regex("[\\u0622\\u0623\\u0625\\u0671]")

private fun String.lettersOnly(): String =
  replace(vowels, "").replace(alefs, "\u0627").replace('\u0649', '\u064A')

/**
 * Joins stretches of one line that touch or nearly do, so that neighboring words share one box.
 * Each stretch goes from its left edge to its right edge.
 */
fun joinNeighbors(stretches: List<ClosedFloatingPointRange<Float>>, gap: Float): List<ClosedFloatingPointRange<Float>> =
  stretches.sortedBy { it.start }.fold(emptyList<ClosedFloatingPointRange<Float>>()) { joined, next ->
    val last = joined.lastOrNull()
    if (last != null && next.start - last.endInclusive <= gap) {
      joined.dropLast(1) + listOf(last.start..maxOf(last.endInclusive, next.endInclusive))
    } else {
      joined + listOf(next)
    }
  }
