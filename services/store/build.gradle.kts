plugins {
  id("burncheck.java-conventions")
}

// The persistence adapters shared by the services: table definitions now, DynamoDB Enhanced
// Client repositories later (docs/adr/0004). Infra builds the tables from these definitions.
dependencies {
  implementation(project(":services:common"))

  testImplementation(testFixtures(project(":services:common")))
}
