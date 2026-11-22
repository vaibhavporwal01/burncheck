plugins {
  id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "burncheck"

dependencyResolutionManagement {
  repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
  repositories { mavenCentral() }
}

include(
  ":services:common",
  ":services:api",
  ":services:scanner",
  ":services:ai",
  ":services:notifier",
  ":services:store",
  ":infra",
)
