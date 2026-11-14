plugins { id("burncheck.lambda-conventions") }

dependencies {
  implementation(project(":services:common"))
  implementation(libs.aws.lambda.core)
  implementation(libs.aws.lambda.events)

  testImplementation(testFixtures(project(":services:common")))
}
