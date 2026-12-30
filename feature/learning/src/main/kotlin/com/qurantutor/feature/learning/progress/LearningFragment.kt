package com.qurantutor.feature.learning.progress

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import com.quran.data.core.QuranInfo
import com.quran.data.di.AppCoroutineScope
import com.quran.data.di.AppScope
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.common.ui.core.QuranTheme
import com.quran.mobile.di.QuranApplicationComponentProvider
import com.quran.page.common.data.QuranNaming
import com.qurantutor.feature.learning.R
import com.qurantutor.feature.learning.mistakes.AyahOpener
import com.qurantutor.feature.learning.mistakes.MistakesActivity
import com.qurantutor.feature.learning.revision.RevisionActivity
import com.qurantutor.feature.learning.revision.RevisionReminders
import com.qurantutor.feature.learning.revision.needsNotificationPermission
import com.qurantutor.learning.backup.NewerRecordsException
import com.qurantutor.learning.backup.NotRecordsException
import com.qurantutor.learning.backup.RecordsFile
import com.qurantutor.learning.progress.ConfusedPair
import com.qurantutor.learning.progress.PageProgress
import com.qurantutor.learning.progress.ProgressTracker
import com.qurantutor.learning.progress.Strength
import com.qurantutor.learning.revision.DailyRevision
import com.qurantutor.learning.revision.RevisionDao
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@ContributesTo(AppScope::class)
interface LearningComponent {
  fun inject(fragment: LearningFragment)
}

/** The Learning tab of the home screen. */
class LearningFragment : Fragment(), LearningActions {
  @Inject lateinit var revision: DailyRevision
  @Inject lateinit var revisionDao: RevisionDao
  @Inject lateinit var tracker: ProgressTracker
  @Inject lateinit var recordsFile: RecordsFile
  @Inject lateinit var reminders: RevisionReminders
  @Inject lateinit var ayahOpener: AyahOpener
  @Inject lateinit var quranInfo: QuranInfo
  @Inject lateinit var quranNaming: QuranNaming
  @Inject lateinit var appScope: AppCoroutineScope

  private lateinit var presenter: LearningPresenter

  private val chooseWhereToSave =
    registerForActivityResult(ActivityResultContracts.CreateDocument(RECORDS_TYPE)) { uri -> uri?.let { save(it) } }

  private val chooseWhatToRestore =
    registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { restore(it) } }

  private val notificationPermission =
    registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
      if (!isGranted) requireContext().toast(R.string.learning_revision_reminder_blocked)
    }

  override fun onAttach(context: Context) {
    super.onAttach(context)
    val provider = context.applicationContext as QuranApplicationComponentProvider
    (provider.provideQuranApplicationComponent() as LearningComponent).inject(this)
    presenter = LearningPresenter(revision, revisionDao, tracker, appScope)
  }

  override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
    ComposeView(requireContext()).apply {
      id = R.id.learning_compose_view
      setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
      setContent {
        QuranTheme { LearningScreen(presenter.state, quranNaming, this@LearningFragment) }
      }
    }

  override fun onStart() {
    super.onStart()
    if (isMenuVisible) presenter.refresh()
  }

  // The pager calls this when the selected tab changes, which can be before there's anything to refresh.
  override fun setMenuVisibility(menuVisible: Boolean) {
    super.setMenuVisibility(menuVisible)
    if (menuVisible && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) presenter.refresh()
  }

  override fun startToday(isExtra: Boolean) = startActivity(RevisionActivity.todayIntent(requireContext(), isExtra))

  override fun chooseMemorized() = startActivity(RevisionActivity.chooseMemorizedIntent(requireContext()))

  /** As many as the learner does in a day, so that a long list doesn't become one endless session. */
  override fun reviseWeak() {
    val state = presenter.state ?: return
    revise(state.progress.weakAyahs.take(state.ayahsPerDay))
  }

  override fun revisePage(page: PageProgress) = revise(page.ayahs.keys.toList())

  override fun revisePair(pair: ConfusedPair) = revise(listOf(pair.first, pair.second))

  private fun revise(ayahs: List<SuraAyah>) = startActivity(RevisionActivity.sessionIntent(requireContext(), ayahs))

  override fun openPage(page: PageProgress) {
    val (sura, ayah) = quranInfo.getPageBounds(page.page)
    val weak = page.ayahs.entries.firstOrNull { it.value == Strength.WEAK }?.key
    ayahOpener.open(requireActivity(), weak ?: SuraAyah(sura, ayah))
  }

  override fun openMistakes() = startActivity(Intent(requireContext(), MistakesActivity::class.java))

  override fun saveRecords() {
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
    chooseWhereToSave.open("quran-tutor-$today.json", R.string.learning_records_not_saved)
  }

  // some file managers give a JSON file another type, so every file can be chosen
  override fun restoreRecords() = chooseWhatToRestore.open(arrayOf("*/*"), R.string.learning_records_not_restored)

  private fun <T> ActivityResultLauncher<T>.open(input: T, @StringRes failure: Int) {
    try {
      launch(input)
    } catch (_: ActivityNotFoundException) {
      // a few devices have no file picker
      requireContext().toast(failure)
    }
  }

  private fun save(uri: Uri) {
    val context = requireContext().applicationContext
    // in the app's scope, so that leaving doesn't cut the file short
    appScope.launch(Dispatchers.Main.immediate) {
      val message = try {
        val records = recordsFile.save()
        withContext(Dispatchers.IO) {
          val file = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("No file at $uri")
          file.use { it.write(records) }
        }
        R.string.learning_records_saved
      } catch (exception: CancellationException) {
        throw exception
      } catch (_: Exception) {
        R.string.learning_records_not_saved
      }
      context.toast(message)
    }
  }

  private fun restore(uri: Uri) {
    val context = requireContext().applicationContext
    appScope.launch(Dispatchers.Main.immediate) {
      val message = try {
        val records = withContext(Dispatchers.IO) {
          val file = context.contentResolver.openInputStream(uri) ?: throw IOException("No file at $uri")
          file.use { it.readRecords() }
        }
        recordsFile.restore(records)
        presenter.refresh()
        restoreReminder()
        R.string.learning_records_restored
      } catch (exception: CancellationException) {
        throw exception
      } catch (_: NotRecordsException) {
        R.string.learning_records_not_ours
      } catch (_: NewerRecordsException) {
        R.string.learning_records_newer
      } catch (_: Exception) {
        R.string.learning_records_not_restored
      }
      context.toast(message)
    }
  }

  private suspend fun restoreReminder() {
    val minute = revisionDao.settings().first().reminderMinute ?: return
    reminders.schedule(minute)
    if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && requireContext().needsNotificationPermission()) {
      notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  private companion object {
    const val RECORDS_TYPE = "application/json"
  }
}

/** Any file can be chosen, so this gives up on one that's far larger than years of records. */
private fun InputStream.readRecords(): ByteArray {
  val records = ByteArrayOutputStream()
  val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
  while (true) {
    val count = read(buffer)
    if (count < 0) return records.toByteArray()
    records.write(buffer, 0, count)
    if (records.size() > MOST_BYTES) throw NotRecordsException()
  }
}

private const val MOST_BYTES = 64 * 1024 * 1024

private fun Context.toast(@StringRes message: Int) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
