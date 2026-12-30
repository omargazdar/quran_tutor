package com.quran.labs.androidquran.presenter.quran.ayahtracker

import android.view.View
import com.quran.data.core.QuranInfo
import com.quran.data.model.AyahGlyph
import com.quran.data.model.AyahWord
import com.quran.data.model.SuraAyah
import com.quran.data.model.highlight.HighlightType
import com.quran.data.model.selection.SelectionIndicator
import com.quran.labs.androidquran.data.QuranDisplayData
import com.quran.labs.androidquran.ui.helpers.HighlightTypes
import com.quran.labs.androidquran.ui.helpers.QuranDisplayHelper
import com.quran.labs.androidquran.ui.util.ImageAyahUtils
import com.quran.labs.androidquran.util.QuranUtils
import com.quran.labs.androidquran.view.HiddenArea
import com.quran.labs.androidquran.view.HighlightingImageView
import com.quran.page.common.data.AyahBounds
import com.quran.page.common.data.AyahCoordinates
import com.quran.page.common.data.PageCoordinates
import com.quran.page.common.data.coordinates.PageGlyphsCoords
import com.quran.page.common.draw.ImageDrawHelper
import com.qurantutor.learning.mistakes.Mistake
import com.qurantutor.learning.mistakes.wordsToMark
import com.qurantutor.learning.reciting.Hiding
import com.qurantutor.learning.similar.MarkedWords

