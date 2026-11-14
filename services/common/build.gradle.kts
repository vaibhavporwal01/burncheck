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
}
