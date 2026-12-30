package com.qurantutor.learning.similar

import com.quran.data.model.SuraAyah

/** One or more ayahs in a row, all in the same sura. */
data class AyahSpan(val sura: Int, val firstAyah: Int, val lastAyah: Int) : Comparable<AyahSpan> {
  val start: SuraAyah get() = SuraAyah(sura, firstAyah)
  val end: SuraAyah get() = SuraAyah(sura, lastAyah)

  fun overlaps(first: SuraAyah, last: SuraAyah): Boolean = start <= last && end >= first

  override fun compareTo(other: AyahSpan): Int =
    compareValuesBy(this, other, AyahSpan::sura, AyahSpan::firstAyah, AyahSpan::lastAyah)
}

/**
 * [there] is easily confused with [here].
 * [isAboutWhatFollows] is set if learners slip in the ayah after, so it helps to see that too.
 */
data class SimilarAyah(val here: AyahSpan, val there: AyahSpan, val isAboutWhatFollows: Boolean = false)
