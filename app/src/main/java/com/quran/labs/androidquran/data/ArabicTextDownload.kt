package com.quran.labs.androidquran.data

import android.content.Context
import com.quran.data.di.AppScope
import com.quran.labs.androidquran.R
import com.quran.labs.androidquran.service.QuranDownloadService
import com.quran.labs.androidquran.service.util.ServiceIntentHelper.getDownloadIntent
import com.quran.labs.androidquran.util.QuranFileUtils
import com.quran.mobile.di.qualifier.ApplicationContext
import com.qurantutor.feature.learning.revision.ArabicTextDownloader
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

/** The same download as the app's own search screen. */
@ContributesBinding(AppScope::class)
class ArabicTextDownload @Inject constructor(
  @param:ApplicationContext private val context: Context,
  private val quranFileUtils: QuranFileUtils
) : ArabicTextDownloader {

  override fun download() {
    val url = quranFileUtils.arabicSearchDatabaseUrl
    val intent = getDownloadIntent(
      context,
      url,
      quranFileUtils.getQuranDatabaseDirectory().absolutePath,
      context.getString(R.string.search_data),
      DOWNLOAD_KEY,
      QuranDownloadService.DOWNLOAD_TYPE_ARABIC_SEARCH_DB
    )
    val extension = if (url.endsWith(".zip")) ".zip" else ""
    intent.putExtra(QuranDownloadService.EXTRA_OUTPUT_FILE_NAME, QuranDataProvider.QURAN_ARABIC_DATABASE + extension)
    context.startService(intent)
  }

  private companion object {
    const val DOWNLOAD_KEY = "LEARNING_ARABIC_TEXT_DOWNLOAD_KEY"
  }
}
