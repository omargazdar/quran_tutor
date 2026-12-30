package com.qurantutor.feature.learning.mistakes

import android.content.Context
import android.graphics.Typeface
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.unit.dp
import com.quran.data.core.QuranInfo
import com.quran.data.di.AppCoroutineScope
import com.quran.data.di.QuranReadingScope
import com.quran.data.model.SuraAyah
import com.quran.data.source.UthmaniAyahTextSource
import com.quran.labs.androidquran.common.ui.core.QuranTheme
import com.quran.labs.androidquran.common.ui.core.findSuraNameMatches
import com.quran.mobile.di.QuranReadingActivityComponentProvider
import com.quran.page.common.data.QuranNaming
import com.quran.page.common.data.UthmaniTypefaceProvider
import com.qurantutor.learning.mistakes.MistakesDao
import com.qurantutor.learning.similar.SimilarAyahsSource
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject

@ContributesTo(QuranReadingScope::class)
interface MarkMistakeComponent {
  fun inject(view: MarkMistakeWrapper)
}

/** Remove it in [onDismissed]. [onMarked] comes after that, with a way to take the mistake back. */
class MarkMistakeWrapper(
  context: Context,
  provider: QuranReadingActivityComponentProvider,
  ayah: SuraAyah,
  private val onDismissed: () -> Unit,
  onMarked: (undo: () -> Unit) -> Unit
) : AbstractComposeView(context) {
  @Inject lateinit var mistakesDao: MistakesDao
  @Inject lateinit var textSource: UthmaniAyahTextSource
  @Inject lateinit var similarAyahs: SimilarAyahsSource
  @Inject lateinit var finder: AyahFinder
  @Inject lateinit var quranInfo: QuranInfo
  @Inject lateinit var quranNaming: QuranNaming
  @Inject lateinit var typefaceProvider: UthmaniTypefaceProvider
  @Inject lateinit var appScope: AppCoroutineScope

  private val presenter: MarkMistakePresenter

  init {
    (provider.provideQuranReadingActivityComponent() as MarkMistakeComponent).inject(this)
    presenter = MarkMistakePresenter(
      ayah = ayah,
      mistakesDao = mistakesDao,
      textSource = textSource,
      similarAyahs = similarAyahs,
      finder = finder,
      surasNamed = { findSuraNameMatches(context, it).keys },
      scope = appScope,
      onMarked = { undo ->
        // it may have been closed while the mistake was being saved
        if (isAttachedToWindow) onDismissed()
        onMarked(undo)
      }
    )
  }

  @Composable
  override fun Content() {
    val state = presenter.present()
    QuranTheme {
      MarkMistakeBottomSheet(state, quranNaming, quranInfo, remember { typefaceProvider.typeface() }, onDismissed)
    }
  }
}

@Composable
internal fun MarkMistakeBottomSheet(
  state: MarkMistakeState,
  quranNaming: QuranNaming,
  quranInfo: QuranInfo,
  mushafTypeface: Typeface,
  onDismissed: () -> Unit
) {
  ModalBottomSheet(
    onDismissRequest = onDismissed,
    sheetState = rememberBottomSheetState(
      initialValue = SheetValue.Hidden,
      enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    ),
    dragHandle = null,
    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
    contentWindowInsets = { WindowInsets.safeDrawing },
    containerColor = MaterialTheme.colorScheme.surface
  ) {
    MarkMistakeSheet(state, quranNaming, quranInfo, mushafTypeface)
  }
}
