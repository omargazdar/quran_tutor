package com.qurantutor.learning.text

import kotlinx.coroutines.flow.Flow

/** Whether the Arabic text on the phone is exactly the text that the app was made with. */
fun interface ArabicTextCheck {
  /** False if the text isn't there. The first call after the text changes reads all of it, so stay off the main thread. */
  fun isIntact(): Boolean
}

interface ArabicTextStatus {
  /** Whether there is intact text to show. It changes to true when a download finishes. */
  val isReady: Flow<Boolean>
}
