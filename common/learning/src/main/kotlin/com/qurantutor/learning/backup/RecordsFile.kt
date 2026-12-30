package com.qurantutor.learning.backup

import com.quran.data.core.QuranInfo
import com.qurantutor.learning.db.LearningDatabase
import com.qurantutor.learning.revision.SURA_COUNT
import com.qurantutor.learning.revision.adding
import com.qurantutor.learning.revision.replaceRanges
import com.qurantutor.learning.revision.toRange
import com.qurantutor.learning.similar.AyahSpan
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Buffer
import java.io.IOException
import kotlin.time.Instant

/** The file isn't one of ours, or part of it is damaged. */
class NotRecordsException : Exception()

/** The file was saved by a later version of the app, which may keep things this one doesn't know about. */
class NewerRecordsException : Exception()

/**
 * Everything the learner has recorded, as a JSON file. It holds ayah numbers and never Quran text.
 * See database/README.md before changing what's in it, as learners keep files from old versions.
 */
class RecordsFile @Inject constructor(private val database: LearningDatabase, private val quranInfo: QuranInfo) {
  private val mistakes = database.mistakeQueries
  private val revision = database.revisionQueries

  suspend fun save(): ByteArray = withContext(Dispatchers.IO) {
    val records = database.transactionWithResult {
      mapOf(
        FORMAT to FORMAT_NAME,
        VERSION to CURRENT_VERSION,
        MISTAKES to mistakes.history().executeAsList().map {
          mapOf(
            ID to it.id,
            SURA to it.sura,
            AYAH to it.ayah,
            WORD to it.word,
            WORD_COUNT to it.word_count,
            KIND to it.kind,
            JUMPED_TO_SURA to it.jumped_to_sura,
            JUMPED_TO_AYAH to it.jumped_to_ayah,
            MARKED_AT to it.marked_at,
            CLEARED_AT to it.cleared_at
          )
        },
        MEMORIZED to revision.ranges().executeAsList().map {
          mapOf(
            SURA to it.sura,
            FIRST_AYAH to it.first_ayah,
            LAST_AYAH to it.last_ayah,
            ADDED_AT to it.added_at,
            IS_NEW to (it.is_new != 0L)
          )
        },
        REVIEWS to revision.reviews().executeAsList().map {
          mapOf(
            SURA to it.sura,
            AYAH to it.ayah,
            STAGE to it.stage,
            DUE_DAY to it.due_day,
            LAST_REVIEWED_AT to it.last_reviewed_at,
            TIMES_FAILED to it.times_failed
          )
        },
        ANSWERS to revision.log().executeAsList().map {
          mapOf(
            ID to it.id,
            SURA to it.sura,
            AYAH to it.ayah,
            GRADE to it.grade,
            REVIEWED_AT to it.reviewed_at
          )
        },
        SETTINGS to revision.settings().executeAsOneOrNull()?.let {
          mapOf(AYAHS_PER_DAY to it.ayahs_per_day, REMINDER_MINUTE to it.reminder_minute)
        }
      )
    }
    val buffer = Buffer()
    JsonWriter.of(buffer).use { it.jsonValue(records) }
    buffer.readByteArray()
  }

  /**
   * Adds what's in [file] to what's already here, so nothing on this phone is lost. An ayah that was revised on
   * both keeps the later review. If anything in the file is wrong, nothing changes.
   */
  suspend fun restore(file: ByteArray) = withContext(Dispatchers.IO) {
    val records = parse(file)
    if (records.values[FORMAT] != FORMAT_NAME) throw NotRecordsException()
    if (records.number(VERSION, 1..Long.MAX_VALUE) > CURRENT_VERSION) throw NewerRecordsException()
    database.transaction {
      records.list(MISTAKES).forEach { restoreMistake(it) }
      restoreMemorized(records.list(MEMORIZED))
      restoreReviews(records.list(REVIEWS))
      records.list(ANSWERS).forEach {
        val (sura, ayah) = it.ayah()
        revision.restoreToLog(it.text(ID), sura, ayah, it.text(GRADE), it.number(REVIEWED_AT))
      }
      if (revision.settings().executeAsOneOrNull() == null) {
        records.childOrNull(SETTINGS)?.let {
          revision.saveSettings(it.number(AYAHS_PER_DAY, 1..MOST_AYAHS), it.numberOrNull(REMINDER_MINUTE, 0L until 24 * 60))
        }
      }
    }
  }

  private fun restoreMistake(row: Fields) {
    val (sura, ayah) = row.ayah()
    val jumpedTo = row.numberOrNull(JUMPED_TO_SURA)?.let { row.ayah(JUMPED_TO_SURA, JUMPED_TO_AYAH) }
    val clearedAt = row.numberOrNull(CLEARED_AT)
    mistakes.restore(
      id = row.text(ID),
      sura = sura,
      ayah = ayah,
      word = row.numberOrNull(WORD, 1..MOST_WORDS),
      word_count = row.numberOrNull(WORD_COUNT, 1..MOST_WORDS),
      kind = row.text(KIND),
      jumped_to_sura = jumpedTo?.first,
      jumped_to_ayah = jumpedTo?.second,
      marked_at = row.number(MARKED_AT),
      cleared_at = clearedAt
    )
    // it may be here from before it was cleared
    if (clearedAt != null) mistakes.restoreClearedAt(clearedAt, row.text(ID))
  }

