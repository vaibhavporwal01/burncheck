import java.util.zip.ZipFile

// For modules that ship as a Lambda function. Adds a `lambdaZip` task that builds the
// deployment package in the layout the Java runtime expects (classes at the root, dependency
// jars under lib/) and exposes it to the infra module through the `lambdaZip` configuration.
plugins { id("burncheck.java-conventions") }

// One HTTP client only: url-connection, set explicitly on every AWS SDK client. The SDK's other
// clients would only add weight to the package (and Apache 5 brings slf4j-api with no binding).
// apache5-client is the SDK's default since 2.59, so it is excluded too.
configurations.configureEach {
  exclude(group = "software.amazon.awssdk", module = "apache-client")
  exclude(group = "software.amazon.awssdk", module = "apache5-client")
  exclude(group = "software.amazon.awssdk", module = "netty-nio-client")
}

val mainOutput = the<SourceSetContainer>()["main"].output
val runtimeClasspath = configurations.named("runtimeClasspath")

val lambdaZip =
  tasks.register<Zip>("lambdaZip") {
    group = "build"
    description = "Builds the Lambda deployment package for this module."
    archiveClassifier = "lambda"
    from(mainOutput)
    into("lib") { from(runtimeClasspath) }
    // Same inputs must give the same bytes, so the CDK asset hash only changes when code does.
    // Timestamps and entry order are fixed for every archive in burncheck.java-conventions;
    // permissions are fixed here so the umask of the build machine does not matter.
    filePermissions { unix("rw-r--r--") }
    dirPermissions { unix("rwxr-xr-x") }
  }

// Fails the build if an HTTP client we do not use ends up in the package: the AWS SDK's Apache
// and Netty clients, Apache HttpComponents (4 or 5) or any Netty jar. A new dependency that pulls
// one in transitively must be excluded, not shipped.
//
// Also fails above maxUnzippedBytes: Lambda refuses a package over 250 MB unzipped, and this
// leaves headroom so we notice long before a deploy fails. (The scanner was ~102 MB at prompt 9b.)
val verifyLambdaZip =
  tasks.register("verifyLambdaZip") {
    group = "verification"
    description = "Checks that the Lambda package has no Apache HTTP client or Netty jar and fits."
    val zipFile = lambdaZip.flatMap { it.archiveFile }
    inputs.file(zipFile)
    val maxUnzippedBytes = 200L * 1024 * 1024
    val forbidden =
      Regex(
        "^lib/(apache5?-client|netty-[a-z0-9-]+|httpclient5?|httpcore5?(-h2)?|httpasyncclient|httpmime)-\\d[^/]*\\.jar$",
      )
    doLast {
      val (entries, unzipped) =
        ZipFile(zipFile.get().asFile).use { zip ->
          val all = zip.entries().toList()
          all.map { it.name } to all.sumOf { it.size }
        }
      if (unzipped > maxUnzippedBytes) {
        throw GradleException(
          "${zipFile.get().asFile.name} is $unzipped bytes unzipped, over the " +
            "$maxUnzippedBytes-byte budget (Lambda's hard limit is 250 MB).",
        )
      }
      val bad = entries.filter { forbidden.matches(it) }
      if (bad.isNotEmpty()) {
        throw GradleException(
          "${zipFile.get().asFile.name} contains HTTP client jars we do not use: $bad. " +
            "Exclude them (burncheck.lambda-conventions); every AWS SDK client uses url-connection.",
        )
      }
    }
  }

configurations.consumable("lambdaZip") { outgoing.artifact(lambdaZip) }

tasks.named("assemble") { dependsOn(lambdaZip) }
tasks.named("check") { dependsOn(verifyLambdaZip) }
