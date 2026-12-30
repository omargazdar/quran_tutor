package com.qurantutor.learning.mistakes

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.quran.data.di.AppScope
import com.quran.data.model.SuraAyah
import com.qurantutor.learning.db.LearningDatabase
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.time.Clock
import kotlin.time.Instant
import com.qurantutor.learning.db.Mistake as MistakeRow

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class MistakesDaoImpl @Inject constructor(database: LearningDatabase) : MistakesDao {
  private val queries = database.mistakeQueries

  override fun currentMistakes(): Flow<List<Mistake>> =
    queries.current()
      .asFlow()
      .mapToList(Dispatchers.IO)
      .map { rows -> rows.mapNotNull { it.toMistake() } }
      .flowOn(Dispatchers.IO)

  override suspend fun history(): List<Mistake> = withContext(Dispatchers.IO) {
    queries.history().executeAsList().mapNotNull { it.toMistake() }
  }

  override suspend fun add(mistake: Mistake) = write {
    queries.add(
      id = mistake.id,
      sura = mistake.ayah.sura.toLong(),
      ayah = mistake.ayah.ayah.toLong(),
      word = mistake.word?.position?.toLong(),
      word_count = mistake.word?.wordsInAyah?.toLong(),
      kind = mistake.kind.storedName,
      jumped_to_sura = mistake.jumpedTo?.sura?.toLong(),
      jumped_to_ayah = mistake.jumpedTo?.ayah?.toLong(),
      marked_at = mistake.markedAt.toEpochMilliseconds()
    )
  }

  override suspend fun clear(id: String) = write {
    queries.setClearedAt(Clock.System.now().toEpochMilliseconds(), id)
  }

  override suspend fun undoClear(id: String) = write { queries.setClearedAt(null, id) }

  override suspend fun delete(id: String) = write { queries.deleteById(id) }

  private suspend fun write(block: () -> Unit) = withContext(Dispatchers.IO) { block() }
}

/** Null for a kind this version doesn't know. The row stays as it is. */
private fun MistakeRow.toMistake(): Mistake? {
  val kind = MistakeKind.entries.find { it.storedName == this.kind } ?: return null
  return Mistake(
    id = id,
    ayah = SuraAyah(sura.toInt(), ayah.toInt()),
    kind = kind,
    markedAt = Instant.fromEpochMilliseconds(marked_at),
    word = word?.let { position -> word_count?.let { MarkedWord(position.toInt(), it.toInt()) } },
    jumpedTo = jumped_to_sura?.let { sura -> jumped_to_ayah?.let { SuraAyah(sura.toInt(), it.toInt()) } }
  )
}
