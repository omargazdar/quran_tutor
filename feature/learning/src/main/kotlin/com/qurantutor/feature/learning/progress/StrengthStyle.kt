package com.qurantutor.feature.learning.progress

import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.qurantutor.feature.learning.R
import com.qurantutor.learning.progress.Strength

/** [content] is for a number on top of [fill]. */
internal data class StrengthColors(val fill: Color, val content: Color)

/** Red, amber and blue rather than green, which many people can't tell from red. Null is for nothing memorized. */
@Composable
internal fun Strength?.colors(): StrengthColors {
  val isDark = isSystemInDarkTheme()
  return when (this) {
    Strength.WEAK -> StrengthColors(if (isDark) Color(0xFFD03F3F) else Color(0xFFC8372D), Color.White)
    Strength.FAIR -> StrengthColors(if (isDark) Color(0xFFC9A032) else Color(0xFFE0A030), DarkInk)
    Strength.STRONG ->
      if (isDark) StrengthColors(Color(0xFF3F88CC), DarkInk) else StrengthColors(Color(0xFF2473B5), Color.White)
    Strength.NOT_REVISED ->
      if (isDark) StrengthColors(Color(0xFF6B7678), Color.White) else StrengthColors(Color(0xFFB3BEC0), DarkInk)
    null -> StrengthColors(
      MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
      MaterialTheme.colorScheme.onSurfaceVariant
    )
  }
}

private val DarkInk = Color(0xFF101819)

@get:StringRes
internal val Strength?.label: Int
  get() = when (this) {
    Strength.WEAK -> R.string.learning_strength_weak
    Strength.FAIR -> R.string.learning_strength_fair
    Strength.STRONG -> R.string.learning_strength_strong
    Strength.NOT_REVISED -> R.string.learning_strength_not_revised
    null -> R.string.learning_strength_none
  }
