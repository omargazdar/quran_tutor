package com.qurantutor.feature.learning.mistakes

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.quran.data.model.SuraAyah
import com.quran.data.source.UthmaniAyahTextSource
import com.qurantutor.learning.mistakes.MarkedWord
import com.qurantutor.learning.mistakes.Mistake
import com.qurantutor.learning.mistakes.MistakeKind
import com.qurantutor.learning.mistakes.MistakesDao
import com.qurantutor.learning.mistakes.NumberedWord
import com.qurantutor.learning.mistakes.numberedWords
import com.qurantutor.learning.similar.SimilarAyahsSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

/**
 * [words] is empty if the Arabic text isn't on the device, which still leaves marking the whole ayah.
 * [jump] is set while choosing where the learner jumped to.
 */
data class MarkMistakeState(
  val ayah: SuraAyah,
  val words: List<NumberedWord>,
  val selectedWord: Int?,
  val markedBefore: List<Mistake>,
  val jump: JumpState?,
  val isSaveFailed: Boolean,
  val eventSink: (MarkMistakeEvent) -> Unit
)

data class JumpState(
  val likely: List<AyahPreview>,
  val search: TextFieldState,
  val foundSuras: List<Int>,
  val foundAyahs: List<AyahPreview>,
  val needsAyahOf: Int?,
  val isNothingFound: Boolean
)

sealed interface MarkMistakeEvent {
  data class TapWord(val position: Int) : MarkMistakeEvent
  data class ChooseKind(val kind: MistakeKind) : MarkMistakeEvent

  /** Null if the learner isn't sure where. */
  data class ChooseJump(val to: SuraAyah?) : MarkMistakeEvent
  data class ChooseSura(val sura: Int) : MarkMistakeEvent
  data object Back : MarkMistakeEvent
  data class Clear(val mistake: Mistake) : MarkMistakeEvent
  data class Delete(val mistake: Mistake) : MarkMistakeEvent
}

/**
 * [scope] has to outlive the sheet, so that what the learner marks is saved even if they leave right away.
 * [onMarked] is given a way to take the mistake back.
 */
class MarkMistakePresenter(
  private val ayah: SuraAyah,
  private val mistakesDao: MistakesDao,
  private val textSource: UthmaniAyahTextSource,
  private val similarAyahs: SimilarAyahsSource,
  private val finder: AyahFinder,
  private val surasNamed: (String) -> Collection<Int>,
  private val scope: CoroutineScope,
  private val onMarked: (undo: () -> Unit) -> Unit
) {
  private var selectedWord by mutableStateOf<Int?>(null)
  private var isChoosingJump by mutableStateOf(false)
  private var isSaving = false
  private var isSaveFailed by mutableStateOf(false)
  private val search = TextFieldState()

  private data class Results(val places: FoundPlaces = FoundPlaces(), val ayahs: List<AyahPreview> = emptyList())

  @Composable
  fun present(): MarkMistakeState {
    val words by produceState(emptyList<NumberedWord>()) {
      value = textSource.textOf(ayah)?.numberedWords().orEmpty()
    }
    val likely by produceState(emptyList<AyahPreview>()) {
      value = textSource.previews(similarAyahs.likelyJumpsFrom(ayah))
    }
    val markedBefore by remember {
      mistakesDao.currentMistakes().map { mistakes -> mistakes.filter { it.ayah == ayah } }
    }.collectAsState(emptyList())
    var results by remember { mutableStateOf<Results?>(null) }
    LaunchedEffect(Unit) {
      snapshotFlow { search.text.toString() }.collectLatest { query ->
        results = null
        if (query.isBlank()) return@collectLatest
        delay(SEARCH_DELAY)
        val found = finder.find(query, surasNamed).let { it.copy(ayahs = it.ayahs - ayah) }
        results = Results(found, textSource.previews(found.ayahs))
      }
    }

    val shown = results ?: Results()
    return MarkMistakeState(
      ayah = ayah,
      words = words,
      selectedWord = selectedWord,
      markedBefore = markedBefore,
      jump = if (isChoosingJump) {
        JumpState(
          likely = likely,
          search = search,
          foundSuras = shown.places.suras,
          foundAyahs = shown.ayahs,
          needsAyahOf = shown.places.needsAyahOf,
          isNothingFound = results?.places?.isEmpty == true
        )
      } else {
        null
      },
      isSaveFailed = isSaveFailed
    ) { event -> onEvent(event, words) }
  }

  private fun onEvent(event: MarkMistakeEvent, words: List<NumberedWord>) {
    when (event) {
      is MarkMistakeEvent.TapWord -> selectedWord = event.position.takeIf { it != selectedWord }
      is MarkMistakeEvent.ChooseKind -> if (event.kind == MistakeKind.JUMPED) {
        isChoosingJump = true
      } else {
        mark(event.kind, words)
      }
      is MarkMistakeEvent.ChooseJump -> mark(MistakeKind.JUMPED, words, event.to)
      is MarkMistakeEvent.ChooseSura -> search.setTextAndPlaceCursorAtEnd("${event.sura}:")
      MarkMistakeEvent.Back -> isChoosingJump = false
      is MarkMistakeEvent.Clear -> write { mistakesDao.clear(event.mistake.id) }
      is MarkMistakeEvent.Delete -> write { mistakesDao.delete(event.mistake.id) }
    }
  }

  private fun mark(kind: MistakeKind, words: List<NumberedWord>, jumpedTo: SuraAyah? = null) {
    // a second tap before the sheet closes would mark it twice
    if (isSaving) return
    isSaving = true
    val mistake = Mistake(
      id = UUID.randomUUID().toString(),
      ayah = ayah,
      kind = kind,
      markedAt = Clock.System.now(),
      word = selectedWord?.let { MarkedWord(it, words.count { word -> word.position != null }) },
      jumpedTo = jumpedTo
    )
    write {
      try {
        mistakesDao.add(mistake)
        onMarked { write { mistakesDao.delete(mistake.id) } }
      } finally {
        isSaving = false
      }
    }
  }

  private fun write(block: suspend () -> Unit) {
    isSaveFailed = false
    scope.launch(Dispatchers.Main.immediate) {
      try {
        block()
      } catch (exception: CancellationException) {
        throw exception
      } catch (_: Exception) {
        // storage can be full
        isSaveFailed = true
      }
    }
  }

  private companion object {
    val SEARCH_DELAY = 250.milliseconds
  }
}
