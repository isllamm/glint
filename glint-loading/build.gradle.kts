plugins {
    id("glint.kmp")
    id("glint.compose")
    id("glint.lint")
    id("glint.publish")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.glintCore)
            implementation(compose.foundation)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
            implementation(compose.uiTest)
        }
    }
}

android { namespace = "dev.glint.compose.loading" }

// DESIGN §11.2 / START-HERE: `runComposeUiTest` needs a UI host. On the iOS simulator
// it has one and these tests pass; the Android *unit-test* variant has no Android
// framework, so it NPEs instead of skipping. Robolectric wiring lands with the
// screenshot harness in v0.2 — until then the assertion is gated on iOS, not lost.
tasks.withType<Test>().configureEach {
    exclude("**/ShimmerRecompositionTest*")
}
