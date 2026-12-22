import org.jetbrains.compose.ComposePlugin
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

plugins {
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

// DESIGN §5.10 — surface stability regressions instead of discovering them in a
// profiler. Inspect build/compose-reports/*-classes.txt: every public *Spec must
// be reported as stable.
composeCompiler {
    reportsDestination.set(layout.buildDirectory.dir("compose-reports"))
    metricsDestination.set(layout.buildDirectory.dir("compose-metrics"))
}

// DESIGN §11.3 — the unpublished `golden` target draws with desktop Skia, which ships as a
// per-OS binary. Only its tests need it: `./gradlew -Pglint.golden goldenTest`.
if (providers.gradleProperty("glint.golden").isPresent) {
    pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
        extensions.configure<KotlinMultiplatformExtension> {
            sourceSets.matching { it.name == "goldenTest" }.configureEach {
                dependencies {
                    implementation(ComposePlugin.Dependencies(project).desktop.currentOs)
                    implementation(project(":tools:checks"))
                }
            }
        }
    }
}
