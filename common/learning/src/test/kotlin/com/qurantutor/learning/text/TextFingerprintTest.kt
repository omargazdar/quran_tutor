package com.qurantutor.learning.text

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TextFingerprintTest {
  // letters rather than ayahs, so no Quran text is typed by hand
  private val rows = listOf(Triple(1, 1, "\u0628\u0650"), Triple(1, 2, "two"))

  @Test
  fun `the fingerprint is the SHA-256 of a line for each ayah`() {
    // worked out separately with Python's hashlib
    assertThat(fingerprint(rows)).isEqualTo("be00200854efa1174d0ebc13ac8a3bef221edca642ff6efdea8a2fed7dfc4d81")
  }

  @Test
  fun `a changed vowel, a missing ayah or another order is noticed`() {
    val expected = fingerprint(rows)
    assertThat(fingerprint(listOf(rows[0].copy(third = "\u0628\u064E"), rows[1]))).isNotEqualTo(expected)
    assertThat(fingerprint(rows.take(1))).isNotEqualTo(expected)
    assertThat(fingerprint(rows.reversed())).isNotEqualTo(expected)
  }

  private fun fingerprint(rows: List<Triple<Int, Int, String>>): String =
    TextFingerprint().apply { rows.forEach { (sura, ayah, text) -> add(sura, ayah, text) } }.value()
}
