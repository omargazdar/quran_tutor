package com.qurantutor.feature.learning.mistakes

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.quran.data.model.SuraAyah
import com.quran.page.common.data.QuranNaming
import com.qurantutor.feature.learning.R
import com.qurantutor.feature.learning.similar.spanName
import com.qurantutor.learning.mistakes.Mistake
import com.qurantutor.learning.mistakes.MistakeKind
import com.qurantutor.learning.mistakes.numberedWords
import com.qurantutor.learning.similar.AyahSpan

@get:StringRes
internal val MistakeKind.label: Int
  get() = when (this) {
    MistakeKind.FORGOT -> R.string.learning_mistake_forgot
    MistakeKind.WRONG_WORD -> R.string.learning_mistake_wrong_word
    MistakeKind.WRONG_VOWEL -> R.string.learning_mistake_wrong_vowel
    MistakeKind.JUMPED -> R.string.learning_mistake_jumped
  }

@get:StringRes
internal val MistakeKind.detail: Int
  get() = when (this) {
    MistakeKind.FORGOT -> R.string.learning_mistake_forgot_detail
    MistakeKind.WRONG_WORD -> R.string.learning_mistake_wrong_word_detail
    MistakeKind.WRONG_VOWEL -> R.string.learning_mistake_wrong_vowel_detail
    MistakeKind.JUMPED -> R.string.learning_mistake_jumped_detail
  }

/** Such as "An-Naml, 10". */
internal fun QuranNaming.ayahName(context: Context, ayah: SuraAyah): String =
  spanName(context, AyahSpan(ayah.sura, ayah.ayah, ayah.ayah))

internal fun Mistake.description(context: Context, quranNaming: QuranNaming): String {
  val jumpedTo = jumpedTo ?: return context.getString(kind.label)
  return context.getString(R.string.learning_mistake_jumped_to, quranNaming.ayahName(context, jumpedTo))
}

/** The word that was marked, as it is in [ayahText]. */
internal fun Mistake.wordIn(ayahText: String): String? {
  val marked = word ?: return null
  val words = ayahText.numberedWords().filter { it.position != null }
  return if (words.size == marked.wordsInAyah) words.getOrNull(marked.position - 1)?.text else null
}

internal fun mushafStyle(fontFamily: FontFamily) = TextStyle(
  fontFamily = fontFamily,
  fontSize = 22.sp,
  lineHeight = 40.sp,
  textAlign = TextAlign.Right,
  textDirection = TextDirection.Rtl
)

@Composable
internal fun MushafLine(text: String, fontFamily: FontFamily, color: Color, maxLines: Int = 1) {
  Text(
    text = text,
    color = color,
    style = mushafStyle(fontFamily),
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
    modifier = Modifier.fillMaxWidth()
  )
}

@Composable
internal fun MistakeOptions(onClear: () -> Unit, onDelete: () -> Unit) {
  var isOpen by remember { mutableStateOf(false) }
  Box {
    IconButton(onClick = { isOpen = true }) {
      Icon(
        imageVector = ImageVector.vectorResource(R.drawable.ic_more),
        contentDescription = stringResource(R.string.learning_mistake_options),
        tint = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
    DropdownMenu(
      expanded = isOpen,
      onDismissRequest = { isOpen = false },
      containerColor = MaterialTheme.colorScheme.surface
    ) {
      DropdownMenuItem(
        text = { Text(stringResource(R.string.learning_mistake_clear)) },
        onClick = {
          isOpen = false
          onClear()
        }
      )
      DropdownMenuItem(
        text = { Text(stringResource(R.string.learning_mistake_delete)) },
        onClick = {
          isOpen = false
          onDelete()
        }
      )
    }
  }
}
