package com.quran.labs.androidquran.extra.feature.linebyline.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color

private const val InsetRatio = 1f / 358f
// just under where a reading bookmark's underline goes
private const val BottomOffsetRatio = 1f / 358f
private const val ThicknessRatio = 2f / 358f
private const val DashRatio = 6f / 358f
private const val GapRatio = 4f / 358f

/** Dashed, so that it can't be taken for the red reading bookmark. */
@Composable
fun MistakeUnderline(lineId: Int, left: Float, right: Float, lineRatio: Float, color: Color) {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val width = this.size.width
    val lineHeight = width * lineRatio
    val lastLineIndex = 14f
    val lineHeightWithoutOverlap = (this.size.height - lineHeight) / lastLineIndex
    val yStart = (lineHeight - lineHeightWithoutOverlap) / 2
    val y = yStart + lineHeightWithoutOverlap * (lineId + 1) - BottomOffsetRatio * width

    val start = (left + InsetRatio) * width
    // from the right, where the words start
    var dashEnd = (right - InsetRatio) * width
    while (width > 0 && dashEnd > start) {
      val dashStart = maxOf(start, dashEnd - DashRatio * width)
      drawRect(color, Offset(dashStart, y), Size(dashEnd - dashStart, ThicknessRatio * width))
      dashEnd -= (DashRatio + GapRatio) * width
    }
  }
}
