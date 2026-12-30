package com.quran.labs.androidquran.view

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Region
import android.os.Build
import android.widget.ImageView
import com.quran.data.model.AyahGlyph.WordGlyph
import com.quran.data.model.SuraAyah
import com.quran.page.common.data.AyahBounds
import com.quran.page.common.data.coordinates.PageGlyphsCoords
import com.qurantutor.learning.reciting.Hiding
import com.qurantutor.learning.reciting.LinePart
import com.qurantutor.learning.reciting.linesToHide

/** The parts of a page's image to leave out while ayahs are hidden, and the [blanks] to put there instead. */
class HiddenArea(val hidden: List<RectF>, val blanks: List<RectF>) {
  private val scaledRect = RectF()

  /** Keeps the page's image from being drawn over the hidden parts. */
  fun clip(canvas: Canvas, image: ImageView) = hidden.forEach {
    val rect = scale(it, image)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      canvas.clipOutRect(rect)
    } else {
      @Suppress("DEPRECATION")
      canvas.clipRect(rect, Region.Op.DIFFERENCE)
    }
  }

  fun drawBlanks(canvas: Canvas, image: ImageView, paint: Paint) = blanks.forEach {
    val rect = scale(it, image)
    canvas.drawRoundRect(rect, rect.height() / 2, rect.height() / 2, paint)
  }

  private fun scale(rect: RectF, image: ImageView): RectF {
    image.imageMatrix.mapRect(scaledRect, rect)
    scaledRect.offset(image.paddingLeft.toFloat(), image.paddingTop.toFloat())
    return scaledRect
  }

  companion object {
    // these are all in heights of the line
    private const val OVERHANG = 0.12f
    // there's nothing above the first line of a page to keep clear of
    private const val OVERHANG_AT_TOP = 0.5f
    private const val BLANK_MARGIN = 0.3f
    private const val BLANK_INSET = 0.1f
    // clear of any page
    private const val BEYOND_PAGE = 100_000f

    /** [ayahs] has the bounds of each ayah on each of its lines, with the whole height of the line. */
    fun of(
      page: Int,
      hiding: Hiding,
      ayahs: Map<String, List<AyahBounds>>,
      glyphs: PageGlyphsCoords?
    ): HiddenArea {
      val lines = ayahs.values.flatten().groupBy({ it.line }, { it.bounds })
        .mapValues { (_, bounds) -> bounds.minOf { it.top } to bounds.maxOf { it.bottom } }
      val ayahParts = ayahs.flatMap { (key, bounds) ->
        val (sura, ayah) = key.split(":").map { it.toInt() }
        bounds.map { LinePart(SuraAyah(sura, ayah), it.line, it.bounds.left, it.bounds.right) }
      }
      val words = glyphs?.glyphsByAyah?.get(hiding.next).orEmpty()
        .filter { it.glyph is WordGlyph }
        .map { LinePart(it.glyph.ayah, it.line, it.bounds.left, it.bounds.right) }

      val toHide = hiding.linesToHide(page, ayahParts, words)
      return HiddenArea(
        hidden = toHide.hiddenUpTo.map { (line, end) ->
          val (top, bottom) = lines.getValue(line)
          val height = bottom - top
          RectF(
            -BEYOND_PAGE,
            // halfway to the line above, or a little past the letters where it isn't one of ayahs
            lines[line - 1]?.let { (it.second + top) / 2 } ?: (top - height * if (line == 1) OVERHANG_AT_TOP else OVERHANG),
            minOf(end, BEYOND_PAGE),
            // whatever comes after something hidden is hidden too, so this can go right up to it
            lines[line + 1]?.let { maxOf(bottom, it.first) } ?: (bottom + height * OVERHANG)
          )
        },
        blanks = toHide.blanks.mapNotNull { part ->
          val (top, bottom) = lines.getValue(part.line)
          val height = bottom - top
          RectF(part.left, top, part.right, bottom)
            .apply { inset(height * BLANK_INSET, height * BLANK_MARGIN) }
            .takeIf { it.width() > 0 }
        }
      )
    }
  }
}
