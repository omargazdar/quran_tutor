package com.qurantutor.learning.progress

import com.quran.data.model.SuraAyah

enum class Strength {
  /** The learner's last try went wrong, or they've marked a mistake since. */
  WEAK,
  FAIR,

  /** It has been right often enough to be left for weeks, and has no mistakes that are still marked. */
  STRONG,
  NOT_REVISED
}

/** [pages] are all of the Quran's, in order. [weakAyahs] start with the ones revised longest ago. */
data class Progress(
  val pages: List<PageProgress>,
  val weakAyahs: List<SuraAyah>,
  val confusedPairs: List<ConfusedPair>,
  val weeks: List<MistakeWeek>
)

/** [ayahs] are those the learner has memorized or made a mistake in, in order. */
data class PageProgress(val page: Int, val juz: Int, val ayahs: Map<SuraAyah, Strength>, val mistakes: Int) {
  /** Null if the learner has nothing on this page. */
  val strength: Strength? = when {
    ayahs.isEmpty() -> null
    // one weak ayah is enough, as that's what needs work
    Strength.WEAK in ayahs.values -> Strength.WEAK
    ayahs.values.all { it == Strength.NOT_REVISED } -> Strength.NOT_REVISED
    ayahs.values.all { it == Strength.STRONG } -> Strength.STRONG
    else -> Strength.FAIR
  }
}

/** Two ayahs the learner has carried on from one to the other of, either way round. [first] comes first in the Quran. */
data class ConfusedPair(val first: SuraAyah, val second: SuraAyah, val times: Int)

/** The mistakes marked in the seven days from [firstDay], which counts days since 1970. */
data class MistakeWeek(val firstDay: Long, val mistakes: Int)
