package com.qurantutor.learning.db

import android.content.Context
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.quran.data.di.AppScope
import com.quran.mobile.di.qualifier.ApplicationContext
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

@BindingContainer
@ContributesTo(AppScope::class)
class LearningDataModule {

  @SingleIn(AppScope::class)
  @Provides
  fun provideLearningDatabase(@ApplicationContext context: Context): LearningDatabase =
    LearningDatabase(AndroidSqliteDriver(LearningDatabase.Schema, context, name = "learning.db"))
}
