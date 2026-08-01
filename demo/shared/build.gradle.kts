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
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
            // Still the DSL accessor: compose.material3's direct coordinate is not
            // published to Maven Central at 1.11.1, so only the plugin can resolve it.
            // Demo only — never in a published module (DESIGN §4.3).
            implementation(compose.material3)
        }
    }
}

android { namespace = "dev.glint.demo.shared" }
