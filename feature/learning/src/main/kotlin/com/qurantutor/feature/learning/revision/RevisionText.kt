package com.qurantutor.feature.learning.revision

import android.content.Context
import androidx.annotation.StringRes
import com.qurantutor.feature.learning.R
import com.qurantutor.learning.revision.Grade
import com.qurantutor.learning.revision.SessionPart
import java.text.NumberFormat

/** In the digits of the app's language. */
internal fun Context.number(number: Int): String =
  NumberFormat.getIntegerInstance(resources.configuration.locales[0]).format(number)

internal fun Context.ayahCount(count: Int): String =
  resources.getQuantityString(R.plurals.learning_ayah_count, count, number(count))

@get:StringRes
internal val SessionPart.label: Int
  get() = when (this) {
    SessionPart.WEAK -> R.string.learning_part_weak
    SessionPart.NEW -> R.string.learning_part_new
    SessionPart.RECENT -> R.string.learning_part_recent
    SessionPart.DUE -> R.string.learning_part_due
    SessionPart.NEVER_REVISED -> R.string.learning_part_never_revised
    SessionPart.MIXED_UP -> R.string.learning_part_mixed_up
  }

@get:StringRes
internal val Grade.label: Int
  get() = when (this) {
    Grade.CORRECT -> R.string.learning_grade_correct
    Grade.HESITATED -> R.string.learning_grade_hesitated
    Grade.WRONG -> R.string.learning_grade_wrong
  }
