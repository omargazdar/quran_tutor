package com.quran.labs.androidquran.extra.feature.linebyline.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.qurantutor.learning.reciting.LinePart

private const val Alpha = 0.08f
private const val InsetRatio = 3f / 358f
private const val HeightRatio = 0.4f

/** Faint bars where hidden ayahs are, so that their place on the page can still be seen. */
@Composable
fun Blanks(blanks: List<LinePart>, lineRatio: Float, color: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val width = this.size.width
    val lineHeight = width * lineRatio
    val lastLineIndex = 14f
    val lineHeightWithoutOverlap = (this.size.height - lineHeight) / lastLineIndex
    val inset = InsetRatio * width
    val height = lineHeightWithoutOverlap * HeightRatio

    blanks.forEach { blank ->
      val centerY = lineHeight / 2 + lineHeightWithoutOverlap * blank.line
      val barWidth = (blank.right - blank.left) * width - 2 * inset
      if (barWidth > 0) {
        drawRoundRect(
          color.copy(alpha = color.alpha * Alpha),
          Offset(blank.left * width + inset, centerY - height / 2),
          Size(barWidth, height),
          CornerRadius(height / 2)
        )
      }
    }
  }
}