open class AyahImageTrackerItem @JvmOverloads constructor(
  page: Int,
  private val quranInfo: QuranInfo?,
  private val quranDisplayData: QuranDisplayData,
  private val isPageOnRightSide: Boolean = false,
  private val imageDrawHelpers: Set<ImageDrawHelper>,
  val ayahView: HighlightingImageView
) : AyahTrackerItem(page) {
  @JvmField var coordinates: Map<String, List<AyahBounds>>? = null
  private var lineCoordinates: Map<String, List<AyahBounds>> = emptyMap()
  @JvmField var pageGlyphsCoords: PageGlyphsCoords? = null
  private var mistakes: List<Mistake> = emptyList()
  private var differingWords: Map<SuraAyah, MarkedWords> = emptyMap()
  private var hiding: Hiding? = null

  override fun onSetPageBounds(pageCoordinates: PageCoordinates) {
    if (this.page == pageCoordinates.page) {
      // this is only called if overlayText is set
      val pageBounds = pageCoordinates.pageBounds
      if (!pageBounds.isEmpty) {
        ayahView.setPageBounds(pageBounds)
        val context = ayahView.context
        val suraText = quranDisplayData.getSuraNameFromPage(context, page, true)
        val juzText = quranDisplayData.getJuzDisplayStringForPage(context, page)
        val pageText = QuranUtils.getLocalizedNumber(page)
        val rub3Text = QuranDisplayHelper.displayRub3(context, quranInfo, page)
        val manzilText = quranDisplayData.getManzilForPage(context, page)
        ayahView.setOverlayText(suraText, juzText, pageText, rub3Text, manzilText)
      }
      ayahView.setPageData(pageCoordinates, imageDrawHelpers)
    }
  }

  override fun onSetAyahCoordinates(ayahCoordinates: AyahCoordinates) {
    if (this.page == ayahCoordinates.page) {
      val coordinates = ayahCoordinates.ayahCoordinates
      this.coordinates = coordinates
      this.lineCoordinates = ayahCoordinates.ayahLineCoordinates
      this.pageGlyphsCoords = ayahCoordinates.glyphCoordinates
      if (coordinates.isNotEmpty()) {
        ayahView.setAyahData(ayahCoordinates)
        ayahView.invalidate()
      }
      hideAyahs()
      underlineMistakes()
      boxDifferingWords()
    }
  }

  override fun onHiding(hiding: Hiding?) {
    if (hiding == this.hiding) return
    this.hiding = hiding
    hideAyahs()
    underlineMistakes()
    boxDifferingWords()
    hiding?.shownThrough?.get(page)?.let { scrollTo(it.sura, it.ayah) }
  }

  /** For a page that's taller than the screen. */
  protected open fun scrollTo(sura: Int, ayah: Int) {}

  private fun hideAyahs() {
    val hiding = hiding
    val area =
      if (hiding == null || lineCoordinates.isEmpty()) null
      else HiddenArea.of(page, hiding, lineCoordinates, pageGlyphsCoords)
    ayahView.setHiding(hiding != null, area)
  }

  /** Marks on a hidden ayah would say something about it. */
  private fun isHidden(ayah: SuraAyah): Boolean = hiding?.isHidden(page, ayah) == true

  /** Empty if the page has no word positions. */
  fun wordCounts(): Map<SuraAyah, Int> =
    pageGlyphsCoords?.glyphsByAyah.orEmpty().keys.associateWith { wordCountOnPage(it) }.filterValues { it > 0 }

  override fun onDifferingWords(words: Map<SuraAyah, MarkedWords>) {
    differingWords = words
    boxDifferingWords()
  }

  private fun boxDifferingWords() {
    ayahView.unHighlight(HighlightTypes.DIFFERING_WORD)
    val keys = differingWords.keys.flatMapTo(mutableSetOf()) { ayah ->
      wordsToBox(ayah).map { "${ayah.sura}:${ayah.ayah}:$it" }
    }
    if (keys.isNotEmpty()) onHighlightAyat(page, keys, HighlightTypes.DIFFERING_WORD)
  }

  /** Empty if the page has no word positions or counts the words differently. */
  private fun wordsToBox(ayah: SuraAyah): Set<Int> =
    differingWords[ayah]?.takeIf { it.wordCount == wordCountOnPage(ayah) && !isHidden(ayah) }?.positions.orEmpty()

  private fun wordCountOnPage(ayah: SuraAyah): Int =
    pageGlyphsCoords?.glyphsByAyah?.get(ayah).orEmpty().count { it.glyph is AyahGlyph.WordGlyph }

  override fun getDifferingWordAyah(page: Int, x: Float, y: Float): SuraAyah? {
    val word = getGlyphForPosition(page, x, y) as? AyahGlyph.WordGlyph
    return word?.takeIf { it.wordPosition in wordsToBox(it.ayah) }?.ayah
  }

  override fun onMistakes(mistakes: List<Mistake>) {
    this.mistakes = mistakes
    underlineMistakes()
  }

  private fun underlineMistakes() {
    ayahView.unHighlight(HighlightTypes.MISTAKE)
    val keys = mistakes.filterNot { isHidden(it.ayah) }.groupBy { it.ayah }.flatMapTo(mutableSetOf()) { (ayah, mistakes) ->
      val ayahKey = "${ayah.sura}:${ayah.ayah}"
      wordsToMark(mistakes, wordCountOnPage(ayah))?.map { "$ayahKey:$it" } ?: listOf(ayahKey)
    }
    if (keys.isNotEmpty()) onHighlightAyat(page, keys, HighlightTypes.MISTAKE)
  }

  override fun onHighlightAyah(
    page: Int,
    sura: Int,
    ayah: Int,
    word: Int,
    type: HighlightType,
    scrollToAyah: Boolean
  ): Boolean {
    if (this.page == page && coordinates != null) {
      ayahView.highlightAyah(sura, ayah, word, type)
      ayahView.invalidate()
      return true
    } else if (coordinates != null) {
      ayahView.unHighlight(type)
    }
    return false
  }

  override fun onHighlightAyat(page: Int, ayahKeys: Set<String>, type: HighlightType) {
    if (this.page == page) {
      ayahView.highlightAyat(ayahKeys, type)
      ayahView.invalidate()
    }
  }

  override fun onUnHighlightAyah(page: Int, sura: Int, ayah: Int, type: HighlightType) {
    if (this.page == page) {
      ayahView.unHighlight(sura, ayah, type)
    }
  }

  override fun onUnHighlightAyah(page: Int, sura: Int, ayah: Int, word: Int, type: HighlightType) {
    if (this.page == page) {
      ayahView.unHighlight(sura, ayah, word, type)
    }
  }

  override fun onUnHighlightAyahType(type: HighlightType) {
    ayahView.unHighlight(type)
  }

  override fun showJump(sura: Int, ayah: Int): Boolean {
    val hasCoordinates = onHighlightAyah(page, sura, ayah, -1, HighlightTypes.JUMP, true)
    return hasCoordinates && ayahView.drawable != null
  }

  override fun hideJump() {
    ayahView.unHighlight(HighlightTypes.JUMP)
  }

  override fun getToolBarPosition(page: Int, sura: Int, ayah: Int): SelectionIndicator {
    if (this.page == page) {
      val coordinates = coordinates
      val bounds = if (coordinates == null) null else coordinates["$sura:$ayah"]
      return getToolBarPosition(page, bounds)
    }
    return SelectionIndicator.None
  }

  override fun getToolBarPosition(page: Int, word: AyahWord): SelectionIndicator {
    if (this.page == page) {
      val bounds = pageGlyphsCoords?.getBoundsForWord(word)?.map { AyahBounds(-1, -1, it) }
      return getToolBarPosition(page, bounds)
    }
    return SelectionIndicator.None
  }

  override fun getToolBarPosition(page: Int, glyph: AyahGlyph): SelectionIndicator {
    if (this.page == page) {
      val bounds = pageGlyphsCoords?.getBoundsForGlyph(glyph)?.map { AyahBounds(-1, -1, it) }
      return getToolBarPosition(page, bounds)
    }
    return SelectionIndicator.None
  }

  private fun getToolBarPosition(page: Int, bounds: List<AyahBounds>?): SelectionIndicator {
    if (this.page == page) {
      val screenWidth = ayahView.width
      if (bounds != null && screenWidth > 0) {
        val yPadding = ayahView.paddingTop
        val xPadding = if (isPageOnRightSide) ayahView.width else 0
        return ImageAyahUtils.getToolBarPosition(bounds, ayahView.imageMatrix, xPadding, yPadding)
      }
    }
    return SelectionIndicator.None
  }

  override fun getAyahForPosition(page: Int, x: Float, y: Float): SuraAyah? {
    return if (this.page == page) ImageAyahUtils.getAyahFromCoordinates(
      coordinates,
      ayahView,
      x,
      y
    ) else null
  }

  override fun getGlyphForPosition(page: Int, x: Float, y: Float): AyahGlyph? {
    return if (this.page == page) {
      // Convert screen x,y coordinates -> page x,y coordinates
      val (pgX, pgY) = ImageAyahUtils.getPageXY(x, y, ayahView) ?: return null
      // Return the glyph at that page x,y coordinates
      pageGlyphsCoords?.getGlyphAtPoint(pgX, pgY)
    } else null
  }

  override fun getAyahView(): View {
    return ayahView
  }
}
