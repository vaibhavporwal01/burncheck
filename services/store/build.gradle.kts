plugins {
  id("burncheck.java-conventions")
  `java-library`
  `java-test-fixtures`
}

// The persistence adapters shared by the services: table definitions and the DynamoDB Enhanced
// Client item beans (docs/adr/0004). Infra builds the tables from these definitions.
dependencies {
  implementation(project(":services:common"))
  api(platform(libs.aws.sdk.bom))
  api(libs.aws.sdk.dynamodb.enhanced)

  // DynamoDB Local in Testcontainers, with every table created from Tables.ALL. These tests need
  // Docker and fail without it; they are never skipped.
  testFixturesApi(platform(libs.testcontainers.bom))
  testFixturesApi(libs.testcontainers)
  testFixturesApi(libs.testcontainers.junit.jupiter)
  testFixturesApi(libs.aws.sdk.url.connection.client)

  testImplementation(testFixtures(project(":services:common")))
}

// One HTTP client only: url-connection, set explicitly on every client. The SDK's default Apache
// and Netty clients would only add weight to the Lambda packages.
configurations.configureEach {
  exclude(group = "software.amazon.awssdk", module = "apache-client")
  exclude(group = "software.amazon.awssdk", module = "netty-nio-client")
}
