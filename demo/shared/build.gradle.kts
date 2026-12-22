import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType

plugins {
    id("glint.kmp")
    id("glint.compose")
}

kotlin {
    // The demo is not a published API surface, so the strict explicit-API mode that
    // `glint.kmp` turns on for the library modules is just noise here.
    explicitApi = org.jetbrains.kotlin.gradle.dsl.ExplicitApiMode.Disabled

    // What the Xcode app imports as `shared`. Declared here rather than in `glint.kmp`
    // because the published modules ship klibs, never a framework.
    //
    // `./gradlew build` links every declared framework, and a release link takes minutes.
    // Xcode sets CONFIGURATION, so the release one exists only when Xcode asks for it.
    val xcodeWantsRelease =
        providers.environmentVariable("CONFIGURATION").orNull.orEmpty().contains("release", ignoreCase = true)
    val frameworkType = if (xcodeWantsRelease) NativeBuildType.RELEASE else NativeBuildType.DEBUG
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework(listOf(frameworkType)) {
            baseName = "shared"
            isStatic = true
            binaryOption("bundleId", "dev.glint.demo.shared")
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.glint)
            implementation(projects.glintSensors)
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
            // Still the DSL accessor: compose.material3's direct coordinate is not
            // published to Maven Central at 1.11.1, so only the plugin can resolve it.
            // Demo only — never in a published module (DESIGN §4.3).
            implementation(compose.material3)
            implementation(libs.compose.ui.backhandler)
        }
    }
}

android { namespace = "dev.glint.demo.shared" }