  private fun restoreMemorized(rows: List<Fields>) {
    val here = revision.ranges().executeAsList().map { it.toRange() }
    val ranges = rows.fold(here) { ranges, row ->
      val (sura, first) = row.ayah(SURA, FIRST_AYAH)
      val (_, last) = row.ayah(SURA, LAST_AYAH)
      if (last < first) throw NotRecordsException()
      val span = AyahSpan(sura.toInt(), first.toInt(), last.toInt())
      ranges.adding(listOf(span), Instant.fromEpochMilliseconds(row.number(ADDED_AT)), row.values[IS_NEW] == true)
    }
    revision.replaceRanges(ranges)
  }

  private fun restoreReviews(rows: List<Fields>) {
    val reviewedAt = revision.reviews().executeAsList().associate { (it.sura to it.ayah) to it.last_reviewed_at }
    rows.forEach { row ->
      val ayah = row.ayah()
      val lastReviewedAt = row.number(LAST_REVIEWED_AT)
      val here = reviewedAt[ayah]
      if (here == null || here < lastReviewedAt) {
        revision.saveReview(
          sura = ayah.first,
          ayah = ayah.second,
          stage = row.number(STAGE, 1..MOST_STAGES),
          due_day = row.number(DUE_DAY),
          last_reviewed_at = lastReviewedAt,
          times_failed = row.number(TIMES_FAILED, 0..Int.MAX_VALUE.toLong())
        )
      }
    }
  }

  private fun parse(file: ByteArray): Fields =
    try {
      JsonReader.of(Buffer().write(file)).use { Fields.of(it.readJsonValue()) }
    } catch (_: IOException) {
      throw NotRecordsException()
    } catch (_: JsonDataException) {
      throw NotRecordsException()
    }

  /** Checked, because the rest of the app relies on every ayah it has saved being a real one. */
  private fun Fields.ayah(suraName: String = SURA, ayahName: String = AYAH): Pair<Long, Long> {
    val sura = number(suraName, 1L..SURA_COUNT)
    return sura to number(ayahName, 1L..quranInfo.getNumberOfAyahs(sura.toInt()))
  }

  private class Fields(val values: Map<*, *>) {
    fun text(name: String): String =
      (values[name] as? String)?.takeIf { it.isNotEmpty() } ?: throw NotRecordsException()

    fun number(name: String, allowed: LongRange = 0..MOST_EXACT): Long =
      numberOrNull(name, allowed) ?: throw NotRecordsException()

    /** Null only if it isn't in the file. */
    fun numberOrNull(name: String, allowed: LongRange = 0..MOST_EXACT): Long? {
      val value = values[name] ?: return null
      // the reader makes every number a double
      val number = (value as? Double)?.toLong()?.takeIf { it.toDouble() == value && it in allowed }
      return number ?: throw NotRecordsException()
    }

    fun list(name: String): List<Fields> =
      (values[name] as? List<*> ?: throw NotRecordsException()).map { of(it) }

    fun childOrNull(name: String): Fields? = values[name]?.let { of(it) }

    companion object {
      fun of(value: Any?): Fields = Fields(value as? Map<*, *> ?: throw NotRecordsException())
    }
  }

  // The names are in files that learners keep, so they can never change.
  private companion object {
    const val FORMAT = "format"
    const val FORMAT_NAME = "quran-tutor-records"
    const val VERSION = "version"
    const val CURRENT_VERSION = 1L

    const val MISTAKES = "mistakes"
    const val MEMORIZED = "memorized"
    const val REVIEWS = "reviews"
    const val ANSWERS = "answers"
    const val SETTINGS = "settings"

    const val ID = "id"
    const val SURA = "sura"
    const val AYAH = "ayah"
    const val WORD = "word"
    const val WORD_COUNT = "wordCount"
    const val KIND = "kind"
    const val JUMPED_TO_SURA = "jumpedToSura"
    const val JUMPED_TO_AYAH = "jumpedToAyah"
    const val MARKED_AT = "markedAt"
    const val CLEARED_AT = "clearedAt"
    const val FIRST_AYAH = "firstAyah"
    const val LAST_AYAH = "lastAyah"
    const val ADDED_AT = "addedAt"
    const val IS_NEW = "isNew"
    const val STAGE = "stage"
    const val DUE_DAY = "dueDay"
    const val LAST_REVIEWED_AT = "lastReviewedAt"
    const val TIMES_FAILED = "timesFailed"
    const val GRADE = "grade"
    const val REVIEWED_AT = "reviewedAt"
    const val AYAHS_PER_DAY = "ayahsPerDay"
    const val REMINDER_MINUTE = "reminderMinute"

    const val MOST_WORDS = 1_000L
    const val MOST_AYAHS = 10_000L
    const val MOST_STAGES = 100L

    /** The largest number that a double holds exactly, along with every one below it. */
    const val MOST_EXACT = 1L shl 53
  }
}
