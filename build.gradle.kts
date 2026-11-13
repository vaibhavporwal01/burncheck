// Spotless comes onto the classpath via buildSrc, so no version here.
plugins { id("com.diffplug.spotless") }

spotless {
  kotlinGradle {
    target("*.gradle.kts", "buildSrc/*.gradle.kts", "buildSrc/src/**/*.gradle.kts")
    ktlint(libs.versions.ktlint.get())
  }
}
