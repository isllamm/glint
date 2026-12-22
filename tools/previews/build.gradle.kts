plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
    application
}

// Never published. Draws each preview scene frame by frame with the real library code and turns
// the frames into GIFs and videos. Needs ffmpeg on the PATH.
//
//   ./gradlew -Pglint.golden :tools:previews:run                      all scenes
//   ./gradlew -Pglint.golden :tools:previews:run --args="aurora foil" only these
dependencies {
    implementation(projects.glint)
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
}

kotlin { jvmToolchain(21) }

application {
    mainClass.set("dev.glint.previews.MainKt")
    applicationDefaultJvmArgs = listOf("-Djava.awt.headless=true", "-Xmx1g")
}

tasks.named<JavaExec>("run") {
    workingDir = rootDir
}
