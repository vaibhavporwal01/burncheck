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
  implementation(libs.aws.sdk.s3)
  implementation(libs.aws.sdk.s3control)
  implementation(libs.aws.sdk.budgets)
  implementation(libs.aws.sdk.cloudwatch)
  implementation(libs.aws.sdk.freetier)
  implementation(libs.aws.sdk.elasticloadbalancing)
  implementation(libs.aws.sdk.elasticloadbalancingv2)
  implementation(libs.aws.sdk.rds)
  implementation(libs.aws.sdk.eks)
  implementation(libs.aws.sdk.sagemaker)
  implementation(libs.aws.sdk.opensearch)
  implementation(libs.aws.sdk.opensearchserverless)
  implementation(libs.aws.sdk.elasticache)
  implementation(libs.aws.sdk.cloudwatchlogs)
  implementation(libs.aws.sdk.pricing)
  implementation(libs.aws.sdk.url.connection.client)
  // The SDK logs through slf4j-api and the package has no binding; nop drops SDK logging (our own
  // lines go to stdout) and silences the "Failed to load class StaticLoggerBinder" notice at init.
  runtimeOnly(libs.slf4j.nop)

  testImplementation(testFixtures(project(":services:common")))
  testImplementation(testFixtures(project(":services:store")))
}
