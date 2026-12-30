package com.quran.data.model.highlight

import androidx.annotation.ColorRes

data class HighlightType(
  private val id: Long,
  @ColorRes val colorResId: Int,
  val mode: Mode,
  val isSingle: Boolean = false,
  val isTransitionAnimated: Boolean = false,
  @ColorRes val nightColorResId: Int = colorResId,
) : Comparable<HighlightType> {

  enum class Mode {
    UNDERLAY,   // Fills the bounds of the ayah with a color behind the page image, so the text reads on top of it
    HIGHLIGHT,  // Highlights the text of the ayah (rectangular overlay on the text)
    BACKGROUND, // Applies a background color to the entire line (full height/width, even ayahs that are centered like first 2 pages)
    UNDERLINE,  // Draw an underline below the text of the ayah
    DASHED_UNDERLINE, // An underline made of dashes, just under any other underline the ayah has
    WORD_BOX,   // A tinted box with an outline behind the word, joined up with the boxes of words beside it
    COLOR,      // Change the text color of the ayah/word (apply a color filter)
    HIDE        // Hide the ayah/word (i.e. won't be rendered)
  }

  override fun compareTo(other: HighlightType): Int {
    return id.compareTo(other.id)
  }
}
