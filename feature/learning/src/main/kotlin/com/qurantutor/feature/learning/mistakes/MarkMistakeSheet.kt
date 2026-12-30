package com.qurantutor.feature.learning.mistakes

import android.graphics.Typeface
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.quran.data.core.QuranInfo
import com.quran.labs.androidquran.common.ui.core.QuranIcons
import com.quran.labs.androidquran.common.ui.core.displayTime
import com.quran.page.common.data.QuranNaming
import com.qurantutor.feature.learning.R
import com.qurantutor.learning.mistakes.Mistake
import com.qurantutor.learning.mistakes.MistakeKind
import com.qurantutor.learning.mistakes.NumberedWord
import java.text.NumberFormat
import com.qurantutor.learning.R as LearningR

@Composable
internal fun MarkMistakeSheet(
  state: MarkMistakeState,
  quranNaming: QuranNaming,
  quranInfo: QuranInfo,
  mushafTypeface: Typeface,
  modifier: Modifier = Modifier
) {
  val fontFamily = remember(mushafTypeface) { FontFamily(mushafTypeface) }
  Column(modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 16.dp)) {
    if (state.isSaveFailed) {
      Text(
        text = stringResource(R.string.learning_mistake_not_saved),
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
      )
    }
    if (state.jump == null) {
      KindChoice(state, quranNaming, fontFamily)
    } else {
      JumpChoice(state.jump, quranNaming, quranInfo, fontFamily, state.eventSink)
    }
  }
}

@Composable
private fun KindChoice(state: MarkMistakeState, quranNaming: QuranNaming, fontFamily: FontFamily) {
  val context = LocalContext.current
  Text(
    text = stringResource(LearningR.string.learning_mark_mistake),
    style = MaterialTheme.typography.titleLarge,
    color = MaterialTheme.colorScheme.onSurface,
    modifier = Modifier.padding(horizontal = 20.dp)
  )
  Text(
    text = quranNaming.ayahName(context, state.ayah),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(horizontal = 20.dp)
  )
  if (state.words.isNotEmpty()) {
    AyahWords(state.words, state.selectedWord, fontFamily) { state.eventSink(MarkMistakeEvent.TapWord(it)) }
    Text(
      text = stringResource(R.string.learning_mistake_word_hint),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
    )
  }
  MistakeKind.entries.forEach { kind ->
    KindRow(kind) { state.eventSink(MarkMistakeEvent.ChooseKind(kind)) }
  }
  if (state.markedBefore.isNotEmpty()) {
    HorizontalDivider(Modifier.padding(vertical = 8.dp))
    SectionTitle(R.string.learning_mistake_marked_before)
    state.markedBefore.forEach { mistake ->
      MarkedBeforeRow(mistake, state.words, quranNaming, fontFamily, state.eventSink)
    }
  }
}

/** Words from the app's own text, right to left. A long ayah scrolls, so the choices below stay in reach. */
@Composable
private fun AyahWords(words: List<NumberedWord>, selected: Int?, fontFamily: FontFamily, onTap: (Int) -> Unit) {
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
    FlowRow(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(max = 200.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
      words.forEach { word ->
        val position = word.position
        val isSelected = position != null && position == selected
        Text(
          text = word.text,
          style = mushafStyle(fontFamily),
          color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .then(
              if (position == null) {
                Modifier
              } else {
                Modifier.toggleable(isSelected, role = Role.Checkbox) { onTap(position) }
              }
            )
            .padding(horizontal = 4.dp)
        )
      }
    }
  }
}

