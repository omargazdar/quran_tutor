package com.qurantutor.feature.learning.revision

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.quran.page.common.data.QuranNaming
import com.qurantutor.feature.learning.R
import com.qurantutor.learning.revision.Coverage

private enum class MemorizedTab(@param:StringRes val title: Int) {
  SURAS(R.string.learning_memorized_suras),
  JUZ(R.string.learning_memorized_juz),
  PAGES(R.string.learning_memorized_pages)
}

@Composable
internal fun MemorizedScreen(state: MemorizedState, quranNaming: QuranNaming, onBack: () -> Unit) {
  val context = LocalContext.current
  var tab by rememberSaveable { mutableStateOf(MemorizedTab.SURAS) }
  Scaffold(topBar = { LearningTopBar(stringResource(R.string.learning_memorized), onBack) }) { padding ->
    Column(modifier = Modifier.fillMaxSize().padding(padding)) {
      Text(
        text = context.ayahCount(state.memorizedAyahs),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 20.dp)
      )
      if (state.isSaveFailed) {
        Text(
          text = stringResource(R.string.learning_mistake_not_saved),
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
      }
      SettingRow(
        title = stringResource(R.string.learning_memorized_new),
        detail = stringResource(R.string.learning_memorized_new_detail),
        modifier = Modifier.toggleable(state.isAddingNew, role = Role.Switch) {
          state.eventSink(MemorizedEvent.SetAddingNew(it))
        }
      ) {
        Switch(checked = state.isAddingNew, onCheckedChange = null)
      }
      PrimaryTabRow(selectedTabIndex = tab.ordinal) {
        MemorizedTab.entries.forEach {
          Tab(selected = it == tab, onClick = { tab = it }, text = { Text(stringResource(it.title)) })
        }
      }
      when (tab) {
        MemorizedTab.SURAS -> CoverageList(
          coverages = state.suras,
          title = { quranNaming.getSuraNameWithNumber(context, it, wantPrefix = false) },
          onToggle = { state.eventSink(MemorizedEvent.ToggleSura(it)) }
        )
        MemorizedTab.JUZ -> CoverageList(
          coverages = state.juz,
          title = { context.getString(R.string.learning_memorized_juz_number, context.number(it)) },
          onToggle = { state.eventSink(MemorizedEvent.ToggleJuz(it)) }
        )
        MemorizedTab.PAGES -> PagesForm(state)
      }
    }
  }
}

/** Numbered from 1. */
@Composable
private fun CoverageList(coverages: List<Coverage>, title: (Int) -> String, onToggle: (Int) -> Unit) {
  LazyColumn(modifier = Modifier.fillMaxSize()) {
    items(coverages.size) { index ->
      val toggleState = when (coverages[index]) {
        Coverage.NONE -> ToggleableState.Off
        Coverage.PART -> ToggleableState.Indeterminate
        Coverage.ALL -> ToggleableState.On
      }
      SettingRow(
        title = title(index + 1),
        detail = null,
        modifier = Modifier.triStateToggleable(toggleState, role = Role.Checkbox) { onToggle(index + 1) }
      ) {
        TriStateCheckbox(state = toggleState, onClick = null)
      }
      HorizontalDivider()
    }
  }
}

@Composable
private fun PagesForm(state: MemorizedState) {
  val context = LocalContext.current
  Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
      PageField(state.firstPage, R.string.learning_memorized_first_page, Modifier.weight(1f))
      PageField(state.lastPage, R.string.learning_memorized_last_page, Modifier.weight(1f))
    }
    Text(
      text = stringResource(R.string.learning_memorized_page_hint, context.number(state.lastPageOfQuran)),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Button(onClick = { state.eventSink(MemorizedEvent.TogglePages) }, enabled = state.pages != null) {
      val label =
        if (state.pages == Coverage.ALL) R.string.learning_memorized_remove else R.string.learning_memorized_add
      Text(stringResource(label))
    }
  }
}

@Composable
private fun PageField(field: TextFieldState, @StringRes label: Int, modifier: Modifier) {
  OutlinedTextField(
    state = field,
    label = { Text(stringResource(label)) },
    lineLimits = TextFieldLineLimits.SingleLine,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    modifier = modifier
  )
}
