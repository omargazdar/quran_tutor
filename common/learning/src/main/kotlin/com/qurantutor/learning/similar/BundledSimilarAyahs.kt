package com.qurantutor.learning.similar

import com.quran.data.di.AppScope
import com.quran.data.model.SuraAyah
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The list that ships with the app. See similar-ayahs/README.md in this module for where it comes from. */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class BundledSimilarAyahs @Inject constructor() : SimilarAyahsSource {
  private val similarBySura: Map<Int, List<SimilarAyah>> by lazy {
    val stream = checkNotNull(BundledSimilarAyahs::class.java.getResourceAsStream(LIST_PATH)) {
      "The similar-ayah list is missing from the app"
    }
    parseSimilarAyahs(stream.bufferedReader().use { it.readLines() }).groupBy { it.here.sura }
  }

  override suspend fun similarTo(start: SuraAyah, end: SuraAyah): List<SimilarAyah> =
    withContext(Dispatchers.IO) {
      (start.sura..end.sura)
        .flatMap { similarBySura[it].orEmpty() }
        .filter { it.here.overlaps(start, end) }
    }

  private companion object {
    // the full path, because a release build renames packages but not the files in them
    const val LIST_PATH = "/com/qurantutor/learning/similar_ayahs.txt"
  }
}

/** Reads lines such as "2:47-48 2:122-123 n", and links each pair from both sides. */
internal fun parseSimilarAyahs(lines: List<String>): List<SimilarAyah> =
  lines.filter { it.isNotBlank() }
    .flatMap { line ->
      val parts = line.split(' ')
      val first = parseSpan(parts[0])
      val second = parseSpan(parts[1])
      val isAboutWhatFollows = parts.getOrNull(2) == "n"
      listOf(SimilarAyah(first, second, isAboutWhatFollows), SimilarAyah(second, first, isAboutWhatFollows))
    }
    .sortedWith(compareBy(SimilarAyah::here, SimilarAyah::there))

private fun parseSpan(text: String): AyahSpan {
  val (sura, ayahs) = text.split(':')
  val first = ayahs.substringBefore('-').toInt()
  return AyahSpan(sura.toInt(), first, ayahs.substringAfter('-').toInt())
}
