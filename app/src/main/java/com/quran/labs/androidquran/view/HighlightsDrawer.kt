package com.quran.labs.androidquran.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Region
import android.os.Build
import android.util.TypedValue
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.ImageView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.quran.data.model.highlight.HighlightType
import com.quran.data.model.highlight.HighlightType.Mode.BACKGROUND
import com.quran.data.model.highlight.HighlightType.Mode.COLOR
import com.quran.data.model.highlight.HighlightType.Mode.DASHED_UNDERLINE
import com.quran.data.model.highlight.HighlightType.Mode.HIDE
import com.quran.data.model.highlight.HighlightType.Mode.HIGHLIGHT
import com.quran.data.model.highlight.HighlightType.Mode.UNDERLAY
import com.quran.data.model.highlight.HighlightType.Mode.UNDERLINE
import com.quran.data.model.highlight.HighlightType.Mode.WORD_BOX
import com.quran.labs.androidquran.ui.helpers.AyahHighlight
import com.quran.labs.androidquran.ui.helpers.AyahHighlight.TransitionAyahHighlight
import com.quran.page.common.data.AyahBounds
import com.quran.page.common.data.AyahCoordinates
import com.quran.page.common.data.PageCoordinates
import com.quran.page.common.data.coordinates.PageGlyphsCoords
import com.quran.page.common.draw.ImageDrawHelper
import com.qurantutor.learning.similar.joinNeighbors
import java.util.SortedMap

