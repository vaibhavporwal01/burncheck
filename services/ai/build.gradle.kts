plugins { id("burncheck.lambda-conventions") }

dependencies {
  implementation(project(":services:common"))
  implementation(libs.aws.lambda.core)

  testImplementation(testFixtures(project(":services:common")))
}
