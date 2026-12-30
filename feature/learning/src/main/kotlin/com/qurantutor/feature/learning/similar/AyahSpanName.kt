package com.qurantutor.feature.learning.similar

import android.content.Context
import com.quran.page.common.data.QuranNaming
import com.qurantutor.feature.learning.R
import com.qurantutor.learning.similar.AyahSpan
import java.text.NumberFormat

/** Such as "An-Naml, 10" or "Al-Baqarah, 47–48". */
fun QuranNaming.spanName(context: Context, span: AyahSpan): String =
  context.getString(
    R.string.learning_similar_sura_ayahs,
    getSuraName(context, span.sura, wantPrefix = false),
    span.ayahNumbers(context)
  )

internal fun AyahSpan.ayahNumbers(context: Context): String {
  val numbers = NumberFormat.getIntegerInstance(context.resources.configuration.locales[0])
  val first = numbers.format(firstAyah)
  return if (firstAyah == lastAyah) first else "$first–${numbers.format(lastAyah)}"
}
