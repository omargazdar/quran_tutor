package com.qurantutor.learning.text

import java.security.MessageDigest

/** Sums up a whole text, so that a change to any letter, mark or ayah number gives a different [value]. */
class TextFingerprint {
  private val digest = MessageDigest.getInstance("SHA-256")

  var ayahs = 0
    private set

  /** Add every ayah once, in the order of the Quran. */
  fun add(sura: Int, ayah: Int, text: String) {
    digest.update("$sura|$ayah|$text\n".toByteArray())
    ayahs++
  }

  /** Call it once, after the last ayah. */
  fun value(): String = digest.digest().joinToString("") { "%02x".format(it) }
}

const val AYAHS_IN_QURAN = 6236
