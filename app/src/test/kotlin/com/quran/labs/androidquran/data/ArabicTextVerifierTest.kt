package com.quran.labs.androidquran.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.hardware.display.DisplayManager
import android.view.Display
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.quran.data.source.DisplaySize
import com.quran.labs.androidquran.base.TestApplication
import com.quran.labs.androidquran.database.DatabaseHandler
import com.quran.labs.androidquran.fakes.FakePageProvider
import com.quran.labs.androidquran.pages.data.madani.MadaniDataSource
import com.quran.labs.androidquran.util.QuranFileUtils
import com.quran.labs.androidquran.util.QuranScreenInfo
import com.quran.mobile.common.download.DownloadInfo
import com.quran.mobile.common.download.DownloadInfoStreams
import com.qurantutor.learning.text.AYAHS_IN_QURAN
import com.qurantutor.learning.text.TextFingerprint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@Config(application = TestApplication::class, sdk = [33])
@RunWith(RobolectricTestRunner::class)
class ArabicTextVerifierTest {
  private val context = ApplicationProvider.getApplicationContext<Context>()
  private val quranFileUtils: QuranFileUtils by lazy {
    val pageProvider = FakePageProvider()
    val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)!!
    val screenInfo = QuranScreenInfo(context, display, pageProvider.getPageSizeCalculator(DisplaySize(0, 0)))
    QuranFileUtils(context, pageProvider, screenInfo)
  }
  private val file by lazy {
    File(quranFileUtils.getQuranDatabaseDirectory().apply { mkdirs() }, QuranFileConstants.ARABIC_DATABASE)
  }
  private val downloads = DownloadInfoStreams()

  // made-up text for every ayah
  private val rows = MadaniDataSource().numberOfAyahsForSuraArray.flatMapIndexed { index, count ->
    (1..count).map { Triple(index + 1, it, "text ${index + 1} $it") }
  }
  private val verifier by lazy { verifier(fingerprint(rows)) }

  @After
  fun tearDown() {
    file.delete()
  }

  @Test
  fun `the text is intact only if every ayah is as expected`() {
    assertThat(rows).hasSize(AYAHS_IN_QURAN)
    assertThat(verifier.isIntact()).isFalse()
    write(rows)
    assertThat(verifier.isIntact()).isTrue()
    // the same length, so only the text gives it away
    write(rows.map { if (it.first == 27 && it.second == 10) it.copy(third = "texT 27 10") else it })
    assertThat(verifier.isIntact()).isFalse()
    write(rows)
    assertThat(verifier.isIntact()).isTrue()
  }

  @Test
  fun `a matching fingerprint isn't enough if ayahs are missing`() {
    write(rows.drop(1))
    assertThat(verifier(fingerprint(rows.drop(1))).isIntact()).isFalse()
  }

  @Test
  fun `a file that isn't a database is damaged`() {
    file.writeText("not a database")
    assertThat(verifier.isIntact()).isFalse()
  }

  @Test
  fun `the text becomes ready when its download finishes`() = runTest {
    val isReady = verifier.isReady
      .onEach { isReady ->
        if (!isReady) {
          write(rows)
          downloads.emitEvent(DownloadInfo.DownloadBatchSuccess("key", 0, null))
        }
      }
      .first { it }
    assertThat(isReady).isTrue()
  }

  private fun verifier(fingerprint: String) = ArabicTextVerifier(quranFileUtils, downloads, fingerprint)

  private fun fingerprint(rows: List<Triple<Int, Int, String>>) =
    TextFingerprint().apply { rows.forEach { (sura, ayah, text) -> add(sura, ayah, text) } }.value()

  private fun write(rows: List<Triple<Int, Int, String>>) {
    val previous = file.lastModified()
    file.delete()
    SQLiteDatabase.openOrCreateDatabase(file, null).use { database ->
      database.execSQL("CREATE TABLE ${DatabaseHandler.ARABIC_TEXT_TABLE} (sura INTEGER, ayah INTEGER, text TEXT)")
      database.beginTransaction()
      // the order in the file doesn't matter
      rows.reversed().forEach { (sura, ayah, text) ->
        database.execSQL("INSERT INTO ${DatabaseHandler.ARABIC_TEXT_TABLE} VALUES (?, ?, ?)", arrayOf<Any>(sura, ayah, text))
      }
      database.setTransactionSuccessful()
      database.endTransaction()
    }
    // some file systems only count seconds
    file.setLastModified(maxOf(file.lastModified(), previous + 2_000))
  }
}
