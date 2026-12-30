package com.qurantutor.feature.learning.progress

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.quran.labs.androidquran.common.ui.core.QuranIcons
import com.quran.page.common.data.QuranNaming
import com.qurantutor.feature.learning.R
import com.qurantutor.feature.learning.mistakes.ayahName
import com.qurantutor.feature.learning.revision.Detail
import com.qurantutor.feature.learning.revision.SettingRow
import com.qurantutor.feature.learning.revision.TodayCard
import com.qurantutor.feature.learning.revision.ayahCount
import com.qurantutor.feature.learning.revision.number
import com.qurantutor.learning.progress.ConfusedPair
import com.qurantutor.learning.progress.MistakeWeek
import com.qurantutor.learning.progress.PageProgress
import com.qurantutor.learning.progress.Progress
import java.text.SimpleDateFormat
import java.util.Date
import java.util.TimeZone
import kotlin.time.Duration.Companion.days

/** Where the Learning tab leads. */
interface LearningActions {
  fun startToday(isExtra: Boolean)
  fun chooseMemorized()
  fun reviseWeak()
  fun revisePage(page: PageProgress)
  fun revisePair(pair: ConfusedPair)
  fun openPage(page: PageProgress)
  fun openMistakes()
  fun saveRecords()
  fun restoreRecords()
}

/** [state] is null while it's loading. */
@Composable
internal fun LearningScreen(state: LearningState?, quranNaming: QuranNaming, actions: LearningActions) {
  Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
    if (state == null) {
      Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() }
      return@Surface
    }
    var chosenPage by rememberSaveable { mutableStateOf<Int?>(null) }
    LearningContent(state, quranNaming, actions, onChoosePage = { chosenPage = it })
    state.progress.pages.find { it.page == chosenPage }?.let { page ->
      ModalBottomSheet(
        onDismissRequest = { chosenPage = null },
        contentWindowInsets = { WindowInsets.safeDrawing },
        containerColor = MaterialTheme.colorScheme.surface
      ) {
        PageDetails(
          page = page,
          quranNaming = quranNaming,
          onRevise = {
            chosenPage = null
            actions.revisePage(page)
          },
          onOpen = {
            chosenPage = null
            actions.openPage(page)
          }
        )
      }
    }
  }
}

@Composable
private fun LearningContent(
  state: LearningState,
  quranNaming: QuranNaming,
  actions: LearningActions,
  onChoosePage: (Int) -> Unit
) {
  val context = LocalContext.current
  val progress = state.progress
  var expandedJuz by rememberSaveable { mutableStateOf<Int?>(null) }
  var showsAllJuz by rememberSaveable { mutableStateOf(false) }
  val pagesByJuz = progress.pages.groupBy { it.juz }
  val myJuz = pagesByJuz.filterValues { pages -> pages.any { it.strength != null } }

  LazyColumn(
    contentPadding = WindowInsets.navigationBars.asPaddingValues(),
    modifier = Modifier.fillMaxSize()
  ) {
    item(key = "today") { TodayCard(state.plan, state.memorizedAyahs, actions::startToday) }
    item(key = "memorized") {
      LinkRow(
        title = stringResource(R.string.learning_memorized),
        detail = context.ayahCount(state.memorizedAyahs),
        onClick = actions::chooseMemorized
      )
    }
    item(key = "mistakes") {
      LinkRow(stringResource(R.string.learning_my_mistakes), detail = null, onClick = actions::openMistakes)
      HorizontalDivider()
    }

    item(key = "map") { MapHeader(progress, isEmpty = myJuz.isEmpty(), onReviseWeak = actions::reviseWeak) }
    val shownJuz = if (showsAllJuz) pagesByJuz else myJuz
    items(shownJuz.toList(), key = { (juz, _) -> juz }) { (juz, pages) ->
      JuzRow(
        juz = juz,
        pages = pages,
        isExpanded = juz == expandedJuz,
        onToggle = { expandedJuz = if (juz == expandedJuz) null else juz },
        onChoosePage = onChoosePage
      )
    }
    if (myJuz.size < pagesByJuz.size) {
      item(key = "all juz") {
        TextButton(onClick = { showsAllJuz = !showsAllJuz }, modifier = Modifier.padding(horizontal = 8.dp)) {
          Text(stringResource(if (showsAllJuz) R.string.learning_map_my_juz else R.string.learning_map_all_juz))
        }
      }
    }

    if (progress.confusedPairs.isNotEmpty()) pairs(progress.confusedPairs, quranNaming, actions)
    if (progress.weeks.any { it.mistakes > 0 }) {
      item(key = "weeks") {
        SectionTitle(R.string.learning_weeks_title)
        WeeksChart(progress.weeks)
      }
    }
    item(key = "records") { Records(actions) }
  }
}

