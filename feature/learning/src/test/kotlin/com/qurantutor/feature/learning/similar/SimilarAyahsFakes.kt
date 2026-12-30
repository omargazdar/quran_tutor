package com.qurantutor.feature.learning.similar

import android.content.Context
import com.quran.data.model.QuranText
import com.quran.data.model.SuraAyah
import com.quran.data.source.UthmaniAyahTextSource
import com.quran.page.common.data.QuranNaming
import com.qurantutor.learning.similar.AyahSpan
import com.qurantutor.learning.similar.SimilarAyah
import com.qurantutor.learning.similar.SimilarAyahsSource

internal fun ayah(sura: Int, ayah: Int) = AyahSpan(sura, ayah, ayah)

internal class FakeSimilarAyahs(private vararg val similar: SimilarAyah) : SimilarAyahsSource {
  override suspend fun similarTo(start: SuraAyah, end: SuraAyah) = similar.filter { it.here.overlaps(start, end) }
}

/** Holds made-up letters rather than ayahs, so no Quran text is typed by hand. */
internal class FakeTextSource(private vararg val texts: Pair<SuraAyah, String>) : UthmaniAyahTextSource {
  override suspend fun getUthmaniVerses(start: SuraAyah, end: SuraAyah) =
    texts.filter { it.first in start..end }.map { (ayah, text) -> QuranText(ayah.sura, ayah.ayah, text) }
}

internal object FakeQuranNaming : QuranNaming {
  override fun getSuraName(context: Context, sura: Int, wantPrefix: Boolean) = "Sura $sura"
  override fun getSuraNameWithNumber(context: Context, sura: Int, wantPrefix: Boolean) = error("Unexpected call")
  override fun getSuraAyahString(context: Context, sura: Int, ayah: Int) = error("Unexpected call")
  override fun getSuraPageString(context: Context, page: Int) = error("Unexpected call")
}
