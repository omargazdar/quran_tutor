package com.quran.labs.androidquran.data

import android.content.Context
import com.quran.data.di.AppCoroutineScope
import com.quran.data.di.AppScope
import com.quran.labs.androidquran.R
import com.quran.labs.androidquran.database.DatabaseHandler
import com.quran.labs.androidquran.service.QuranDownloadService
import com.quran.labs.androidquran.service.util.ServiceIntentHelper.getDownloadIntent
import com.quran.labs.androidquran.util.QuranFileUtils
import com.quran.labs.androidquran.util.QuranUtils
import com.quran.mobile.di.qualifier.ApplicationContext
import com.qurantutor.feature.learning.revision.ArabicTextDownloader
import com.qurantutor.learning.text.ArabicTextCheck
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.launch
import timber.log.Timber

/** The same download as the app's own search screen. */
@ContributesBinding(AppScope::class)
class ArabicTextDownload @Inject constructor(
  @param:ApplicationContext private val context: Context,
  private val quranFileUtils: QuranFileUtils,
  private val textCheck: ArabicTextCheck,
  private val scope: AppCoroutineScope
) : ArabicTextDownloader {

  /** So that revising works without a connection from the start. */
  fun downloadIfMissing() {
    scope.launch {
      if (!quranFileUtils.hasArabicSearchDatabase() && QuranUtils.haveInternet(context)) startDownload()
    }
  }

  override fun download() {
    scope.launch {
      if (quranFileUtils.hasArabicSearchDatabase() && !textCheck.isIntact()) {
        DatabaseHandler.clearDatabaseHandlerIfExists(QuranDataProvider.QURAN_ARABIC_DATABASE)
        quranFileUtils.removeOldArabicDatabase()
      }
      startDownload()
    }
  }

  private fun startDownload() {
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
    try {
      context.startService(intent)
    } catch (exception: IllegalStateException) {
      // the app is no longer on the screen, so it's tried again the next time
      Timber.w(exception)
    }
  }

  private companion object {
    const val DOWNLOAD_KEY = "LEARNING_ARABIC_TEXT_DOWNLOAD_KEY"
  }
}
