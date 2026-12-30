package com.qurantutor.feature.learning.revision

import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.quran.data.source.UthmaniAyahTextSource
import com.qurantutor.feature.learning.mistakes.likelyJumpsFrom
import com.qurantutor.feature.learning.mistakes.textOf
import com.qurantutor.learning.revision.MixUp
import com.qurantutor.learning.similar.SimilarAyahsSource
import com.qurantutor.learning.similar.hasSameWordsAs
import dev.zacsweers.metro.Inject
import kotlin.random.Random

enum class DrillKind { WHICH_SURA, WHAT_COMES_NEXT }

/** Asks about [ayah]. Its text and every choice are exactly as they are in the app's own text. */
data class Drill(
  val kind: DrillKind,
  val ayah: SuraAyah,
  val text: String,
  val choices: List<DrillChoice>,
  val answer: Int
)

data class DrillChoice(val ayah: SuraAyah, val text: String)

/** Makes questions from the ayahs a learner has confused, leaving out any with more than one right answer. */
class DrillBuilder(
  private val textSource: UthmaniAyahTextSource,
  private val similarAyahs: SimilarAyahsSource,
  private val quranInfo: QuranInfo,
  private val random: Random
) {
  @Inject constructor(textSource: UthmaniAyahTextSource, similarAyahs: SimilarAyahsSource, quranInfo: QuranInfo) :
    this(textSource, similarAyahs, quranInfo, Random.Default)

  suspend fun drillsFor(mixUps: List<MixUp>): List<Drill> =
    mixUps
      .distinctBy { setOf(it.from, it.to) }
      .take(MAXIMUM_MIX_UPS)
      .flatMap { (from, to) ->
        // either could be the one that's asked about
        val (asked, other) = if (random.nextBoolean()) from to to else to to from
        val others = listOf(other) + (similarAyahs.likelyJumpsFrom(asked) - other)
        listOfNotNull(whichSura(asked, others), whatComesNext(asked, others))
      }

  private suspend fun whichSura(asked: SuraAyah, others: List<SuraAyah>): Drill? {
    val text = textSource.textOf(asked) ?: return null
    val choices = others.mapNotNull { choice(it) }
    // the same words in another sura would make that sura right too
    val alsoRight = choices.filter { it.text.hasSameWordsAs(text) }.map { it.ayah.sura } + asked.sura
    return drill(
      kind = DrillKind.WHICH_SURA,
      asked = DrillChoice(asked, text),
      right = DrillChoice(asked, text),
      wrong = choices.filter { it.ayah.sura !in alsoRight }.distinctBy { it.ayah.sura }
    )
  }

  private suspend fun whatComesNext(asked: SuraAyah, others: List<SuraAyah>): Drill? {
    val text = textSource.textOf(asked) ?: return null
    val right = following(asked) ?: return null
    val wrong = others.mapNotNull { following(it) }
      .fold(emptyList<DrillChoice>()) { choices, choice ->
        if ((choices + right).any { it.text.hasSameWordsAs(choice.text) }) choices else choices + choice
      }
    return drill(DrillKind.WHAT_COMES_NEXT, DrillChoice(asked, text), right, wrong)
  }

  private fun drill(kind: DrillKind, asked: DrillChoice, right: DrillChoice, wrong: List<DrillChoice>): Drill? {
    if (wrong.isEmpty()) return null
    val choices = (wrong.take(MAXIMUM_CHOICES - 1) + right).shuffled(random)
    return Drill(kind, asked.ayah, asked.text, choices, choices.indexOf(right))
  }

  private suspend fun following(ayah: SuraAyah): DrillChoice? =
    if (ayah.ayah < quranInfo.getNumberOfAyahs(ayah.sura)) choice(SuraAyah(ayah.sura, ayah.ayah + 1)) else null

  private suspend fun choice(ayah: SuraAyah): DrillChoice? = textSource.textOf(ayah)?.let { DrillChoice(ayah, it) }

  private companion object {
    const val MAXIMUM_MIX_UPS = 3
    const val MAXIMUM_CHOICES = 4
  }
}
