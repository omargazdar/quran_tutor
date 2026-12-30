package com.quran.labs.androidquran.extra.feature.linebyline.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.quran.mobile.linebyline.data.dao.AyahHighlight
import com.qurantutor.learning.similar.joinNeighbors
import kotlinx.collections.immutable.ImmutableList

private const val FillAlpha = 0.15f
private const val CornerRatio = 0.15f
// how far apart words can be and still share a box, as a share of the page's width
private const val JoinRatio = 0.012f

/** The outline sets these apart from a highlighted ayah, and words beside each other share a box. */
@Composable
fun WordBoxes(words: ImmutableList<AyahHighlight>, lineRatio: Float, color: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val width = this.size.width
    val lineHeight = width * lineRatio
    val lastLineIndex = 14f
    val lineHeightWithoutOverlap = (this.size.height - lineHeight) / lastLineIndex
    val yStart = (lineHeight - lineHeightWithoutOverlap) / 2
    val outline = 1.dp.toPx()
    val radius = CornerRadius(lineHeightWithoutOverlap * CornerRatio)

    words.groupBy { it.lineId }.forEach { (lineId, lineWords) ->
      val top = yStart + lineHeightWithoutOverlap * lineId + outline
      joinNeighbors(lineWords.map { it.left..it.right }, JoinRatio).forEach { box ->
        val topLeft = Offset(box.start * width, top)
        val size = Size((box.endInclusive - box.start) * width, lineHeightWithoutOverlap - 2 * outline)
        drawRoundRect(color.copy(alpha = FillAlpha), topLeft, size, radius)
        drawRoundRect(color, topLeft, size, radius, style = Stroke(outline))
      }
    }
  }
}
