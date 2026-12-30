package com.qurantutor.feature.learning.revision

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.quran.page.common.data.QuranNaming
import com.qurantutor.feature.learning.R
import com.qurantutor.feature.learning.mistakes.ayahName
import com.qurantutor.feature.learning.mistakes.mushafStyle
import com.qurantutor.learning.revision.Grade

/** A page with the ayahs to recite hidden until the learner checks them. */
@Composable
internal fun RecitingContent(
  reciting: RevisionScreenState.Reciting,
  quranNaming: QuranNaming,
  fontFamily: FontFamily,
  eventSink: (RevisionEvent) -> Unit
) {
  val current = reciting.current
  Column(modifier = Modifier.fillMaxSize()) {
    LinearProgressIndicator(
      progress = { reciting.answered.toFloat() / reciting.total },
      modifier = Modifier.fillMaxWidth()
    )
    // each page starts from its own place
    key(reciting.page) {
      val list = rememberLazyListState()
      // the end of the ayah before stays in view, to recite from
      val roomAbove = with(LocalDensity.current) { 140.dp.roundToPx() }
      LaunchedEffect(current?.ayah) {
        val index = reciting.ayahs.indexOf(current)
        if (index >= 0) list.scrollToItem(index, -roomAbove)
      }
      LazyColumn(
        state = list,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f).fillMaxWidth()
      ) {
        items(reciting.ayahs, key = { "${it.ayah.sura}:${it.ayah.ayah}" }) { ayah ->
          PageAyahRow(ayah, reciting.isVisible(ayah), isCurrent = ayah == current, quranNaming, fontFamily)
        }
      }
    }
    Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
      RecitingActions(reciting, eventSink)
    }
  }
}

@Composable
private fun PageAyahRow(
  ayah: PageAyah,
  isVisible: Boolean,
  isCurrent: Boolean,
  quranNaming: QuranNaming,
  fontFamily: FontFamily
) {
  val colors = MaterialTheme.colorScheme
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = if (isVisible) colors.surface else colors.surfaceVariant,
    border = if (isCurrent) BorderStroke(2.dp, colors.primary) else null,
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
      Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Text(
          text = quranNaming.ayahName(LocalContext.current, ayah.ayah),
          style = MaterialTheme.typography.labelLarge,
          color = if (isCurrent) colors.primary else colors.onSurfaceVariant
        )
        if (ayah.grade != null) {
          Text(
            text = stringResource(ayah.grade.label),
            style = MaterialTheme.typography.labelLarge,
            color = if (ayah.grade == Grade.WRONG) colors.error else colors.primary
          )
        }
      }
      if (isVisible) {
        MushafParagraph(ayah.text, fontFamily, if (ayah.isAsked) colors.onSurface else colors.onSurfaceVariant)
      } else {
        // only says that it's hidden, so that its length gives nothing away
        Text(
          text = stringResource(R.string.learning_revision_hidden),
          style = MaterialTheme.typography.bodyMedium,
          color = colors.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 8.dp)
        )
      }
    }
  }
}

@Composable
private fun RecitingActions(reciting: RevisionScreenState.Reciting, eventSink: (RevisionEvent) -> Unit) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxWidth().padding(16.dp)
  ) {
    when {
      reciting.current == null -> ContinueButton(eventSink)
      reciting.isRevealed -> {
        Text(stringResource(R.string.learning_revision_how_was_it))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          Grade.entries.reversed().forEach { grade ->
            OutlinedButton(
              onClick = { eventSink(RevisionEvent.Answer(grade)) },
              contentPadding = PaddingValues(horizontal = 4.dp),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
              Text(stringResource(grade.label), maxLines = 1)
            }
          }
        }
      }
      else -> {
        Text(stringResource(R.string.learning_revision_recite))
        Button(
          onClick = { eventSink(RevisionEvent.Reveal) },
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
          Text(stringResource(R.string.learning_revision_show))
        }
      }
    }
    if (reciting.canUndo) {
      TextButton(onClick = { eventSink(RevisionEvent.UndoAnswer) }) {
        Text(stringResource(R.string.learning_mistake_undo))
      }
    }
  }
}

@Composable
private fun ContinueButton(eventSink: (RevisionEvent) -> Unit) {
  Button(
    onClick = { eventSink(RevisionEvent.Continue) },
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
  ) {
    Text(stringResource(R.string.learning_revision_continue))
  }
}

@Composable
internal fun DrillContent(
  drilling: RevisionScreenState.Drilling,
  quranNaming: QuranNaming,
  fontFamily: FontFamily,
  eventSink: (RevisionEvent) -> Unit
) {
  val context = LocalContext.current
  val drill = drilling.drill
  val colors = MaterialTheme.colorScheme
  key(drilling.number) {
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
      val question = when (drill.kind) {
        DrillKind.WHICH_SURA -> R.string.learning_drill_which_sura
        DrillKind.WHAT_COMES_NEXT -> R.string.learning_drill_what_next
      }
      Text(stringResource(question), style = MaterialTheme.typography.titleLarge)
      // naming it would answer the other question
      if (drill.kind == DrillKind.WHAT_COMES_NEXT) {
        Text(
          text = quranNaming.ayahName(context, drill.ayah),
          style = MaterialTheme.typography.labelLarge,
          color = colors.onSurfaceVariant
        )
      }
      MushafParagraph(drill.text, fontFamily, colors.onSurface)
      drill.choices.forEachIndexed { index, choice ->
        val isAnswered = drilling.chosen != null
        val border = when {
          isAnswered && index == drill.answer -> BorderStroke(2.dp, colors.primary)
          index == drilling.chosen -> BorderStroke(2.dp, colors.error)
          else -> BorderStroke(1.dp, colors.outlineVariant)
        }
        Surface(
          onClick = { eventSink(RevisionEvent.ChooseInDrill(index)) },
          enabled = !isAnswered,
          shape = RoundedCornerShape(12.dp),
          border = border,
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
          Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            if (drill.kind == DrillKind.WHICH_SURA) {
              Text(quranNaming.getSuraName(context, choice.ayah.sura, wantPrefix = true))
            } else {
              MushafParagraph(choice.text, fontFamily, colors.onSurface)
            }
            if (isAnswered && drill.kind == DrillKind.WHAT_COMES_NEXT) {
              Text(
                text = quranNaming.ayahName(context, choice.ayah),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceVariant
              )
            }
          }
        }
      }
      if (drilling.chosen != null) {
        val isRight = drilling.chosen == drill.answer
        Text(
          text = if (isRight) {
            stringResource(R.string.learning_drill_right)
          } else {
            val answer = quranNaming.ayahName(context, drill.choices[drill.answer].ayah)
            stringResource(R.string.learning_drill_answer, answer)
          },
          style = MaterialTheme.typography.titleMedium,
          color = if (isRight) colors.primary else colors.error
        )
        ContinueButton(eventSink)
      }
    }
  }
}

/** The whole of [text], exactly as it was given. */
@Composable
private fun MushafParagraph(text: String, fontFamily: FontFamily, color: Color) {
  Text(text = text, color = color, style = mushafStyle(fontFamily), modifier = Modifier.fillMaxWidth())
}
