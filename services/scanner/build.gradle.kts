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
  // The SDK logs through slf4j-api and the package has no binding; nop drops SDK logging (our own
  // lines go to stdout) and silences the "Failed to load class StaticLoggerBinder" notice at init.
  runtimeOnly(libs.slf4j.nop)

  testImplementation(testFixtures(project(":services:common")))
  testImplementation(testFixtures(project(":services:store")))
}
