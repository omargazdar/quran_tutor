package com.qurantutor.feature.learning.revision

import com.google.common.truth.Truth.assertThat
import com.quran.data.core.QuranInfo
import com.quran.data.model.SuraAyah
import com.quran.labs.androidquran.pages.data.madani.MadaniDataSource
import com.qurantutor.feature.learning.similar.FakeSimilarAyahs
import com.qurantutor.feature.learning.similar.FakeTextSource
import com.qurantutor.feature.learning.similar.ayah
import com.qurantutor.learning.revision.MixUp
import com.qurantutor.learning.similar.SimilarAyah
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.random.Random

class DrillBuilderTest {
  private val naml = SuraAyah(27, 10)
  private val qasas = SuraAyah(28, 31)
  private val mixUp = MixUp(naml, qasas)

  // made-up words
  private val texts = arrayOf(
    naml to "a b c",
    SuraAyah(27, 11) to "after naml",
    qasas to "a b x",
    SuraAyah(28, 32) to "after qasas"
  )

  @Test
  fun `a mix-up makes both kinds of question, whichever ayah is asked about`() = runTest {
    repeat(20) { seed ->
      val drills = build(FakeTextSource(*texts), seed)
      assertThat(drills.map { it.kind }).containsExactly(DrillKind.WHICH_SURA, DrillKind.WHAT_COMES_NEXT).inOrder()
      val (sura, next) = drills
      assertThat(sura.choices.map { it.ayah }).containsExactly(naml, qasas)
      assertThat(sura.choices[sura.answer].ayah).isEqualTo(sura.ayah)
      assertThat(next.choices.map { it.text }).containsExactly("after naml", "after qasas")
      assertThat(next.choices[next.answer].ayah).isEqualTo(SuraAyah(next.ayah.sura, next.ayah.ayah + 1))
    }
  }

  @Test
  fun `ayahs with the same words aren't told apart by surah, only by what follows`() = runTest {
    val same = FakeTextSource(naml to "a b c", texts[1], qasas to "a b c", texts[3])
    assertThat(build(same).map { it.kind }).containsExactly(DrillKind.WHAT_COMES_NEXT)
  }

  @Test
  fun `a surah that has the same words elsewhere isn't a wrong choice`() = runTest {
    val similar = FakeSimilarAyahs(
      SimilarAyah(ayah(27, 10), ayah(26, 5)), SimilarAyah(ayah(28, 31), ayah(26, 6))
    )
    val source = FakeTextSource(*texts, SuraAyah(26, 5) to "a b c", SuraAyah(26, 6) to "a b x")
    repeat(20) { seed ->
      val drill = build(source, seed, similar).first { it.kind == DrillKind.WHICH_SURA }
      assertThat(drill.choices.map { it.ayah.sura }).containsExactly(27, 28)
    }
  }

  @Test
  fun `the same following words aren't offered twice`() = runTest {
    val source = FakeTextSource(texts[0], SuraAyah(27, 11) to "same", texts[2], SuraAyah(28, 32) to "same")
    assertThat(build(source).map { it.kind }).containsExactly(DrillKind.WHICH_SURA)
  }

  @Test
  fun `without the Arabic text there are no questions`() = runTest {
    assertThat(build(FakeTextSource())).isEmpty()
  }

  private suspend fun build(source: FakeTextSource, seed: Int = 1, similar: FakeSimilarAyahs = FakeSimilarAyahs()) =
    DrillBuilder(source, similar, QuranInfo(MadaniDataSource()), Random(seed)).drillsFor(listOf(mixUp))
}
