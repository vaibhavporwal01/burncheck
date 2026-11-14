import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
  id("burncheck.lambda-conventions")
  id("org.springframework.boot")
}

dependencies {
  implementation(platform(SpringBootPlugin.BOM_COORDINATES))
  implementation(project(":services:common"))
  implementation("org.springframework.boot:spring-boot-starter-web")
  implementation(libs.aws.serverless.container.springboot3)
  implementation(libs.aws.lambda.events)

  testImplementation(testFixtures(project(":services:common")))
}

// Lambda runs the lambdaZip package, not an executable jar.
tasks.named("bootJar") { enabled = false }
