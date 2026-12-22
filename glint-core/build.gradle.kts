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
            api(libs.compose.animation) // AnimationSpec is part of the public API
            implementation(libs.compose.foundation)
            implementation(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.compose.ui.test)
        }
    }
}

android { namespace = "dev.glint.compose.core" }
