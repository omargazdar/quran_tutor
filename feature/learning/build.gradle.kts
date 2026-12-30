plugins {
  id("quran.android.library.compose")
}

android.namespace = "com.qurantutor.feature.learning"

dependencies {
  implementation(project(":common:learning"))
  implementation(project(":common:ui:core"))

  // compose
  implementation(libs.compose.foundation)
  implementation(libs.compose.material3)
  implementation(libs.compose.ui)
}
