package com.qurantutor.feature.learning.revision

import android.content.Context
import androidx.annotation.StringRes
import com.qurantutor.feature.learning.R
import com.qurantutor.learning.revision.Grade
import java.text.NumberFormat

/** In the digits of the app's language. */
internal fun Context.number(number: Int): String =
  NumberFormat.getIntegerInstance(resources.configuration.locales[0]).format(number)

internal fun Context.ayahCount(count: Int): String =
  resources.getQuantityString(R.plurals.learning_ayah_count, count, number(count))

@get:StringRes
internal val Grade.label: Int
  get() = when (this) {
    Grade.CORRECT -> R.string.learning_grade_correct
    Grade.HESITATED -> R.string.learning_grade_hesitated
    Grade.WRONG -> R.string.learning_grade_wrong
  }