class HighlightsDrawer(
  private val ayahCoordinates: () -> AyahCoordinates?,
  private val highlightCoordinates: () -> Map<AyahHighlight, List<AyahBounds>>?,
  private val currentHighlights: () -> SortedMap<HighlightType, Set<AyahHighlight>>?,
  private val superOnDraw: (Canvas) -> Unit,
  private val isNightMode: () -> Boolean = { false },
  private vararg val highlightTypesFilter: HighlightType.Mode = HighlightType.Mode.entries.toTypedArray(),
) : ImageDrawHelper {

  // cached objects for onDraw
  private val scaledRect = RectF()
  private val alreadyHighlighted = mutableMapOf<HighlightType.Mode, MutableSet<AyahHighlight>>()

  // Singleton object so we can share the cache across all pages
  private object PaintCache {
    private val cache =
      mutableMapOf<Triple<HighlightType.Mode, /* @ColorRes */ Int, Boolean>, Paint>()

    fun getPaintForHighlightType(
      context: Context,
      type: HighlightType,
      isNightMode: Boolean
    ): Paint {
      val colorResId = if (isNightMode) type.nightColorResId else type.colorResId
      return cache.getOrPut(Triple(type.mode, colorResId, isNightMode)) {
        Paint().apply {
          val color = ContextCompat.getColor(context, colorResId)
          when (type.mode) {
            COLOR -> this.colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_ATOP)
            UNDERLAY -> this.color = if (isNightMode) {
              ColorUtils.setAlphaComponent(color, NIGHT_UNDERLAY_ALPHA)
            } else {
              color
            }
            else -> this.color = color
          }
        }
      }
    }
  }

  private fun alreadyHighlightedContains(
    highlightType: HighlightType,
    highlight: AyahHighlight
  ): Boolean {
    val alreadyHighlighted = alreadyHighlighted.getOrElse(highlightType.mode) { emptySet() }
    if (highlight in alreadyHighlighted) {
      return true
    }
    if (highlight.isTransition()) {
      val transitionHighlight = highlight as TransitionAyahHighlight
      // if x -> y, either x or y is already highlighted, then we don't show the highlight
      return transitionHighlight.source in alreadyHighlighted
          || transitionHighlight.destination in alreadyHighlighted
    }
    return false
  }

  override fun draw(pageCoordinates: PageCoordinates, canvas: Canvas, image: ImageView) {
    val highlightCoordinates = highlightCoordinates() ?: return
    val glyphsCoords = ayahCoordinates()?.glyphCoordinates
    val ayahLineCoords = ayahCoordinates()?.ayahLineCoordinates
    val underlineRaiseRatio = ayahCoordinates()?.underlineRaiseRatio ?: 0f
    val currentHighlights = currentHighlights() ?: return

    alreadyHighlighted.clear()

    val filteredHighlights = currentHighlights.filterKeys { it.mode in highlightTypesFilter }

    for ((highlightType, highlights) in filteredHighlights) {
      val paint = PaintCache.getPaintForHighlightType(image.context, highlightType, isNightMode())

      if (highlightType.mode == WORD_BOX) {
        glyphsCoords?.let { drawWordBoxes(canvas, image, it, highlights, paint) }
        continue
      }

      for (highlight in highlights) {
        if (alreadyHighlightedContains(highlightType, highlight)) continue

        val isUnderline = highlightType.mode == UNDERLINE || highlightType.mode == DASHED_UNDERLINE
        val rangesToDraw = glyphsCoords?.takeIf { !highlightType.isTransitionAnimated }
          ?.getBounds(highlight.key, !isUnderline, highlightType.mode == BACKGROUND)
          ?: ayahLineCoords?.get(highlight.key)?.takeIf { isUnderline }?.map { it.bounds }
          ?: highlightCoordinates[highlight]?.map { it.bounds }

        if (rangesToDraw != null && rangesToDraw.isNotEmpty()) {
          for (bounds in rangesToDraw) {
            if (isUnderline) {
              val underlineThickness = TypedValue.applyDimension(
                COMPLEX_UNIT_DIP, UNDERLINE_THICKNESS_DIPS, image.resources.displayMetrics)
              bounds.top = bounds.bottom - bounds.height() * underlineRaiseRatio
              if (highlightType.mode == DASHED_UNDERLINE && hasSolidUnderline(highlight)) {
                bounds.top += underlineThickness * DASHES_OFFSET
              }
              bounds.bottom = bounds.top + underlineThickness
            }

            image.imageMatrix.mapRect(scaledRect, bounds)
            scaledRect.offset(image.paddingLeft.toFloat(), image.paddingTop.toFloat())

            when (highlightType.mode) {
              HIDE -> {
                // Clip out the bounds to be hidden so they don't get drawn
                clipOutRect(canvas, scaledRect)
              }

              COLOR -> {
                // 1. save previously applied clips, and clip to just the bounds we want to colorize
                canvas.save()
                canvas.clipRect(scaledRect)
                // 2. save previously applied color filter, and draw this clipped part with the color we want
                val appliedFilter = image.colorFilter
                image.colorFilter = paint.colorFilter
                superOnDraw(canvas)
                // 3. restore sate (previously applied color filter + previous canvas clips)
                image.colorFilter = appliedFilter
                canvas.restore()
                // 4. clip out the bounds we just colorized so it doesn't get drawn again
                clipOutRect(canvas, scaledRect)
              }

              UNDERLAY, HIGHLIGHT, BACKGROUND, UNDERLINE -> {
                // Draw a rectangle with the specified paint
                canvas.drawRect(scaledRect, paint)
              }

              DASHED_UNDERLINE -> drawDashes(canvas, scaledRect, paint)

              WORD_BOX -> Unit // drawn together above
            }
          }

          alreadyHighlighted.getOrPut(highlightType.mode, { mutableSetOf() }).add(highlight)
        }
      }
    }
  }

  /** Solid underlines sort before dashed ones, so they've been drawn by then. */
  private fun hasSolidUnderline(highlight: AyahHighlight): Boolean {
    val ayahKey = highlight.key.split(":").take(2).joinToString(":")
    return alreadyHighlighted[UNDERLINE].orEmpty().any { it.key == ayahKey }
  }

  private fun drawDashes(canvas: Canvas, line: RectF, paint: Paint) {
    val dash = line.height() * DASH_LENGTH
    val step = dash + line.height() * DASH_GAP
    if (step <= 0) return
    // from the right, where the words start
    var right = line.right
    while (right > line.left) {
      canvas.drawRect(maxOf(line.left, right - dash), line.top, right, line.bottom, paint)
      right -= step
    }
  }

  /** Words beside each other share a box. */
  private fun drawWordBoxes(
    canvas: Canvas,
    image: ImageView,
    glyphs: PageGlyphsCoords,
    words: Set<AyahHighlight>,
    paint: Paint
  ) {
    val outlineWidth = TypedValue.applyDimension(
      COMPLEX_UNIT_DIP, BOX_OUTLINE_DIPS, image.resources.displayMetrics)
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = ColorUtils.setAlphaComponent(paint.color, BOX_FILL_ALPHA)
    }
    val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = paint.color
      style = Paint.Style.STROKE
      strokeWidth = outlineWidth
    }
    words.flatMap { glyphs.getBounds(it.key, expandVertically = false, expandHorizontally = false).orEmpty() }
      // every word of a line has the line's own top and bottom
      .groupBy { it.top to it.bottom }
      .forEach { (line, bounds) ->
        val (top, bottom) = line
        val gap = (bottom - top) * BOX_JOIN_RATIO
        joinNeighbors(bounds.map { it.left..it.right }, gap).forEach { box ->
          image.imageMatrix.mapRect(scaledRect, RectF(box.start, top, box.endInclusive, bottom))
          scaledRect.offset(image.paddingLeft.toFloat(), image.paddingTop.toFloat())
          // keeps the outline inside, clear of the lines above and below
          scaledRect.inset(outlineWidth / 2, outlineWidth / 2)
          val radius = scaledRect.height() * BOX_CORNER_RATIO
          canvas.drawRoundRect(scaledRect, radius, radius, fill)
          canvas.drawRoundRect(scaledRect, radius, radius, outline)
        }
      }
  }

  private fun clipOutRect(canvas: Canvas, rect: RectF) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      canvas.clipOutRect(rect)
    } else {
      canvas.clipRect(rect, Region.Op.DIFFERENCE)
    }
  }

  companion object {
    private const val UNDERLINE_THICKNESS_DIPS = 3f // dp
    // these are all in thicknesses of the line
    private const val DASHES_OFFSET = 1.5f
    private const val DASH_LENGTH = 3f
    private const val DASH_GAP = 2f
    private const val NIGHT_UNDERLAY_ALPHA = 0x66
    private const val BOX_OUTLINE_DIPS = 1f
    private const val BOX_FILL_ALPHA = 0x26
    // these are in heights of the line
    private const val BOX_JOIN_RATIO = 0.15f
    private const val BOX_CORNER_RATIO = 0.15f
  }
}
