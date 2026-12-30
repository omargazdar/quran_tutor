package com.quran.labs.androidquran.ui.fragment

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.quran.data.model.SuraAyah
import com.quran.data.model.selection.AyahSelection
import com.quran.labs.androidquran.common.ui.core.QuranTheme
import com.quran.labs.androidquran.ui.PagerActivity
import com.quran.labs.androidquran.ui.helpers.SlidingPagerAdapter
import com.quran.mobile.di.AyahActionFragmentProvider
import com.quran.page.common.data.QuranNaming
import com.quran.page.common.data.UthmaniTypefaceProvider
import com.qurantutor.feature.learning.revision.ArabicTextDownloader
import com.qurantutor.feature.learning.similar.SimilarAyahsContent
import com.qurantutor.feature.learning.similar.SimilarAyahsLoader
import com.qurantutor.feature.learning.similar.SimilarAyahsState
import com.qurantutor.learning.similar.AyahSpan
import com.qurantutor.learning.text.ArabicTextStatus
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import com.qurantutor.learning.R as LearningR

class SimilarAyahsFragment : AyahActionFragment() {
  @Inject lateinit var loader: SimilarAyahsLoader
  @Inject lateinit var quranNaming: QuranNaming
  @Inject lateinit var typefaceProvider: UthmaniTypefaceProvider
  @Inject lateinit var downloader: ArabicTextDownloader
  @Inject lateinit var textStatus: ArabicTextStatus

  // the count changes to load the same ayahs again
  private data class Request(val start: SuraAyah, val end: SuraAyah, val attempt: Int)

  private val request = MutableStateFlow<Request?>(null)
  private val states = MutableStateFlow<SimilarAyahsState>(SimilarAyahsState.Loading)

  object Provider : AyahActionFragmentProvider {
    override val order = SlidingPagerAdapter.SIMILAR_AYAHS_PAGE
    override val iconResId = LearningR.drawable.ic_similar_ayahs
    override fun newAyahActionFragment() = SimilarAyahsFragment()
  }

  override fun onAttach(context: Context) {
    super.onAttach(context)
    (activity as? PagerActivity)?.pagerActivityComponent?.inject(this)
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    lifecycleScope.launch {
      request.collectLatest { request ->
        if (request != null) states.value = loader.load(request.start, request.end)
      }
    }
    lifecycleScope.launch {
      textStatus.isReady.collect { isReady ->
        if (isReady && states.value == SimilarAyahsState.MissingText) refreshView()
      }
    }
  }

  override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
    ComposeView(requireContext()).apply {
      setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
      setContent {
        val state = states.collectAsStateWithLifecycle().value
        QuranTheme {
          SimilarAyahsContent(
            state = state,
            quranNaming = quranNaming,
            mushafTypeface = remember { typefaceProvider.typeface() },
            onGoTo = ::goTo,
            onSelect = { readingEventPresenter.onAyahSelection(AyahSelection.Ayah(it)) },
            onDownloadText = { downloader.download() }
          )
        }
      }
    }

  private fun goTo(span: AyahSpan) {
    val from = start ?: return
    (activity as? PagerActivity)?.goToSimilarAyah(from, span.start)
  }

  override fun onToggleDetailsPanel(isVisible: Boolean) {
    // the text may have been downloaded with another screen since
    if (isVisible && states.value == SimilarAyahsState.MissingText) refreshView()
  }

  override fun refreshView() {
    val start = start ?: return
    val end = end ?: return
    request.value = Request(start, end, attempt = (request.value?.attempt ?: 0) + 1)
  }
}
