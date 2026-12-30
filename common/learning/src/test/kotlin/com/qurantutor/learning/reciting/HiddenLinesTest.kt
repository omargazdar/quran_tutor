package com.qurantutor.learning.reciting

import com.google.common.truth.Truth.assertThat
import com.quran.data.model.SuraAyah
import org.junit.Test

class HiddenLinesTest {
  private val first = SuraAyah(2, 6)
  private val second = SuraAyah(2, 7)

  // the first ayah ends on the second line, where the second one starts
  private val ayahs = listOf(
    LinePart(first, 0, 0f, 1f),
    LinePart(first, 1, 0.6f, 1f),
    LinePart(second, 1, 0f, 0.6f),
    LinePart(second, 2, 0f, 1f)
  )
  private val words = listOf(
    LinePart(first, 0, 0.5f, 0.9f),
    LinePart(first, 0, 0.1f, 0.4f),
    LinePart(first, 1, 0.7f, 0.9f)
  )

  @Test
  fun `everything is hidden to begin with`() {
    val lines = Hiding(listOf(3), next = first).linesToHide(3, ayahs, words)
    assertThat(lines.hiddenUpTo).containsExactly(0, INFINITY, 1, INFINITY, 2, INFINITY)
    assertThat(lines.blanks).containsExactlyElementsIn(ayahs)
  }

  @Test
  fun `an ayah is shown up to where the next one starts`() {
    val lines = Hiding(listOf(3), mapOf(3 to first), second).linesToHide(3, ayahs, words)
    assertThat(lines.hiddenUpTo).containsExactly(1, 0.6f, 2, INFINITY)
    assertThat(lines.blanks).containsExactly(ayahs[2], ayahs[3])
  }

  @Test
  fun `a word is shown up to halfway to the next one`() {
    val lines = Hiding(listOf(3), next = first, nextWords = 1).linesToHide(3, ayahs, words)
    assertThat(lines.hiddenUpTo.getValue(0)).isWithin(0.001f).of(0.45f)
    assertThat(lines.hiddenUpTo.getValue(1)).isEqualTo(INFINITY)
  }

  @Test
  fun `the last word of a line shows the rest of that line`() {
    val lines = Hiding(listOf(3), next = first, nextWords = 2).linesToHide(3, ayahs, words)
    assertThat(lines.hiddenUpTo).containsExactly(1, INFINITY, 2, INFINITY)
  }

  @Test
  fun `another page is hidden whatever is shown on this one`() {
    val lines = Hiding(listOf(2), mapOf(2 to SuraAyah(2, 5))).linesToHide(3, ayahs, words)
    assertThat(lines.hiddenUpTo).hasSize(3)
  }

  private companion object {
    const val INFINITY = Float.POSITIVE_INFINITY
  }
}
