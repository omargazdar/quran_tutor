package com.qurantutor.feature.learning.mistakes

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.remember
import com.quran.data.di.AppCoroutineScope
import com.quran.data.di.AppScope
import com.quran.data.model.SuraAyah
import com.quran.data.source.UthmaniAyahTextSource
import com.quran.labs.androidquran.common.ui.core.QuranTheme
import com.quran.mobile.di.ExtraScreenProvider
import com.quran.mobile.di.QuranApplicationComponentProvider
import com.quran.page.common.data.QuranNaming
import com.quran.page.common.data.UthmaniTypefaceProvider
import com.qurantutor.feature.learning.R
import com.qurantutor.learning.mistakes.MistakesDao
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject

@ContributesTo(AppScope::class)
interface MistakesComponent {
  fun inject(activity: MistakesActivity)
}

fun interface AyahOpener {
  /** Opens the reader above [activity], highlighting [ayah]. */
  fun open(activity: Activity, ayah: SuraAyah)
}

/** Every mistake that hasn't been cleared, by surah. */
class MistakesActivity : AppCompatActivity() {
  @Inject lateinit var mistakesDao: MistakesDao
  @Inject lateinit var textSource: UthmaniAyahTextSource
  @Inject lateinit var quranNaming: QuranNaming
  @Inject lateinit var typefaceProvider: UthmaniTypefaceProvider
  @Inject lateinit var ayahOpener: AyahOpener
  @Inject lateinit var appScope: AppCoroutineScope

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val provider = application as QuranApplicationComponentProvider
    (provider.provideQuranApplicationComponent() as MistakesComponent).inject(this)
    enableEdgeToEdge()
    setContent {
      QuranTheme {
        val presenter = remember { MistakesPresenter(mistakesDao, textSource, appScope) }
        MistakesScreen(
          state = presenter.present(),
          quranNaming = quranNaming,
          mushafTypeface = remember { typefaceProvider.typeface() },
          onOpenAyah = { ayahOpener.open(this, it) },
          onBack = ::finish
        )
      }
    }
  }

  /** Puts the list in the home screen's menu. */
  object MenuItem : ExtraScreenProvider {
    override val order = 1
    override val id = R.id.learning_my_mistakes
    override val titleResId = R.string.learning_my_mistakes

    override fun onClick(context: Context): Boolean {
      context.startActivity(Intent(context, MistakesActivity::class.java))
      return true
    }
  }
}
