package com.qurantutor.feature.learning.similar

import android.graphics.Typeface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quran.data.model.SuraAyah
import com.quran.page.common.data.QuranNaming
import com.qurantutor.feature.learning.R
import com.qurantutor.learning.similar.AyahSpan
import com.qurantutor.learning.similar.ComparedWord
import com.qurantutor.learning.similar.WordMatch
import kotlinx.collections.immutable.ImmutableList

@Composable
fun SimilarAyahsContent(
  state: SimilarAyahsState,
  quranNaming: QuranNaming,
  mushafTypeface: Typeface,
  onGoTo: (AyahSpan) -> Unit,
  onSelect: (SuraAyah) -> Unit,
  onDownloadText: () -> Unit,
  modifier: Modifier = Modifier
) {
  Box(modifier.fillMaxSize().navigationBarsPadding()) {
    when (state) {
      SimilarAyahsState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
      SimilarAyahsState.MissingText -> MissingText(onDownloadText)
      is SimilarAyahsState.Loaded -> LoadedContent(state, quranNaming, mushafTypeface, onGoTo, onSelect)
    }
  }
}

@Composable
private fun MissingText(onDownloadText: () -> Unit) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxWidth().padding(16.dp)
  ) {
    Text(
      text = stringResource(R.string.learning_similar_missing_text),
      color = MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.Center
    )
    Button(onClick = onDownloadText) {
      Text(stringResource(R.string.learning_similar_download))
    }
  }
}

@Composable
private fun LoadedContent(
  state: SimilarAyahsState.Loaded,
  quranNaming: QuranNaming,
  mushafTypeface: Typeface,
  onGoTo: (AyahSpan) -> Unit,
  onSelect: (SuraAyah) -> Unit
) {
  val context = LocalContext.current
  val fontFamily = remember(mushafTypeface) { FontFamily(mushafTypeface) }
  LazyColumn(
    contentPadding = PaddingValues(12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxSize()
  ) {
    if (state.comparisons.isEmpty() && state.identical.isEmpty()) {
      item {
        Text(
          text = stringResource(R.string.learning_no_similar_ayahs),
          color = MaterialTheme.colorScheme.onSurface
        )
      }
    }
    items(state.comparisons, key = { "${it.here.span}-${it.there.span}" }) { comparison ->
      ComparisonCard(
        comparison = comparison,
        isOnlyOne = state.comparisons.size == 1,
        quranNaming = quranNaming,
        fontFamily = fontFamily,
        onGoTo = { onGoTo(comparison.there.span) }
      )
    }
    if (state.identical.isNotEmpty()) {
      item {
        ChipSection(
          title = stringResource(R.string.learning_similar_same_wording),
          items = state.identical,
          label = { quranNaming.spanName(context, it) },
          onClick = onGoTo
        )
      }
    }
    if (state.othersOnPage.isNotEmpty()) {
      item {
        ChipSection(
          title = stringResource(R.string.learning_similar_also_on_page),
          items = state.othersOnPage,
          label = { quranNaming.spanName(context, AyahSpan(it.sura, it.ayah, it.ayah)) },
          onClick = onSelect
        )
      }
    }
  }
}

@Composable
private fun ComparisonCard(
  comparison: AyahComparison,
  isOnlyOne: Boolean,
  quranNaming: QuranNaming,
  fontFamily: FontFamily,
  onGoTo: () -> Unit
) {
  // with several to choose from, this ayah would only be repeated in each
  var isComparing by rememberSaveable { mutableStateOf(isOnlyOne) }
  Card(modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
      Passage(comparison.there, quranNaming, fontFamily)
      if (isComparing) {
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Passage(comparison.here, quranNaming, fontFamily)
      }
      Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
        TextButton(onClick = { isComparing = !isComparing }) {
          Text(
            stringResource(
              if (isComparing) R.string.learning_similar_hide_comparison else R.string.learning_similar_compare
            )
          )
        }
        TextButton(onClick = onGoTo) {
          Text(stringResource(R.string.learning_similar_go_to_ayah))
        }
      }
    }
  }
}

@Composable
private fun Passage(passage: ComparedPassage, quranNaming: QuranNaming, fontFamily: FontFamily) {
  val differentColor = MaterialTheme.colorScheme.primary
  val unrelatedColor = MaterialTheme.colorScheme.onSurfaceVariant
  val text = remember(passage, differentColor, unrelatedColor) {
    passage.styledText(differentColor, unrelatedColor)
  }
  Text(
    text = quranNaming.spanName(LocalContext.current, passage.span),
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.onSurface
  )
  MushafText(text, fontFamily, MaterialTheme.colorScheme.onSurface)
  if (passage.following != null) {
    Text(
      text = stringResource(R.string.learning_similar_followed_by),
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    MushafText(AnnotatedString(passage.following), fontFamily, MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun MushafText(text: AnnotatedString, fontFamily: FontFamily, color: Color) {
  Text(
    text = text,
    color = color,
    style = TextStyle(
      fontFamily = fontFamily,
      fontSize = 24.sp,
      lineHeight = 44.sp,
      textAlign = TextAlign.Right,
      textDirection = TextDirection.Rtl
    ),
    modifier = Modifier.fillMaxWidth()
  )
}

@Composable
private fun <T> ChipSection(title: String, items: ImmutableList<T>, label: (T) -> String, onClick: (T) -> Unit) {
  Column {
    Text(
      text = title,
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.onSurface
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      items.forEach { item ->
        SuggestionChip(onClick = { onClick(item) }, label = { Text(label(item)) })
      }
    }
  }
}

/** Colors whole words only, so letters still join up inside each one. */
internal fun ComparedPassage.styledText(differentColor: Color, unrelatedColor: Color): AnnotatedString {
  val different = SpanStyle(color = differentColor, background = differentColor.copy(alpha = 0.14f))
  val unrelated = SpanStyle(color = unrelatedColor)
  return buildAnnotatedString {
    fun appendWord(word: ComparedWord) {
      when (word.match) {
        WordMatch.SAME -> append(word.text)
        WordMatch.DIFFERENT -> withStyle(different) { append(word.text) }
        WordMatch.UNRELATED -> withStyle(unrelated) { append(word.text) }
      }
    }
    verses.forEachIndexed { index, verse ->
      if (index > 0) append(" ")
      verse.words.forEachIndexed { wordIndex, word ->
        if (wordIndex > 0) append(" ")
        appendWord(word)
      }
      // the mushaf font draws the end-of-ayah ornament around Arabic digits
      if (verses.size > 1) append(" " + verse.ayah.toArabicDigits())
    }
  }
}

private fun Int.toArabicDigits(): String = toString().map { '٠' + (it - '0') }.joinToString("")
