package com.qurantutor.feature.learning.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.common.ui.core.QuranIcons
import com.quran.page.common.data.QuranNaming
import com.qurantutor.feature.learning.R
import com.qurantutor.feature.learning.revision.Detail
import com.qurantutor.feature.learning.revision.number
import com.qurantutor.feature.learning.similar.spanName
import com.qurantutor.learning.progress.PageProgress
import com.qurantutor.learning.progress.Strength
import com.qurantutor.learning.similar.AyahSpan

@Composable
internal fun StrengthLegend() {
  FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    (Strength.entries + null).forEach { strength ->
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(12.dp).background(strength.colors().fill, RoundedCornerShape(3.dp)))
        Text(stringResource(strength.label), style = MaterialTheme.typography.bodySmall)
      }
    }
  }
}

/** A sliver for each page of the juz, which open out into numbered ones. */
@Composable
internal fun JuzRow(
  juz: Int,
  pages: List<PageProgress>,
  isExpanded: Boolean,
  onToggle: () -> Unit,
  onChoosePage: (Int) -> Unit
) {
  val context = LocalContext.current
  Column(modifier = Modifier.fillMaxWidth()) {
    Column(
      verticalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier
        .fillMaxWidth()
        .clickable(role = Role.Button, onClick = onToggle)
        .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = stringResource(R.string.learning_memorized_juz_number, context.number(juz)),
          style = MaterialTheme.typography.titleSmall
        )
        val counts = pages.mapNotNull { it.strength }.groupingBy { it }.eachCount()
        Box(modifier = Modifier.weight(1f)) {
          Detail(
            Strength.entries.filter { it in counts }.map {
              stringResource(R.string.learning_strength_count, stringResource(it.label), context.number(counts.getValue(it)))
            }.joinToString(" · ")
          )
        }
        Icon(
          imageVector = QuranIcons.ExpandMore,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.rotate(if (isExpanded) 180f else 0f)
        )
      }
      if (!isExpanded) {
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
          pages.forEach {
            Box(
              Modifier.weight(1f).height(16.dp).background(it.strength.colors().fill, RoundedCornerShape(2.dp))
            )
          }
        }
      }
    }
    if (isExpanded) {
      Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
      ) {
        pages.chunked(PAGES_IN_ROW).forEach { row ->
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            row.forEach { PageCell(it, onClick = { onChoosePage(it.page) }, modifier = Modifier.weight(1f)) }
            repeat(PAGES_IN_ROW - row.size) { Spacer(Modifier.weight(1f)) }
          }
        }
      }
    }
  }
}

@Composable
private fun PageCell(page: PageProgress, onClick: () -> Unit, modifier: Modifier) {
  val context = LocalContext.current
  val colors = page.strength.colors()
  val number = context.number(page.page)
  val description = stringResource(
    R.string.learning_map_page,
    stringResource(R.string.learning_revision_page, number),
    stringResource(page.strength.label)
  )
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .height(48.dp)
      .clip(RoundedCornerShape(6.dp))
      .background(colors.fill)
      .clickable(role = Role.Button, onClick = onClick)
      .semantics { contentDescription = description }
  ) {
    Text(
      text = number,
      color = colors.content,
      style = MaterialTheme.typography.labelLarge,
      maxLines = 1,
      // the description has it
      modifier = Modifier.clearAndSetSemantics {}
    )
  }
}

/** What makes a page weak or strong, and the way to work on it. */
@Composable
internal fun PageDetails(page: PageProgress, quranNaming: QuranNaming, onRevise: () -> Unit, onOpen: () -> Unit) {
  val context = LocalContext.current
  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp)
  ) {
    Text(
      text = stringResource(R.string.learning_revision_page, context.number(page.page)),
      style = MaterialTheme.typography.headlineSmall
    )
    if (page.strength == null) {
      Detail(stringResource(R.string.learning_page_nothing))
    } else {
      Strength.entries.forEach { strength ->
        val ayahs = page.ayahs.filterValues { it == strength }.keys
        if (ayahs.isNotEmpty()) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
              Modifier.padding(top = 5.dp).size(12.dp).background(strength.colors().fill, RoundedCornerShape(3.dp))
            )
            Column {
              Text(stringResource(strength.label), style = MaterialTheme.typography.titleSmall)
              ayahs.inSpans().forEach { Detail(quranNaming.spanName(context, it)) }
            }
          }
        }
      }
      if (page.mistakes > 0) {
        Detail(stringResource(R.string.learning_page_mistakes, context.number(page.mistakes)))
      }
      Button(onClick = onRevise, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.learning_page_revise))
      }
    }
    OutlinedButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
      Text(stringResource(R.string.learning_page_open))
    }
  }
}

/** Joins ayahs that follow each other. They have to be in order. */
internal fun Collection<SuraAyah>.inSpans(): List<AyahSpan> =
  fold(emptyList()) { spans, (sura, ayah) ->
    val last = spans.lastOrNull()
    if (last != null && last.sura == sura && last.lastAyah + 1 == ayah) {
      spans.dropLast(1) + last.copy(lastAyah = ayah)
    } else {
      spans + AyahSpan(sura, ayah, ayah)
    }
  }

private const val PAGES_IN_ROW = 6
