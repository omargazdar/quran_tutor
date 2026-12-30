package com.quran.labs.androidquran.data

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import com.quran.data.di.AppScope
import com.quran.labs.androidquran.database.DatabaseHandler
import com.quran.labs.androidquran.util.QuranFileUtils
import com.quran.mobile.common.download.DownloadInfo
import com.quran.mobile.common.download.DownloadInfoStreams
import com.qurantutor.learning.text.AYAHS_IN_QURAN
import com.qurantutor.learning.text.ArabicTextCheck
import com.qurantutor.learning.text.ArabicTextStatus
import com.qurantutor.learning.text.TextFingerprint
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import timber.log.Timber
import java.io.File

/**
 * The fingerprint of each edition's Arabic text, made by [TextFingerprint] from the file that the app downloads.
 * If the text is ever replaced, compare the new one with another published copy before changing this.
 */
private val FINGERPRINTS = mapOf(
  "quran.ar.uthmani.v2.db" to "405e21ace72d432d04d1635ba5e86cd5c6c23af64a1c173f9f208082a5d36e2c"
)

/** Checks the downloaded Arabic text against [expectedFingerprint], or only that it can be read if that's null. */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<ArabicTextCheck>())
@ContributesBinding(AppScope::class, binding = binding<ArabicTextStatus>())
class ArabicTextVerifier internal constructor(
  private val quranFileUtils: QuranFileUtils,
  downloads: DownloadInfoStreams,
  private val expectedFingerprint: String?
) : ArabicTextCheck, ArabicTextStatus {
  @Inject constructor(quranFileUtils: QuranFileUtils, downloads: DownloadInfoStreams) :
    this(quranFileUtils, downloads, FINGERPRINTS[QuranDataProvider.QURAN_ARABIC_DATABASE])

  private data class FileState(val length: Long, val modifiedAt: Long)

  private var checked: Pair<FileState, Boolean>? = null

  @Synchronized
  override fun isIntact(): Boolean {
    val file = File(quranFileUtils.getQuranDatabaseDirectory(), QuranDataProvider.QURAN_ARABIC_DATABASE)
    if (!quranFileUtils.hasArabicSearchDatabase()) return false
    val state = FileState(file.length(), file.lastModified())
    checked?.let { (checkedState, isIntact) -> if (checkedState == state) return isIntact }
    return matches(file).also { checked = state to it }
  }

  override val isReady: Flow<Boolean> =
    merge(flowOf(null), downloads.downloadInfoStream().filter { it is DownloadInfo.DownloadBatchSuccess })
    .map { isIntact() }
    .distinctUntilChanged()
    .flowOn(Dispatchers.IO)

  private fun matches(file: File): Boolean = try {
    SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { database ->
      val fingerprint = TextFingerprint()
      database.query(
        DatabaseHandler.ARABIC_TEXT_TABLE, arrayOf("sura", "ayah", "text"), null, null, null, null, "sura, ayah"
      ).use { cursor ->
        while (cursor.moveToNext()) fingerprint.add(cursor.getInt(0), cursor.getInt(1), cursor.getString(2))
      }
      val isIntact = if (expectedFingerprint == null) {
        fingerprint.ayahs > 0
      } else {
        fingerprint.ayahs == AYAHS_IN_QURAN && fingerprint.value() == expectedFingerprint
      }
      if (!isIntact) Timber.e("The Arabic text isn't the one expected, with %d ayahs", fingerprint.ayahs)
      isIntact
    }
  } catch (exception: SQLiteException) {
    Timber.e(exception, "The Arabic text can't be read")
    false
  }
}
