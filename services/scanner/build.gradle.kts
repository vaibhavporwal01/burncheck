plugins { id("burncheck.lambda-conventions") }

dependencies {
  implementation(project(":services:common"))
  implementation(project(":services:store"))
  implementation(libs.aws.lambda.core)
  implementation(libs.aws.lambda.events)
  implementation(libs.jackson.databind)

  implementation(platform(libs.aws.sdk.bom))
  implementation(libs.aws.sdk.sts)
  implementation(libs.aws.sdk.ssm)
  implementation(libs.aws.sdk.ec2)
  implementation(libs.aws.sdk.iam)
  implementation(libs.aws.sdk.cloudtrail)
  implementation(libs.aws.sdk.url.connection.client)

  testImplementation(testFixtures(project(":services:common")))
  testImplementation(testFixtures(project(":services:store")))
}

// One HTTP client only: url-connection, set explicitly on every client. The SDK's default Apache
// and Netty clients would only add weight to the Lambda package.
configurations.configureEach {
  exclude(group = "software.amazon.awssdk", module = "apache-client")
  exclude(group = "software.amazon.awssdk", module = "netty-nio-client")
}
