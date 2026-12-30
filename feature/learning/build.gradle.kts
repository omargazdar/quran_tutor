plugins {
  id("quran.android.library.compose")
  alias(libs.plugins.metro)
}

android.namespace = "com.qurantutor.feature.learning"
android.testOptions.unitTests.isIncludeAndroidResources = true

dependencies {
  api(project(":common:learning"))
  implementation(project(":common:data"))
  implementation(project(":common:di"))
  implementation(project(":common:pages"))
  implementation(project(":common:ui:core"))

  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.appcompat)
  implementation(libs.androidx.fragment.ktx)
  implementation(libs.androidx.work.runtime.ktx)

  // compose
  implementation(libs.compose.foundation)
  implementation(libs.compose.material3)
  implementation(libs.compose.ui)
  implementation(libs.compose.ui.tooling.preview)

  implementation(libs.kotlinx.collections.immutable)
  implementation(libs.kotlinx.coroutines.core)

  testImplementation(project(":common:test-utils"))
  testImplementation(project(":pages:data:madani"))
  testImplementation(libs.compose.ui.test.junit4)
  testImplementation(libs.compose.ui.test.manifest)
}
