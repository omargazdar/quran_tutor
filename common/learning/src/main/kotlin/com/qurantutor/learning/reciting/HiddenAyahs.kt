package com.qurantutor.learning.reciting

import com.quran.data.core.QuranInfo
import com.quran.data.di.ActivityScope
import com.quran.data.model.SuraAyah
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What's hidden while someone recites from memory. Every page starts hidden, and is shown ayah by ayah. */
data class Hiding(
  /** The pages on the screen, in the order they're read. */
  val pages: List<Int>,
  /** The last ayah shown on each page that has any. */
  val shownThrough: Map<Int, SuraAyah> = emptyMap(),
  /** The ayah to show next, or null if all of these pages are shown. */
  val next: SuraAyah? = null,
  /** How many words of [next] are shown already. */
  val nextWords: Int = 0
) {
  /** The ayah shown most recently on these pages. */
  val lastShown: SuraAyah? get() = pages.asReversed().firstNotNullOfOrNull { shownThrough[it] }

  fun isHidden(page: Int, ayah: SuraAyah): Boolean = shownThrough[page]?.let { ayah > it } ?: true
}

/** Hides the ayahs of the Quran page and shows them one at a time, for someone checking what they recite. */
@ActivityScope
class HiddenAyahs @Inject constructor(private val quranInfo: QuranInfo) {
  private val hidingFlow = MutableStateFlow<Hiding?>(null)
  private val wordCountsFlow = MutableStateFlow<Map<SuraAyah, Int>>(emptyMap())

  /** Null while nothing is being hidden. */
  val hiding: StateFlow<Hiding?> = hidingFlow.asStateFlow()

  /** How many words can be shown on their own, for the ayahs of the pages that know where their words are. */
  val wordCounts: StateFlow<Map<SuraAyah, Int>> = wordCountsFlow.asStateFlow()

  val isOn: Boolean get() = hiding.value != null

  fun start(pages: List<Int>, shownThrough: Map<Int, SuraAyah> = emptyMap()) {
    hidingFlow.value = hidingOf(pages, shownThrough)
  }

  fun stop() {
    hidingFlow.value = null
  }

  fun onPagesChanged(pages: List<Int>) = change { if (it.pages == pages) it else hidingOf(pages, it.shownThrough) }

  fun onWordCounts(counts: Map<SuraAyah, Int>) = wordCountsFlow.update { it + counts }

  /** Returns false if there was nothing left to show on these pages. */
  fun showNext(): Boolean {
    val hiding = hiding.value ?: return false
    val next = hiding.next ?: return false
    hidingFlow.value = hidingOf(hiding.pages, hiding.shownThrough + (pageOf(next, hiding) to next))
    return true
  }

  /** Shows one more word of the next ayah. */
  fun showNextWord() {
    val hiding = hiding.value ?: return
    val count = wordCounts.value[hiding.next] ?: return
    if (hiding.nextWords + 1 < count) {
      hidingFlow.value = hiding.copy(nextWords = hiding.nextWords + 1)
    } else {
      showNext()
    }
  }

  /** Hides what was shown last on these pages, whether that was some words or an ayah. */
  fun hideLast() = change { hiding ->
    val last = hiding.lastShown
    when {
      hiding.nextWords > 0 -> hiding.copy(nextWords = 0)
      last == null -> hiding
      else -> hidingOf(hiding.pages, hiding.shownThrough.showingUpTo(last, pageOf(last, hiding)))
    }
  }

  /** Makes [ayah], which is on one of these pages, the next one to show. */
  fun startFrom(ayah: SuraAyah) = change { hiding ->
    val page = pageOf(ayah, hiding)
    val earlier = hiding.pages.filter { it < page }.associateWith { lastOn(it) }
    val later = hiding.pages.filter { it > page }.toSet()
    hidingOf(hiding.pages, (hiding.shownThrough + earlier - later).showingUpTo(ayah, page))
  }

  private fun change(transform: (Hiding) -> Hiding) = hidingFlow.update { it?.let(transform) }

  private fun hidingOf(pages: List<Int>, shownThrough: Map<Int, SuraAyah>) =
    Hiding(pages, shownThrough, next = pages.firstNotNullOfOrNull { nextOn(it, shownThrough[it]) })

  private fun nextOn(page: Int, shown: SuraAyah?): SuraAyah? {
    val next = if (shown == null) firstOn(page) else shown.next(quranInfo)
    return next?.takeIf { it <= lastOn(page) }
  }

  /** Shows what comes before [ayah] on its page, and nothing from there on. */
  private fun Map<Int, SuraAyah>.showingUpTo(ayah: SuraAyah, page: Int): Map<Int, SuraAyah> {
    val previous = ayah.prev(quranInfo)?.takeIf { it >= firstOn(page) }
    return if (previous == null) this - page else this + (page to previous)
  }

  private fun pageOf(ayah: SuraAyah, hiding: Hiding): Int =
    hiding.pages.firstOrNull { ayah in firstOn(it)..lastOn(it) } ?: quranInfo.getPageFromSuraAyah(ayah.sura, ayah.ayah)

  private fun firstOn(page: Int): SuraAyah = quranInfo.getVerseRangeForPage(page).let { SuraAyah(it.startSura, it.startAyah) }

  private fun lastOn(page: Int): SuraAyah = quranInfo.getVerseRangeForPage(page).let { SuraAyah(it.endingSura, it.endingAyah) }
}
