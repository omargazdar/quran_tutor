package com.quran.labs.test

import com.qurantutor.learning.mistakes.Mistake
import com.qurantutor.learning.mistakes.MistakesDao
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update

class FakeMistakesDao : MistakesDao {
  /** Newest first, including the cleared ones. */
  val mistakes = MutableStateFlow<List<Mistake>>(emptyList())
  val cleared = MutableStateFlow<Set<String>>(emptySet())
  var isStorageFull = false

  override fun currentMistakes() =
    combine(mistakes, cleared) { mistakes, cleared -> mistakes.filter { it.id !in cleared } }

  override suspend fun history() = mistakes.value

  override suspend fun add(mistake: Mistake) = write {
    mistakes.update { current -> (current + mistake).sortedByDescending { it.markedAt } }
  }

  override suspend fun clear(id: String) = write { cleared.update { it + id } }

  override suspend fun undoClear(id: String) = write { cleared.update { it - id } }

  override suspend fun delete(id: String) = write {
    mistakes.update { current -> current.filter { it.id != id } }
  }

  private fun write(block: () -> Unit) {
    check(!isStorageFull) { "Storage is full" }
    block()
  }
}
