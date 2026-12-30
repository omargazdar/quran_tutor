plugins {
  id("quran.android.library.android")
}

android.namespace = "com.qurantutor.learning"

dependencies {
  implementation(project(":common:data"))
}
