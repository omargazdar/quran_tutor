package com.qurantutor.feature.learning.revision

import android.Manifest
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.quran.data.core.QuranInfo
import com.quran.data.di.AppCoroutineScope
import com.quran.data.di.AppScope
import com.quran.data.model.SuraAyah
import com.quran.data.source.UthmaniAyahTextSource
import com.quran.labs.androidquran.common.ui.core.QuranTheme
import com.quran.labs.androidquran.common.ui.core.findSuraNameMatches
import com.quran.mobile.di.ExtraScreenProvider
import com.quran.mobile.di.QuranApplicationComponentProvider
import com.quran.page.common.data.QuranNaming
import com.quran.page.common.data.UthmaniTypefaceProvider
import com.qurantutor.feature.learning.R
import com.qurantutor.feature.learning.mistakes.AyahFinder
import com.qurantutor.feature.learning.mistakes.MarkMistakeBottomSheet
import com.qurantutor.feature.learning.mistakes.MarkMistakePresenter
import com.qurantutor.learning.mistakes.MistakesDao
import com.qurantutor.learning.revision.DailyRevision
import com.qurantutor.learning.revision.RevisionDao
import com.qurantutor.learning.revision.RevisionSettings
import com.qurantutor.learning.similar.SimilarAyahsSource
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject

@ContributesTo(AppScope::class)
interface RevisionComponent {
  fun inject(activity: RevisionActivity)
  fun inject(worker: RevisionReminderWorker)
}

/** Takes the learner through what's due today. */
class RevisionActivity : AppCompatActivity() {
  @Inject lateinit var revision: DailyRevision
  @Inject lateinit var revisionDao: RevisionDao
  @Inject lateinit var mistakesDao: MistakesDao
  @Inject lateinit var textSource: UthmaniAyahTextSource
  @Inject lateinit var similarAyahs: SimilarAyahsSource
  @Inject lateinit var finder: AyahFinder
  @Inject lateinit var drillBuilder: DrillBuilder
  @Inject lateinit var reminders: RevisionReminders
  @Inject lateinit var downloader: ArabicTextDownloader
  @Inject lateinit var quranInfo: QuranInfo
  @Inject lateinit var quranNaming: QuranNaming
  @Inject lateinit var typefaceProvider: UthmaniTypefaceProvider
  @Inject lateinit var appScope: AppCoroutineScope

  /** Keeps a session going when the phone is turned. */
  class Presenters(val revision: RevisionPresenter, val memorized: MemorizedPresenter) : ViewModel()

  private lateinit var presenters: Presenters
  private var onNotificationsAllowed: (() -> Unit)? = null

