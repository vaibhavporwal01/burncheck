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

// jsii (the bridge CDK's Java bindings use) warns on every run that Node 26 is newer than the
// versions it is tested with. Synth and the tests pass on it; the warning is only noise.
val jsiiQuiet = "JSII_SILENCE_WARNING_UNTESTED_NODE_VERSION"

tasks.named<JavaExec>("run") {
  dependsOn(stageLambdaZips)
  environment(jsiiQuiet, "true")
  systemProperty("burncheck.lambdaAssets", lambdaAssetsDir)
}

tasks.withType<Test>().configureEach {
  dependsOn(stageLambdaZips)
  environment(jsiiQuiet, "true")
  systemProperty("burncheck.lambdaAssets", lambdaAssetsDir)
}
