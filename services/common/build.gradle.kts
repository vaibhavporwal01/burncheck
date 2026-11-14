import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
  id("burncheck.java-conventions")
  `java-test-fixtures`
}

dependencies {
  // The shared ArchUnit layer rules live in testFixtures so every service can run them.
  testFixturesApi(libs.archunit)

  // Test only: one real class from each banned framework, so LayerRulesTest can prove the
  // framework ban fails on real code. services/common production code depends on none of these
  // (CommonArchitectureTest).
  testImplementation(platform(SpringBootPlugin.BOM_COORDINATES))
  testImplementation("org.springframework:spring-context")
  testImplementation("jakarta.persistence:jakarta.persistence-api")
  testImplementation(libs.aws.sdk.regions)
  testImplementation(libs.aws.lambda.core)

  // Test only: parses templates/burncheck-readonly.yaml in ReadOnlyRoleTemplateTest.
  testImplementation("org.yaml:snakeyaml")
}

// ReadOnlyRoleTemplateTest reads these two files from outside the module. Declaring them as
// inputs makes Gradle rerun the test (instead of reusing a cached result) when either changes.
tasks.named<Test>("test") {
  inputs.file(rootProject.layout.projectDirectory.file("templates/burncheck-readonly.yaml"))
  inputs.file(rootProject.layout.projectDirectory.file("docs/SPEC.md"))
}
