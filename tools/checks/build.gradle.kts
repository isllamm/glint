plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Never published. The checks every effect must pass, used from each module's `goldenTest`.
dependencies {
    api(projects.glintCore)
    api(projects.glintShader)
    api(compose.desktop.currentOs)
    testImplementation(kotlin("test"))
}

kotlin { jvmToolchain(21) }
