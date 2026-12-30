plugins {
  id("quran.android.library.android")
  alias(libs.plugins.sqldelight)
  alias(libs.plugins.metro)
}

android.namespace = "com.qurantutor.learning"

// Learners' records live here and must survive every app update. See database/README.md before changing a table.
sqldelight {
  databases {
    create("LearningDatabase") {
      packageName.set("com.qurantutor.learning.db")
      schemaOutputDirectory.set(file("src/main/sqldelight/databases"))
      verifyMigrations.set(true)
    }
  }
}

dependencies {
  implementation(project(":common:data"))
  implementation(project(":common:di"))
  implementation(libs.kotlinx.coroutines.core)

  implementation(libs.sqldelight.android.driver)
  implementation(libs.sqldelight.coroutines.extensions)

  implementation(libs.moshi)

  testImplementation(project(":common:test-utils"))
  testImplementation(project(":pages:data:madani"))
  testImplementation(libs.junit)
  testImplementation(libs.truth)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.sqldelight.sqlite.driver)
}
