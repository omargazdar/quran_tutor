package com.qurantutor.feature.learning.reciting

import android.content.Context
import android.util.AttributeSet
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.common.ui.core.QuranTheme
import com.qurantutor.feature.learning.R
import com.qurantutor.learning.reciting.HiddenAyahs
import com.qurantutor.learning.reciting.Hiding

class RecitingBarActions(
  /** Shows the next ayah, or moves on once these pages are all shown. */
  val onNext: () -> Unit,
  val onMarkMistake: (SuraAyah) -> Unit,
  val onStop: () -> Unit,
  /** Someone asked for a word on a page that doesn't say where its words are. */
  val onNoWords: () -> Unit,
  val isLastPage: (Int) -> Boolean
)

/** What someone reciting needs at hand, at the bottom of the page. */
class RecitingBarView @JvmOverloads constructor(
  context: Context,
  attrs: AttributeSet? = null,
  defStyleAttr: Int = 0
) : AbstractComposeView(context, attrs, defStyleAttr) {
  private var bound: Pair<HiddenAyahs, RecitingBarActions>? by mutableStateOf(null)

  fun bind(hiddenAyahs: HiddenAyahs, actions: RecitingBarActions) {
    bound = hiddenAyahs to actions
  }

  @Composable
  override fun Content() {
    val (hiddenAyahs, actions) = bound ?: return
    val hiding by hiddenAyahs.hiding.collectAsState()
    val wordCounts by hiddenAyahs.wordCounts.collectAsState()
    hiding?.let {
      QuranTheme {
        RecitingBar(
          hiding = it,
          canShowWord = it.next in wordCounts,
          onHideLast = hiddenAyahs::hideLast,
          onShowWord = hiddenAyahs::showNextWord,
          actions = actions
        )
      }
    }
  }
}

@Composable
internal fun RecitingBar(
  hiding: Hiding,
  canShowWord: Boolean,
  onHideLast: () -> Unit,
  onShowWord: () -> Unit,
  actions: RecitingBarActions
) {
  val lastShown = hiding.lastShown
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerHighest,
    modifier = Modifier.fillMaxWidth()
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.windowInsetsPadding(
        WindowInsets.navigationBars.add(WindowInsets.displayCutout)
          .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
      )
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.widthIn(max = 600.dp).padding(horizontal = 8.dp, vertical = 6.dp)
      ) {
        BarAction(R.drawable.ic_stop_hiding, stringResource(R.string.learning_reciting_stop), onClick = actions.onStop)
        BarAction(
          R.drawable.ic_hide_again,
          stringResource(R.string.learning_reciting_hide_again),
          isEnabled = lastShown != null || hiding.nextWords > 0,
          onClick = onHideLast
        )
        BarAction(
          R.drawable.ic_next_word,
          stringResource(R.string.learning_reciting_one_word),
          isEnabled = hiding.next != null,
          isFaded = !canShowWord,
          onClick = if (canShowWord) onShowWord else actions.onNoWords
        )
        BarAction(
          com.qurantutor.learning.R.drawable.ic_mistake,
          stringResource(R.string.learning_reciting_mistake),
          isEnabled = lastShown != null,
          onClick = { lastShown?.let(actions.onMarkMistake) }
        )
        val label = when {
          hiding.next != null -> R.string.learning_reciting_next_ayah
          hiding.pages.any(actions.isLastPage) -> R.string.learning_reciting_finish
          else -> R.string.learning_reciting_next_page
        }
        Button(
          onClick = actions.onNext,
          contentPadding = PaddingValues(horizontal = 8.dp),
          modifier = Modifier.weight(2f).padding(start = 6.dp).heightIn(min = 48.dp)
        ) {
          Text(stringResource(label), textAlign = TextAlign.Center, maxLines = 2)
        }
      }
    }
  }
}

@Composable
private fun RowScope.BarAction(
  @DrawableRes icon: Int,
  label: String,
  isEnabled: Boolean = true,
  isFaded: Boolean = !isEnabled,
  onClick: () -> Unit
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    modifier = Modifier
      .weight(1f)
      .clip(RoundedCornerShape(12.dp))
      .clickable(enabled = isEnabled, role = Role.Button, onClick = onClick)
      .alpha(if (isFaded) DISABLED_ALPHA else 1f)
      .heightIn(min = 48.dp)
      .padding(vertical = 4.dp)
  ) {
    Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(22.dp))
    Text(
      label,
      style = MaterialTheme.typography.labelSmall,
      textAlign = TextAlign.Center,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis
    )
  }
}

private const val DISABLED_ALPHA = 0.38f

fun createRecitingHintToast(context: Context): ComposeView = createToast(context, R.string.learning_reciting_hint)

fun createNoWordsToast(context: Context): ComposeView = createToast(context, R.string.learning_reciting_no_words)

private fun createToast(context: Context, @StringRes text: Int): ComposeView =
  ComposeView(context).apply {
    setContent {
      QuranTheme {
        Surface(
          color = MaterialTheme.colorScheme.inverseSurface,
          contentColor = MaterialTheme.colorScheme.inverseOnSurface,
          shape = RoundedCornerShape(13.dp),
          modifier = Modifier.fillMaxWidth().padding(14.dp)
        ) {
          Text(stringResource(text), modifier = Modifier.padding(16.dp))
        }
      }
    }
  }
