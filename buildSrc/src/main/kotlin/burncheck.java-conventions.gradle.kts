// Shared conventions for every Java module: Java 21 toolchain, strict compiler flags,
// JUnit Platform and Spotless (google-java-format).
plugins {
  java
  id("com.diffplug.spotless")
}

val libs = the<VersionCatalogsExtension>().named("libs")

fun version(alias: String): String = libs.findVersion(alias).get().requiredVersion

java { toolchain { languageVersion = JavaLanguageVersion.of(21) } }

dependencies {
  testImplementation(platform("org.junit:junit-bom:${version("junit")}"))
  testImplementation("org.junit.jupiter:junit-jupiter")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
  options.release = 21
  options.encoding = "UTF-8"
  options.compilerArgs.addAll(listOf("-Xlint:all", "-Werror", "-parameters"))
}

tasks.withType<Test>().configureEach {
  useJUnitPlatform()
}

spotless {
  java {
    target("src/**/*.java")
    googleJavaFormat(version("google-java-format"))
    removeUnusedImports()
  }
  kotlinGradle {
    target("*.gradle.kts")
    ktlint(version("ktlint"))
  }
}
