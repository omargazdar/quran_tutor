package com.qurantutor.feature.learning.revision

import android.graphics.Typeface
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.quran.labs.androidquran.common.ui.core.QuranIcons
import com.quran.page.common.data.QuranNaming
import com.qurantutor.feature.learning.R
import com.qurantutor.learning.revision.Grade
import com.qurantutor.learning.revision.RevisionPlan
import com.qurantutor.learning.revision.RevisionSettings
import com.qurantutor.learning.revision.SessionPart
import java.util.Calendar

@Composable
internal fun RevisionScreen(
  state: RevisionState,
  quranNaming: QuranNaming,
  mushafTypeface: Typeface,
  onChooseMemorized: () -> Unit,
  onChangeReminder: (RevisionSettings, isOn: Boolean) -> Unit,
  onBack: () -> Unit
) {
  val context = LocalContext.current
  val fontFamily = remember(mushafTypeface) { FontFamily(mushafTypeface) }
  val snackbars = remember { SnackbarHostState() }
  val notSaved = stringResource(R.string.learning_mistake_not_saved)
  LaunchedEffect(state.isSaveFailed) {
    if (state.isSaveFailed) {
      snackbars.showSnackbar(notSaved)
      state.eventSink(RevisionEvent.DismissError)
    }
  }
  val screen = state.screen
  Scaffold(
    topBar = {
      val title = if (screen is RevisionScreenState.Reciting) {
        stringResource(R.string.learning_revision_page, context.number(screen.page))
      } else {
        stringResource(R.string.learning_daily_revision)
      }
      LearningTopBar(title, onBack)
    },
    snackbarHost = { SnackbarHost(snackbars) }
  ) { padding ->
    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
      when (screen) {
        RevisionScreenState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
        is RevisionScreenState.MissingText -> MissingText(screen.isDownloading, state.eventSink)
        is RevisionScreenState.Overview -> OverviewContent(screen, onChooseMemorized, onChangeReminder, state.eventSink)
        is RevisionScreenState.Reciting -> RecitingContent(screen, quranNaming, fontFamily, state.eventSink)
        is RevisionScreenState.Drilling -> DrillContent(screen, quranNaming, fontFamily, state.eventSink)
        is RevisionScreenState.Summary -> SummaryContent(screen, state.eventSink)
      }
    }
  }
}

@Composable
internal fun LearningTopBar(title: String, onBack: () -> Unit) {
  TopAppBar(
    title = { Text(title) },
    navigationIcon = {
      IconButton(onClick = onBack) {
        Icon(QuranIcons.ArrowBack, contentDescription = stringResource(R.string.learning_mistake_back))
      }
    }
  )
}

@Composable
private fun MissingText(isDownloading: Boolean, eventSink: (RevisionEvent) -> Unit) {
  CenteredColumn {
    if (isDownloading) {
      CircularProgressIndicator()
      Text(stringResource(R.string.learning_revision_downloading), textAlign = TextAlign.Center)
    } else {
      Text(stringResource(R.string.learning_revision_missing_text), textAlign = TextAlign.Center)
      Button(onClick = { eventSink(RevisionEvent.DownloadText) }) {
        Text(stringResource(R.string.learning_similar_download))
      }
    }
  }
}

@Composable
private fun CenteredColumn(content: @Composable ColumnScope.() -> Unit) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
    content = content
  )
}

@Composable
private fun OverviewContent(
  overview: RevisionScreenState.Overview,
  onChooseMemorized: () -> Unit,
  onChangeReminder: (RevisionSettings, isOn: Boolean) -> Unit,
  eventSink: (RevisionEvent) -> Unit
) {
  val context = LocalContext.current
  val settings = overview.settings
  Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
    TodayCard(overview.plan, overview.memorizedAyahs, onStart = { eventSink(RevisionEvent.Start(isExtra = it)) })
    SettingRow(
      title = stringResource(R.string.learning_memorized),
      detail = context.ayahCount(overview.memorizedAyahs),
      modifier = Modifier.clickable(role = Role.Button, onClick = onChooseMemorized)
    ) {
      Icon(QuranIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HorizontalDivider()
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
      Text(stringResource(R.string.learning_revision_per_day), style = MaterialTheme.typography.titleMedium)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AYAHS_PER_DAY.forEach { count ->
          FilterChip(
            selected = count == settings.ayahsPerDay,
            onClick = { eventSink(RevisionEvent.ChangeSettings(settings.copy(ayahsPerDay = count))) },
            label = { Text(context.number(count)) }
          )
        }
      }
    }
    HorizontalDivider()
    val isReminderOn = settings.reminderMinute != null
    SettingRow(
      title = stringResource(R.string.learning_revision_reminder),
      detail = settings.reminderMinute?.let { minute ->
        val time = Calendar.getInstance().apply {
          set(Calendar.HOUR_OF_DAY, minute / 60)
          set(Calendar.MINUTE, minute % 60)
        }
        DateFormat.getTimeFormat(context).format(time.time)
      } ?: stringResource(R.string.learning_revision_reminder_off),
      modifier = Modifier.toggleable(isReminderOn, role = Role.Switch) { onChangeReminder(settings, it) }
    ) {
      Switch(checked = isReminderOn, onCheckedChange = null)
    }
  }
}

