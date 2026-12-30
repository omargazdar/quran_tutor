package com.qurantutor.learning.revision

import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.qurantutor.learning.similar.AyahSpan
import kotlin.time.Instant

/** [isNew] is set if the learner had only just memorized it when they added it. */
data class MemorizedRange(val span: AyahSpan, val addedAt: Instant, val isNew: Boolean)

enum class Coverage { NONE, PART, ALL }

/** What was there already keeps its date. */
fun List<MemorizedRange>.adding(spans: List<AyahSpan>, addedAt: Instant, isNew: Boolean): List<MemorizedRange> =
  spans.fold(this) { ranges, span ->
    val missing = ranges.fold(listOf(span)) { left, range -> left.flatMap { it.without(range.span) } }
    ranges + missing.map { MemorizedRange(it, addedAt, isNew) }
  }.sortedBy { it.span }

fun List<MemorizedRange>.removing(spans: List<AyahSpan>): List<MemorizedRange> =
  spans.fold(this) { ranges, span ->
    ranges.flatMap { range -> range.span.without(span).map { range.copy(span = it) } }
  }

fun List<MemorizedRange>.coverageOf(spans: List<AyahSpan>): Coverage {
  val covered = spans.sumOf { span ->
    filter { it.span.sura == span.sura }.sumOf { range ->
      (minOf(range.span.lastAyah, span.lastAyah) - maxOf(range.span.firstAyah, span.firstAyah) + 1).coerceAtLeast(0)
    }
  }
  return when (covered) {
    0 -> Coverage.NONE
    spans.sumOf { it.size } -> Coverage.ALL
    else -> Coverage.PART
  }
}

val AyahSpan.size: Int get() = lastAyah - firstAyah + 1

private fun AyahSpan.without(other: AyahSpan): List<AyahSpan> {
  if (!overlaps(other.start, other.end)) return listOf(this)
  return listOf(copy(lastAyah = other.firstAyah - 1), copy(firstAyah = other.lastAyah + 1)).filter { it.size > 0 }
}

fun QuranInfo.spanOfSura(sura: Int): AyahSpan = AyahSpan(sura, 1, getNumberOfAyahs(sura))

fun QuranInfo.spansOfJuz(juz: Int): List<AyahSpan> {
  val start = getQuarterByIndex((juz - 1) * QUARTERS_IN_JUZ)
  val end = if (juz == JUZ_COUNT) {
    spanOfSura(SURA_COUNT).end
  } else {
    checkNotNull(getQuarterByIndex(juz * QUARTERS_IN_JUZ).prev(this))
  }
  return spansBetween(start, end)
}

fun QuranInfo.spansOfPages(first: Int, last: Int): List<AyahSpan> {
  val (startSura, startAyah) = getPageBounds(first)
  val (_, _, endSura, endAyah) = getPageBounds(last)
  return spansBetween(SuraAyah(startSura, startAyah), SuraAyah(endSura, endAyah))
}

private fun QuranInfo.spansBetween(start: SuraAyah, end: SuraAyah): List<AyahSpan> =
  (start.sura..end.sura).map { sura ->
    AyahSpan(
      sura = sura,
      firstAyah = if (sura == start.sura) start.ayah else 1,
      lastAyah = if (sura == end.sura) end.ayah else getNumberOfAyahs(sura)
    )
  }

private const val QUARTERS_IN_JUZ = 8
const val JUZ_COUNT = 30
const val SURA_COUNT = 114