@Composable
private fun SectionTitle(title: Int) {
  Text(
    text = stringResource(title),
    style = MaterialTheme.typography.titleMedium,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp).semantics { heading() }
  )
}

@Composable
private fun LinkRow(title: String, detail: String?, onClick: () -> Unit) {
  SettingRow(title, detail, Modifier.clickable(role = Role.Button, onClick = onClick)) {
    Icon(QuranIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun MapHeader(progress: Progress, isEmpty: Boolean, onReviseWeak: () -> Unit) {
  val context = LocalContext.current
  SectionTitle(R.string.learning_map_title)
  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp)
  ) {
    if (isEmpty) {
      Detail(stringResource(R.string.learning_map_hint))
    } else {
      StrengthLegend()
    }
    if (progress.weakAyahs.isNotEmpty()) {
      Text(
        text = stringResource(R.string.learning_weak_ayahs, context.number(progress.weakAyahs.size)),
        style = MaterialTheme.typography.bodyLarge
      )
      Button(onClick = onReviseWeak) { Text(stringResource(R.string.learning_revise_weak)) }
    }
  }
}

private fun LazyListScope.pairs(pairs: List<ConfusedPair>, quranNaming: QuranNaming, actions: LearningActions) {
  item(key = "pairs") { SectionTitle(R.string.learning_pairs_title) }
  items(pairs.take(MOST_PAIRS), key = { "${it.first}-${it.second}" }) { pair ->
    val context = LocalContext.current
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(quranNaming.ayahName(context, pair.first), style = MaterialTheme.typography.titleSmall)
        Text(quranNaming.ayahName(context, pair.second), style = MaterialTheme.typography.titleSmall)
        Detail(stringResource(R.string.learning_pairs_times, context.number(pair.times)))
      }
      TextButton(onClick = { actions.revisePair(pair) }) { Text(stringResource(R.string.learning_pairs_revise)) }
    }
  }
}

@Composable
private fun WeeksChart(weeks: List<MistakeWeek>) {
  val context = LocalContext.current
  val most = weeks.maxOf { it.mistakes }.coerceAtLeast(1)
  Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
      weeks.forEach { week ->
        val description =
          stringResource(R.string.learning_weeks_count, context.dayName(week.firstDay), context.number(week.mistakes))
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = description }
        ) {
          Text(context.number(week.mistakes), style = MaterialTheme.typography.labelMedium)
          Box(
            Modifier
              .widthIn(max = 24.dp)
              .fillMaxWidth()
              .height(BAR_HEIGHT * week.mistakes / most)
              .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
          )
        }
      }
    }
    HorizontalDivider()
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
      Text(context.dayName(weeks.first().firstDay), style = MaterialTheme.typography.labelMedium)
      Text(stringResource(R.string.learning_weeks_this_week), style = MaterialTheme.typography.labelMedium)
    }
  }
}

@Composable
private fun Records(actions: LearningActions) {
  SectionTitle(R.string.learning_records_title)
  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 24.dp)
  ) {
    Detail(stringResource(R.string.learning_records_detail))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      OutlinedButton(onClick = actions::saveRecords) { Text(stringResource(R.string.learning_records_save)) }
      OutlinedButton(onClick = actions::restoreRecords) { Text(stringResource(R.string.learning_records_restore)) }
    }
  }
}

/** Such as "4 Nov". [day] counts days since 1970, so the time zone has no part in it. */
private fun Context.dayName(day: Long): String {
  val locale = resources.configuration.locales[0]
  val format = SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "d MMM"), locale)
  format.timeZone = TimeZone.getTimeZone("UTC")
  return format.format(Date(day.days.inWholeMilliseconds))
}

private val BAR_HEIGHT = 96.dp
private const val MOST_PAIRS = 5