  private val notificationPermission =
    registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
      if (isGranted) {
        onNotificationsAllowed?.invoke()
      } else {
        Toast.makeText(this, R.string.learning_revision_reminder_blocked, Toast.LENGTH_LONG).show()
      }
      onNotificationsAllowed = null
    }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val provider = application as QuranApplicationComponentProvider
    (provider.provideQuranApplicationComponent() as RevisionComponent).inject(this)
    val factory = viewModelFactory {
      initializer {
        Presenters(
          RevisionPresenter(
            revision, revisionDao, textSource, drillBuilder, quranInfo, reminders, downloader, appScope
          ),
          MemorizedPresenter(revisionDao, quranInfo, appScope)
        )
      }
    }
    presenters = ViewModelProvider(this, factory)[Presenters::class.java]
    // before the first refresh, which would show the overview
    if (savedInstanceState == null) firstEvent()?.let { presenters.revision.state().eventSink(it) }
    enableEdgeToEdge()
    setContent {
      QuranTheme { Content() }
    }
  }

  override fun onStart() {
    super.onStart()
    presenters.revision.state().eventSink(RevisionEvent.Refresh)
  }

  private fun firstEvent(): RevisionEvent? {
    if (!intent.hasExtra(EXTRA_AYAHS)) return null
    val ayahs = intent.getIntArrayExtra(EXTRA_AYAHS)?.toList().orEmpty().chunked(2) { (sura, ayah) -> SuraAyah(sura, ayah) }
    return if (ayahs.isEmpty()) {
      RevisionEvent.Start(isExtra = intent.getBooleanExtra(EXTRA_IS_EXTRA, false))
    } else {
      RevisionEvent.StartWith(ayahs)
    }
  }

  @Composable
  private fun Content() {
    val opensChooser = intent.getBooleanExtra(EXTRA_CHOOSE_MEMORIZED, false)
    var isChoosing by rememberSaveable { mutableStateOf(opensChooser) }
    val state = presenters.revision.state()
    val typeface = remember { typefaceProvider.typeface() }
    if (isChoosing) {
      val onBack = {
        if (opensChooser) {
          finish()
        } else {
          isChoosing = false
          state.eventSink(RevisionEvent.Refresh)
        }
      }
      BackHandler(onBack = onBack)
      MemorizedScreen(presenters.memorized.present(), quranNaming, onBack)
      return
    }
    val isInSession = state.screen !is RevisionScreenState.Overview && state.screen !is RevisionScreenState.Loading
    val eventSink = { event: RevisionEvent ->
      // a session that another screen started goes back there
      if (event == RevisionEvent.Leave && intent.hasExtra(EXTRA_AYAHS)) finish() else state.eventSink(event)
    }
    val onBack = { if (isInSession) eventSink(RevisionEvent.Leave) else finish() }
    BackHandler(enabled = isInSession, onBack = onBack)
    RevisionScreen(
      state = state.copy(eventSink = eventSink),
      quranNaming = quranNaming,
      mushafTypeface = typeface,
      onChooseMemorized = { isChoosing = true },
      onChangeReminder = { settings, isOn -> changeReminder(settings, isOn, state.eventSink) },
      onBack = onBack
    )
    state.marking?.let { ayah ->
      val markState = remember(ayah) { markMistakePresenter(ayah, state.eventSink) }.present()
      MarkMistakeBottomSheet(markState, quranNaming, quranInfo, typeface) {
        state.eventSink(RevisionEvent.DoneMarking)
      }
    }
  }

  private fun markMistakePresenter(ayah: SuraAyah, eventSink: (RevisionEvent) -> Unit) = MarkMistakePresenter(
    ayah = ayah,
    mistakesDao = mistakesDao,
    textSource = textSource,
    similarAyahs = similarAyahs,
    finder = finder,
    surasNamed = { findSuraNameMatches(this, it).keys },
    scope = appScope,
    onMarked = { eventSink(RevisionEvent.DoneMarking) }
  )

  private fun changeReminder(settings: RevisionSettings, isOn: Boolean, eventSink: (RevisionEvent) -> Unit) {
    if (!isOn) {
      eventSink(RevisionEvent.ChangeSettings(settings.copy(reminderMinute = null)))
      return
    }
    val chooseTime = {
      val current = settings.reminderMinute ?: DEFAULT_REMINDER_MINUTE
      TimePickerDialog(
        this,
        { _, hour, minute ->
          eventSink(RevisionEvent.ChangeSettings(settings.copy(reminderMinute = hour * 60 + minute)))
        },
        current / 60,
        current % 60,
        DateFormat.is24HourFormat(this)
      ).show()
    }
    if (needsNotificationPermission()) {
      onNotificationsAllowed = chooseTime
      notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else {
      chooseTime()
    }
  }

  /** Puts it in the home screen's menu. */
  object MenuItem : ExtraScreenProvider {
    override val order = 0
    override val id = R.id.learning_daily_revision
    override val titleResId = R.string.learning_daily_revision

    override fun onClick(context: Context): Boolean {
      context.startActivity(Intent(context, RevisionActivity::class.java))
      return true
    }
  }

  companion object {
    private const val DEFAULT_REMINDER_MINUTE = 6 * 60
    private const val EXTRA_AYAHS = "ayahs"
    private const val EXTRA_IS_EXTRA = "isExtra"
    private const val EXTRA_CHOOSE_MEMORIZED = "chooseMemorized"

    /** Starts today's session, or more of it if [isExtra]. */
    fun todayIntent(context: Context, isExtra: Boolean): Intent =
      sessionIntent(context, emptyList()).putExtra(EXTRA_IS_EXTRA, isExtra)

    /** Starts a session of [ayahs]. */
    fun sessionIntent(context: Context, ayahs: List<SuraAyah>): Intent =
      Intent(context, RevisionActivity::class.java)
        .putExtra(EXTRA_AYAHS, ayahs.flatMap { listOf(it.sura, it.ayah) }.toIntArray())

    fun chooseMemorizedIntent(context: Context): Intent =
      Intent(context, RevisionActivity::class.java).putExtra(EXTRA_CHOOSE_MEMORIZED, true)
  }
}
