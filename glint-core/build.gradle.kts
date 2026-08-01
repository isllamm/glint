plugins {
    id("glint.kmp")
    id("glint.compose")
    id("glint.lint")
    id("glint.publish")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // DESIGN §4.3 — this is the ENTIRE dependency list for core.
            // Adding compose.material3 here would force Material on every consumer.
            api(libs.compose.runtime)
            api(libs.compose.ui)
            implementation(libs.compose.foundation)
            implementation(libs.compose.animation) // Animatable, AnimationSpec, frame clock
            implementation(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.compose.ui.test)
        }
    }
}

android { namespace = "dev.glint.compose.core" }

// Same constraint as glint-loading: `runComposeUiTest` needs a UI host, which the
// Android unit-test variant does not have, so these NPE rather than skipping. They run
// on the iOS simulator today; Robolectric wiring lands with the screenshot harness in
// v0.2 (DESIGN §11.2). PhaseOfTest is pure math and runs everywhere.
tasks.withType<Test>().configureEach {
    exclude("**/MotionPreferenceTest*", "**/OffscreenSuspensionTest*")
}
