package com.qurantutor.learning.mistakes

import com.quran.data.model.SuraAyah

fun interface AyahTextSearch {
  /** The ayahs with [arabicText] in them, or none if the Arabic text isn't on the device. */
  suspend fun search(arabicText: String): List<SuraAyah>
}
