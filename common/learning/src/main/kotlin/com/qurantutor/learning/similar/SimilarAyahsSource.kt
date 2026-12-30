package com.qurantutor.learning.similar

import com.quran.data.model.SuraAyah

interface SimilarAyahsSource {
  /** What is similar to any ayah from [start] to [end], in reading order. */
  suspend fun similarTo(start: SuraAyah, end: SuraAyah): List<SimilarAyah>
}