@Composable
internal fun TodayCard(plan: RevisionPlan, memorizedAyahs: Int, onStart: (isExtra: Boolean) -> Unit) {
  val context = LocalContext.current
  Card(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(20.dp)) {
      val later = plan.waiting - plan.ayahCount
      when {
        plan.ayahCount > 0 -> {
          Text(stringResource(R.string.learning_revision_today), style = MaterialTheme.typography.titleMedium)
          Text(context.ayahCount(plan.ayahCount), style = MaterialTheme.typography.headlineMedium)
          SessionPart.entries.forEach { part ->
            val count = plan.parts[part] ?: 0
            if (count > 0) Detail("${stringResource(part.label)}: ${context.number(count)}")
          }
        }
        plan.revisedToday > 0 || memorizedAyahs > 0 ->
          Text(stringResource(R.string.learning_revision_done_today), style = MaterialTheme.typography.headlineSmall)
        else -> Text(stringResource(R.string.learning_revision_nothing), style = MaterialTheme.typography.bodyLarge)
      }
      if (plan.revisedToday > 0) {
        Detail(stringResource(R.string.learning_revision_so_far, context.ayahCount(plan.revisedToday)))
      }
      if (later > 0) Detail(stringResource(R.string.learning_revision_waiting, context.ayahCount(later)))
      if (plan.ayahCount > 0) {
        Button(onClick = { onStart(false) }, modifier = Modifier.fillMaxWidth()) {
          Text(stringResource(R.string.learning_revision_start))
        }
      } else if (plan.waiting > 0) {
        OutlinedButton(onClick = { onStart(true) }) {
          Text(stringResource(R.string.learning_revision_more))
        }
      }
    }
  }
}

@Composable
internal fun Detail(text: String) {
  Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun SettingRow(
  title: String,
  detail: String?,
  modifier: Modifier = Modifier,
  control: @Composable () -> Unit
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth().then(modifier).padding(horizontal = 20.dp, vertical = 12.dp)
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleMedium)
      if (detail != null) Detail(detail)
    }
    control()
  }
}

@Composable
private fun SummaryContent(summary: RevisionScreenState.Summary, eventSink: (RevisionEvent) -> Unit) {
  val context = LocalContext.current
  CenteredColumn {
    Text(stringResource(R.string.learning_summary_title), style = MaterialTheme.typography.headlineMedium)
    Grade.entries.forEach { grade ->
      val count = summary.grades[grade] ?: 0
      if (count > 0) {
        Text(
          text = "${stringResource(grade.label)}: ${context.ayahCount(count)}",
          style = MaterialTheme.typography.titleMedium
        )
      }
    }
    if (summary.drills > 0) {
      Text(
        text = stringResource(
          R.string.learning_summary_drills,
          context.number(summary.drillsRight),
          context.number(summary.drills)
        ),
        style = MaterialTheme.typography.titleMedium
      )
    }
    if (Grade.WRONG in summary.grades) Detail(stringResource(R.string.learning_summary_tomorrow))
    Button(onClick = { eventSink(RevisionEvent.Leave) }) {
      Text(stringResource(R.string.learning_revision_done))
    }
    if (summary.waiting > 0) {
      OutlinedButton(onClick = { eventSink(RevisionEvent.Start(isExtra = true)) }) {
        Text(stringResource(R.string.learning_revision_more))
      }
    }
  }
}

private val AYAHS_PER_DAY = listOf(10, 20, 40, 80)