@Composable
private fun KindRow(kind: MistakeKind, onClick: () -> Unit) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .clickable(role = Role.Button, onClick = onClick)
      .padding(horizontal = 20.dp, vertical = 10.dp)
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = stringResource(kind.label),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface
      )
      Text(
        text = stringResource(kind.detail),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
    if (kind == MistakeKind.JUMPED) {
      Icon(QuranIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
private fun MarkedBeforeRow(
  mistake: Mistake,
  words: List<NumberedWord>,
  quranNaming: QuranNaming,
  fontFamily: FontFamily,
  eventSink: (MarkMistakeEvent) -> Unit
) {
  val context = LocalContext.current
  val word = remember(mistake, words) { mistake.wordIn(words.joinToString(" ") { it.text }) }
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp)
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = mistake.description(context, quranNaming),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface
      )
      Text(
        text = displayTime(context, mistake.markedAt, isExact = false),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
    if (word != null) {
      Text(word, style = mushafStyle(fontFamily), color = MaterialTheme.colorScheme.onSurface)
    }
    MistakeOptions(
      onClear = { eventSink(MarkMistakeEvent.Clear(mistake)) },
      onDelete = { eventSink(MarkMistakeEvent.Delete(mistake)) }
    )
  }
}

@Composable
private fun JumpChoice(
  jump: JumpState,
  quranNaming: QuranNaming,
  quranInfo: QuranInfo,
  fontFamily: FontFamily,
  eventSink: (MarkMistakeEvent) -> Unit
) {
  val context = LocalContext.current
  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
    IconButton(onClick = { eventSink(MarkMistakeEvent.Back) }) {
      Icon(
        QuranIcons.ArrowBack,
        contentDescription = stringResource(R.string.learning_mistake_back),
        tint = MaterialTheme.colorScheme.onSurface
      )
    }
    Text(
      text = stringResource(R.string.learning_mistake_where_to),
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onSurface
    )
  }
  jump.likely.forEach { AyahRow(it, quranNaming, fontFamily, eventSink) }
  TextButton(
    onClick = { eventSink(MarkMistakeEvent.ChooseJump(null)) },
    modifier = Modifier.padding(horizontal = 8.dp)
  ) {
    Text(stringResource(R.string.learning_mistake_not_sure_where))
  }
  HorizontalDivider(Modifier.padding(vertical = 8.dp))
  if (jump.likely.isNotEmpty()) SectionTitle(R.string.learning_mistake_somewhere_else)
  val numbers = remember(context) { NumberFormat.getIntegerInstance(context.resources.configuration.locales[0]) }
  val hint = when {
    jump.needsAyahOf != null -> stringResource(
      R.string.learning_mistake_add_ayah_number,
      quranNaming.getSuraName(context, jump.needsAyahOf, wantPrefix = false),
      numbers.format(quranInfo.getNumberOfAyahs(jump.needsAyahOf))
    )
    jump.isNothingFound -> stringResource(R.string.learning_mistake_nothing_found)
    else -> null
  }
  OutlinedTextField(
    state = jump.search,
    label = { Text(stringResource(R.string.learning_mistake_search)) },
    supportingText = hint?.let { { Text(it) } },
    lineLimits = TextFieldLineLimits.SingleLine,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)
  )
  jump.foundSuras.forEach { sura ->
    Text(
      text = quranNaming.getSuraName(context, sura, wantPrefix = true),
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier
        .fillMaxWidth()
        .clickable(role = Role.Button) { eventSink(MarkMistakeEvent.ChooseSura(sura)) }
        .padding(horizontal = 20.dp, vertical = 12.dp)
    )
  }
  jump.foundAyahs.forEach { AyahRow(it, quranNaming, fontFamily, eventSink) }
}

@Composable
private fun AyahRow(
  preview: AyahPreview,
  quranNaming: QuranNaming,
  fontFamily: FontFamily,
  eventSink: (MarkMistakeEvent) -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(role = Role.Button) { eventSink(MarkMistakeEvent.ChooseJump(preview.ayah)) }
      .padding(horizontal = 20.dp, vertical = 8.dp)
  ) {
    Text(
      text = quranNaming.ayahName(LocalContext.current, preview.ayah),
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.primary
    )
    if (preview.text != null) {
      MushafLine(preview.text, fontFamily, MaterialTheme.colorScheme.onSurface, maxLines = 2)
    }
  }
}

@Composable
private fun SectionTitle(@StringRes title: Int) {
  Text(
    text = stringResource(title),
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
  )
}
