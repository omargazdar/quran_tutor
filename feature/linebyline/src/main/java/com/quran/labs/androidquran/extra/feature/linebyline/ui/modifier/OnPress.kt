package com.quran.labs.androidquran.extra.feature.linebyline.ui.modifier

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/** Only notes where a press starts, so that clicks and long presses still work. A parent hears of it first. */
fun Modifier.onPress(onPressed: (Offset) -> Unit): Modifier = pointerInput(onPressed) {
  awaitEachGesture {
    onPressed(awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position)
  }
}
