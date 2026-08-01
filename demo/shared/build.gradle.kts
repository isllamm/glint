plugins {
    id("glint.kmp")
    id("glint.compose")
}

kotlin {
    // The demo is not a published API surface, so the strict explicit-API mode that
    // `glint.kmp` turns on for the library modules is just noise here.
    explicitApi = org.jetbrains.kotlin.gradle.dsl.ExplicitApiMode.Disabled

    sourceSets {
        commonMain.dependencies {
            implementation(projects.glint)
            implementation(compose.foundation)
            implementation(compose.material3)   // demo only — never in the library
            implementation(compose.ui)
        }
    }
}

android { namespace = "dev.glint.demo.shared" }
