plugins { `kotlin-dsl` }

dependencies {
  implementation(libs.spotless.gradle.plugin)
  // On the classpath so services/api can apply org.springframework.boot without a version.
  implementation(libs.spring.boot.gradle.plugin)
}
