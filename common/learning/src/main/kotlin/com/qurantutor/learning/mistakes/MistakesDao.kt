package com.qurantutor.learning.mistakes

import kotlinx.coroutines.flow.Flow

interface MistakesDao {
  /** The mistakes that haven't been cleared, newest first. */
  fun currentMistakes(): Flow<List<Mistake>>

  /** Every mistake, newest first, including the ones that have been cleared. */
  suspend fun history(): List<Mistake>

  /** Also puts back a mistake that was deleted. */
  suspend fun add(mistake: Mistake)

  /** For when the learner has it right. It's no longer current, but stays in their history. */
  suspend fun clear(id: String)

  suspend fun undoClear(id: String)

  /** For a mistake that was marked by accident. */
  suspend fun delete(id: String)
}
