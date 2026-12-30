package com.qurantutor.feature.learning.mistakes

import com.quran.data.core.QuranConstants
import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.qurantutor.learning.mistakes.AyahTextSearch
import dev.zacsweers.metro.Inject

/** [suras] still need an ayah number. [needsAyahOf] is set once a surah has been given without one. */
data class FoundPlaces(
  val suras: List<Int> = emptyList(),
  val ayahs: List<SuraAyah> = emptyList(),
  val needsAyahOf: Int? = null
) {
  val isEmpty: Boolean get() = suras.isEmpty() && ayahs.isEmpty() && needsAyahOf == null
}

/** Finds an ayah from "28:31", from a surah's name and an ayah number, or from Arabic words in it. */
class AyahFinder @Inject constructor(
  private val quranInfo: QuranInfo,
  private val textSearch: AyahTextSearch
) {
  /** [surasNamed] gives the surahs whose names match some text. */
  suspend fun find(query: String, surasNamed: (String) -> Collection<Int>): FoundPlaces {
    val text = query.trim().withWesternDigits()
    suraAndAyah.matchEntire(text)?.let { match ->
      return FoundPlaces(ayahs = listOfNotNull(ayah(match.groupValues[1].toInt(), match.groupValues[2].toInt())))
    }
    suraOnly.matchEntire(text)?.let { match ->
      return FoundPlaces(needsAyahOf = match.groupValues[1].toInt().takeIf { it in suras })
    }
    nameAndAyah.matchEntire(text)?.let { match ->
      return FoundPlaces(
        ayahs = surasNamed(match.groupValues[1]).mapNotNull { ayah(it, match.groupValues[2].toInt()) }
      )
    }
    if (text.isEmpty()) return FoundPlaces()
    val hasEnoughArabic = text.count { it in '\u0621'..'\u064A' } >= MINIMUM_LETTERS
    return FoundPlaces(
      suras = surasNamed(text).sorted(),
      ayahs = if (hasEnoughArabic) textSearch.search(text).distinct().take(MAXIMUM_RESULTS) else emptyList()
    )
  }

  private fun ayah(sura: Int, ayah: Int): SuraAyah? =
    SuraAyah(sura, ayah).takeIf { sura in suras && ayah in 1..quranInfo.getNumberOfAyahs(sura) }

  private companion object {
    val suras = 1..QuranConstants.NUMBER_OF_SURAS
    val suraAndAyah = Regex("(\\d{1,3})\\s*[:\\s]\\s*(\\d{1,3})")
    val suraOnly = Regex("(\\d{1,3})\\s*:?")
    val nameAndAyah = Regex("(.*\\p{L}\\p{M}*)[\\s:,،]*(\\d{1,3})")
    const val MINIMUM_LETTERS = 3
    const val MAXIMUM_RESULTS = 30
  }
}

private fun String.withWesternDigits(): String =
  map { if (it.isDigit()) '0' + it.digitToInt() else it }.joinToString("")
