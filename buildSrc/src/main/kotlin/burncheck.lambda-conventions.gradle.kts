// For modules that ship as a Lambda function. Adds a `lambdaZip` task that builds the
// deployment package in the layout the Java runtime expects (classes at the root, dependency
// jars under lib/) and exposes it to the infra module through the `lambdaZip` configuration.
plugins { id("burncheck.java-conventions") }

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

configurations.consumable("lambdaZip") { outgoing.artifact(lambdaZip) }

tasks.named("assemble") { dependsOn(lambdaZip) }
