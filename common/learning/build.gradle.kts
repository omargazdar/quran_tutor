plugins {
  id("quran.android.library.android")
  alias(libs.plugins.metro)
}

android.namespace = "com.qurantutor.learning"

dependencies {
  implementation(project(":common:data"))
  implementation(libs.kotlinx.coroutines.core)

  testImplementation(project(":pages:data:madani"))
  testImplementation(libs.junit)
  testImplementation(libs.truth)
  testImplementation(libs.kotlinx.coroutines.test)
}
