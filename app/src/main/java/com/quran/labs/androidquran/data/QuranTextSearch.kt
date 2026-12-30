package com.quran.labs.androidquran.data

import android.content.Context
import com.quran.data.di.AppScope
import com.quran.data.model.SuraAyah
import com.quran.mobile.di.qualifier.ApplicationContext
import com.qurantutor.learning.mistakes.AyahTextSearch
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The same search as the app's own search screen. */
@ContributesBinding(AppScope::class)
class QuranTextSearch @Inject constructor(
  @param:ApplicationContext private val context: Context
) : AyahTextSearch {

  override suspend fun search(arabicText: String): List<SuraAyah> = withContext(Dispatchers.IO) {
    context.contentResolver.query(QuranDataProvider.SEARCH_URI, null, null, arrayOf(arabicText), null)
      ?.use { cursor ->
        buildList {
          while (cursor.moveToNext()) {
            // surahs whose names match have negative ids
            if (cursor.getLong(0) > 0) add(SuraAyah(cursor.getInt(1), cursor.getInt(2)))
          }
        }
      }
      .orEmpty()
  }
}
