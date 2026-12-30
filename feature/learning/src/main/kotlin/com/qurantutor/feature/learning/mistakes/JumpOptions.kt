package com.qurantutor.feature.learning.mistakes

import com.quran.data.model.SuraAyah
import com.quran.data.source.UthmaniAyahTextSource
import com.qurantutor.learning.similar.SimilarAyahsSource

/** [text] is null if the Arabic text isn't on the device. */
data class AyahPreview(val ayah: SuraAyah, val text: String?)

/** The places a learner is most likely to have jumped to from [ayah]. */
internal suspend fun SimilarAyahsSource.likelyJumpsFrom(ayah: SuraAyah): List<SuraAyah> =
  similarTo(ayah, ayah)
    .map { similar ->
      // the ayah at the same place in a passage of several
      val offset = ayah.ayah - similar.here.firstAyah
      SuraAyah(similar.there.sura, minOf(similar.there.firstAyah + offset, similar.there.lastAyah))
    }
    .filter { it != ayah }
    .distinct()

internal suspend fun UthmaniAyahTextSource.textOf(ayah: SuraAyah): String? =
  getUthmaniVerses(ayah, ayah).singleOrNull { it.sura == ayah.sura && it.ayah == ayah.ayah }?.text?.trim()

internal suspend fun UthmaniAyahTextSource.previews(ayahs: List<SuraAyah>): List<AyahPreview> =
  ayahs.map { AyahPreview(it, textOf(it)) }
