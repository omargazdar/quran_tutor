package com.quran.labs.androidquran.presenter.quran.ayahtracker

import android.view.View
import com.quran.data.model.AyahGlyph
import com.quran.data.model.AyahWord
import com.quran.data.model.SuraAyah
import com.quran.data.model.highlight.HighlightInfo
import com.quran.data.model.highlight.HighlightType
import com.quran.data.model.selection.SelectionIndicator
import com.quran.labs.androidquran.ui.translation.AyahIndicators
import com.quran.mobile.translation.verse.QuranAyahInfo
import com.quran.page.common.data.AyahCoordinates
import com.quran.page.common.data.PageCoordinates
import com.qurantutor.learning.mistakes.Mistake
import com.qurantutor.learning.reciting.Hiding
import com.qurantutor.learning.similar.MarkedWords

open class AyahTrackerItem internal constructor(val page: Int) {
  open fun onSetPageBounds(pageCoordinates: PageCoordinates) {}
  open fun onSetAyahCoordinates(ayahCoordinates: AyahCoordinates) {}

  open fun onHighlight(page: Int, highlightInfo: HighlightInfo): Boolean {
    return onHighlightAyah(page, highlightInfo.sura, highlightInfo.ayah,
        highlightInfo.word, highlightInfo.highlightType, highlightInfo.scrollToAyah)
  }

  open fun onUnhighlight(page: Int, highlightInfo: HighlightInfo) {
    onUnHighlightAyah(page, highlightInfo.sura, highlightInfo.ayah,
        highlightInfo.word, highlightInfo.highlightType)
  }

  open fun onHighlightAyah(
    page: Int,
    sura: Int,
    ayah: Int,
    type: HighlightType,
    scrollToAyah: Boolean
  ): Boolean {
    return onHighlightAyah(page, sura, ayah, -1, type, scrollToAyah)
  }

  open fun onHighlightAyah(
    page: Int,
    sura: Int,
    ayah: Int,
    word: Int,
    type: HighlightType,
    scrollToAyah: Boolean
  ): Boolean {
    return false
  }

  open fun onHighlightAyat(page: Int, ayahKeys: Set<String>, type: HighlightType) {}
  open fun onUnHighlightAyah(page: Int, sura: Int, ayah: Int, type: HighlightType) {
    return onUnHighlightAyah(page, sura, ayah, -1, type)
  }
  open fun onUnHighlightAyah(page: Int, sura: Int, ayah: Int, word: Int, type: HighlightType) {}
  open fun onUnHighlightAyahType(type: HighlightType) {}
  /** The words of this page that differ from similar ayahs. */
  open fun onDifferingWords(words: Map<SuraAyah, MarkedWords>) {}
  /** The ayah of the marked word at this position, if there is one. */
  open fun getDifferingWordAyah(page: Int, x: Float, y: Float): SuraAyah? = null
  /** The current mistakes in the ayahs of this page. */
  open fun onMistakes(mistakes: List<Mistake>) {}
  /** What to hide while someone recites, or null to show everything. */
  open fun onHiding(hiding: Hiding?) {}
  open fun onAyahIndicators(indicators: Map<SuraAyah, AyahIndicators>) {}

  /** Scrolls to and highlights an ayah on this page, returning whether the page is loaded enough to show it. */
  open fun showJump(sura: Int, ayah: Int): Boolean = false
  open fun hideJump() {}

  open fun getToolBarPosition(page: Int, sura: Int, ayah: Int): SelectionIndicator = SelectionIndicator.None

  open fun getToolBarPosition(page: Int, word: AyahWord): SelectionIndicator =
      getToolBarPosition(page, word.ayah.sura, word.ayah.ayah)

  open fun getToolBarPosition(page: Int, glyph: AyahGlyph): SelectionIndicator =
      getToolBarPosition(page, glyph.ayah.sura, glyph.ayah.ayah)

  open fun getAyahForPosition(page: Int, x: Float, y: Float): SuraAyah? = null

  open fun getGlyphForPosition(page: Int, x: Float, y: Float): AyahGlyph? = null

  open fun getQuranAyahInfo(sura: Int, ayah: Int): QuranAyahInfo? = null

  open fun getAyahView(): View? = null
}
