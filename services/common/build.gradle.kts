plugins {
  id("burncheck.java-conventions")
  `java-test-fixtures`
}

dependencies {
  // The shared ArchUnit layer rules live in testFixtures so every service can run them.
  testFixturesApi(libs.archunit)
}
