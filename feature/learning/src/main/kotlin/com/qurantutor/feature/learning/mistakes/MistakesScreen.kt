package com.qurantutor.feature.learning.mistakes

import android.graphics.Typeface
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.common.ui.core.QuranIcons
import com.quran.labs.androidquran.common.ui.core.displayTime
import com.quran.page.common.data.QuranNaming
import com.qurantutor.feature.learning.R
import com.qurantutor.feature.learning.similar.ayahNumbers
import com.qurantutor.learning.similar.AyahSpan

@Composable
internal fun MistakesScreen(
  state: MistakesState,
  quranNaming: QuranNaming,
  mushafTypeface: Typeface,
  onOpenAyah: (SuraAyah) -> Unit,
  onBack: () -> Unit
) {
  val snackbars = remember { SnackbarHostState() }
  MistakesSnackbar(state, snackbars)
  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(stringResource(R.string.learning_my_mistakes)) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(QuranIcons.ArrowBack, contentDescription = stringResource(R.string.learning_mistake_back))
          }
        }
      )
    },
    snackbarHost = { SnackbarHost(snackbars) }
  ) { padding ->
    val suras = state.suras
    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
      when {
        suras == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
        suras.isEmpty() -> Text(
          text = stringResource(R.string.learning_no_mistakes),
          textAlign = TextAlign.Center,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.align(Alignment.Center).padding(32.dp)
        )
        else -> MistakesList(suras, quranNaming, mushafTypeface, onOpenAyah, state.eventSink)
      }
    }
  }
}

@Composable
private fun MistakesSnackbar(state: MistakesState, snackbars: SnackbarHostState) {
  val cleared = stringResource(R.string.learning_mistake_cleared)
  val deleted = stringResource(R.string.learning_mistake_deleted)
  val undo = stringResource(R.string.learning_mistake_undo)
  val notSaved = stringResource(R.string.learning_mistake_not_saved)
  LaunchedEffect(state.removed) {
    val removed = state.removed ?: return@LaunchedEffect
    val message = if (removed.wasDeleted) deleted else cleared
    val result = snackbars.showSnackbar(message, actionLabel = undo, duration = SnackbarDuration.Long)
    state.eventSink(
      if (result == SnackbarResult.ActionPerformed) MistakesEvent.Undo(removed) else MistakesEvent.DismissUndo(removed)
    )
  }
  LaunchedEffect(state.isSaveFailed) {
    if (state.isSaveFailed) {
      snackbars.showSnackbar(notSaved)
      state.eventSink(MistakesEvent.DismissError)
    }
  }
}

@Composable
private fun MistakesList(
  suras: List<SuraMistakes>,
  quranNaming: QuranNaming,
  mushafTypeface: Typeface,
  onOpenAyah: (SuraAyah) -> Unit,
  eventSink: (MistakesEvent) -> Unit
) {
  val context = LocalContext.current
  val fontFamily = remember(mushafTypeface) { FontFamily(mushafTypeface) }
  LazyColumn(modifier = Modifier.fillMaxSize()) {
    suras.forEach { (sura, mistakes) ->
      item(key = sura) {
        Text(
          text = quranNaming.getSuraName(context, sura, wantPrefix = true),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp)
            .semantics { heading() }
        )
      }
      items(mistakes, key = { it.mistake.id }) { item ->
        MistakeRow(item, quranNaming, fontFamily, onOpenAyah, eventSink)
      }
    }
  }
}

@Composable
private fun MistakeRow(
  item: MistakeItem,
  quranNaming: QuranNaming,
  fontFamily: FontFamily,
  onOpenAyah: (SuraAyah) -> Unit,
  eventSink: (MistakesEvent) -> Unit
) {
  val context = LocalContext.current
  val mistake = item.mistake
  val (sura, ayah) = mistake.ayah
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onOpenAyah(mistake.ayah) }
      .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = stringResource(R.string.learning_mistake_ayah, AyahSpan(sura, ayah, ayah).ayahNumbers(context)),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface
      )
      if (item.ayahText != null) {
        // the word itself, if one was marked, and otherwise how the ayah starts
        val word = remember(item) { mistake.wordIn(item.ayahText) }
        MushafLine(
          text = word ?: item.ayahText,
          fontFamily = fontFamily,
          color = if (word == null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
        )
      }
      Text(
        text = mistake.description(context, quranNaming),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface
      )
      Text(
        text = displayTime(context, mistake.markedAt, isExact = false),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
    MistakeOptions(
      onClear = { eventSink(MistakesEvent.Clear(mistake)) },
      onDelete = { eventSink(MistakesEvent.Delete(mistake)) }
    )
  }
}
