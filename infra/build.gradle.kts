plugins {
  id("burncheck.java-conventions")
  application
}

// The Lambda packages built by the service modules (see burncheck.lambda-conventions).
val lambdaZips =
  configurations.dependencyScope("lambdaZips") {
    description = "Lambda deployment packages from the service modules."
  }
val lambdaZipFiles = configurations.resolvable("lambdaZipFiles") { extendsFrom(lambdaZips.get()) }

dependencies {
  implementation(libs.aws.cdk.lib)
  implementation(libs.constructs)
  // Table definitions shared with the repositories (docs/adr/0004).
  implementation(project(":services:store"))

  listOf("api", "scanner", "ai", "notifier").forEach { service ->
    lambdaZips(project(mapOf("path" to ":services:$service", "configuration" to "lambdaZip")))
  }
}

// One folder with <service>-lambda.zip for each service; the CDK app reads assets from here.
val stageLambdaZips =
  tasks.register<Sync>("stageLambdaZips") {
    from(lambdaZipFiles)
    into(layout.buildDirectory.dir("lambda-assets"))
  }
val lambdaAssetsDir =
  layout.buildDirectory
    .dir("lambda-assets")
    .get()
    .asFile.absolutePath

application { mainClass = "com.burncheck.infra.BurnCheckApp" }

tasks.named<JavaExec>("run") {
  dependsOn(stageLambdaZips)
  systemProperty("burncheck.lambdaAssets", lambdaAssetsDir)
}

tasks.withType<Test>().configureEach {
  dependsOn(stageLambdaZips)
  systemProperty("burncheck.lambdaAssets", lambdaAssetsDir)
}
