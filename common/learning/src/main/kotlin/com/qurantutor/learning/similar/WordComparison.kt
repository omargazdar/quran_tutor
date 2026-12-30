package com.qurantutor.learning.similar

enum class WordMatch {
  /** Also in the other text. */
  SAME,

  /** Not in the other text, but beside words that are. These are the ones to remember. */
  DIFFERENT,

  /** Too far from anything the two texts share to be worth comparing. */
  UNRELATED
}

/** [text] is exactly as it was given, pause marks and all. */
data class ComparedWord(val text: String, val match: WordMatch)

data class WordComparison(val first: List<ComparedWord>, val second: List<ComparedWord>) {
  val isIdentical: Boolean = (first + second).all { it.match == WordMatch.SAME }
}

/** Compares two texts word by word. Only spaces are removed, so joining the words gives each text back. */
fun compareWords(first: String, second: String): WordComparison {
  val firstWords = first.splitIntoWords()
  val secondWords = second.splitIntoWords()
  // a pause mark can stand on its own, and then it isn't a word to compare
  val firstIndices = firstWords.indices.filter { firstWords[it].comparisonKey().isNotEmpty() }
  val secondIndices = secondWords.indices.filter { secondWords[it].comparisonKey().isNotEmpty() }
  val firstKeys = firstIndices.map { firstWords[it].comparisonKey() }
  val secondKeys = secondIndices.map { secondWords[it].comparisonKey() }

  val runs = sharedRuns(firstKeys, secondKeys)
  val nearby = if (areBrief(firstKeys, secondKeys)) BRIEF_WORDS else NEARBY_WORDS
  val firstMatches = matches(firstKeys.size, runs.map { it.first until it.first + it.length }, nearby)
  val secondMatches = matches(secondKeys.size, runs.map { it.second until it.second + it.length }, nearby)
  return WordComparison(
    first = firstWords.compared(firstIndices, firstMatches),
    second = secondWords.compared(secondIndices, secondMatches)
  )
}

/** The words [compareWords] would compare, plus any pause marks that stand on their own. */
fun String.splitIntoWords(): List<String> = split(' ', '\n', '\u00A0').filter { it.isNotEmpty() }

/** Whether a reader would say exactly the same, leaving out pause marks. */
fun String.hasSameWordsAs(other: String): Boolean = compareWords(this, other).isIdentical

private fun List<String>.compared(indices: List<Int>, matches: List<WordMatch>): List<ComparedWord> {
  val matchByIndex = indices.zip(matches).toMap()
  return mapIndexed { index, word -> ComparedWord(word, matchByIndex[index] ?: WordMatch.SAME) }
}

/** [length] words in common, from [first] in one text and [second] in the other. */
internal class Run(val first: Int, val second: Int, val length: Int)

/** What the two texts share, in order, leaving out what they only share by chance. */
internal fun sharedRuns(first: List<String>, second: List<String>): List<Run> {
  val runs = commonRuns(first, second)
  // so short that one shared word already ties them together, such as 55:52 and 55:68
  return if (areBrief(first, second)) runs else runs.withoutChanceMatches(first.size + second.size)
}

private fun areBrief(first: List<String>, second: List<String>): Boolean =
  maxOf(first.size, second.size) <= BRIEF_WORDS

/** Finds the longest run of words in common, then does the same on each side of it. */
private fun commonRuns(first: List<String>, second: List<String>): List<Run> {
  fun find(firstRange: IntRange, secondRange: IntRange): List<Run> {
    var longest = Run(0, 0, 0)
    // how long the run ending at each word of the second text is
    var lengths = IntArray(second.size + 1)
    for (i in firstRange) {
      val updated = IntArray(second.size + 1)
      for (j in secondRange) {
        if (first[i] == second[j]) {
          val length = 1 + if (j > secondRange.first) lengths[j] else 0
          updated[j + 1] = length
          if (length > longest.length) longest = Run(i - length + 1, j - length + 1, length)
        }
      }
      lengths = updated
    }
    if (longest.length == 0) return emptyList()
    return find(firstRange.first until longest.first, secondRange.first until longest.second) +
      longest +
      find(longest.first + longest.length..firstRange.last, longest.second + longest.length..secondRange.last)
  }
  return find(first.indices, second.indices)
}

/** Long ayahs that share one phrase also share stray words such as "and" by chance. */
private fun List<Run>.withoutChanceMatches(totalWords: Int): List<Run> {
  val isMostlyTheSame = 2 * sumOf { it.length } * 2 >= totalWords
  return if (isMostlyTheSame) this else filter { it.length > 1 }
}

internal const val NEARBY_WORDS = 3
private const val BRIEF_WORDS = 6

private fun matches(size: Int, sameRanges: List<IntRange>, nearby: Int): List<WordMatch> = List(size) { index ->
  when {
    sameRanges.any { index in it } -> WordMatch.SAME
    sameRanges.any { index in it.first - nearby..it.last + nearby } -> WordMatch.DIFFERENT
    else -> WordMatch.UNRELATED
  }
}

/** Marks for pausing and for running words together, which change with a word's place and not the word. */
private val placeMarks = Regex("[\\u0640\\u0652\\u0653\\u06D6-\\u06DC\\u06DE-\\u06E2\\u06E4\\u06E9\\u06ED\\u200F]")

/** A shadda on the first letter only joins it to the word before. */
private val openingShadda = Regex("^(.[\\u064B-\\u0650]?)\\u0651")

/** The forms of tanween that depend on the next word, and the plain form of each. */
private val tanweenForms = mapOf(
  '\u08F0' to '\u064B', '\u0657' to '\u064B',
  '\u08F1' to '\u064C', '\u065E' to '\u064C',
  '\u08F2' to '\u064D', '\u0656' to '\u064D'
)

/** Equal for words that are the same apart from how they join their neighbours. Vowels still count. */
internal fun String.comparisonKey(): String =
  replace(placeMarks, "")
    .map { tanweenForms[it] ?: it }
    .joinToString("")
    .replace(openingShadda, "$1")
    .trimEnd('\u06E5', '\u06E6')
