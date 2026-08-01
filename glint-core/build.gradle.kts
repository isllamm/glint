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
            api(compose.runtime)
            api(compose.ui)
            implementation(compose.foundation)
            implementation(compose.animation)   // Animatable, AnimationSpec, frame clock
            implementation(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
            implementation(compose.uiTest)
        }
    }
}

android { namespace = "dev.glint.compose.core" }
