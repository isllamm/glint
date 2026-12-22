import org.gradle.api.artifacts.VersionCatalogsExtension
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.library")
}

// Precompiled script plugins get no generated `libs` accessor — that only exists in
// the consuming build's own scripts. Resolve the catalog explicitly instead.
val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

fun catalogInt(alias: String): Int =
    libs.findVersion(alias).orElseThrow {
        IllegalStateException("Version catalog is missing a '$alias' version.")
    }.requiredVersion.toInt()

kotlin {
    explicitApi()                       // DESIGN §2.1 — no accidental public API

    // Pin the compiler JDK. Without this the build silently uses whatever JDK is on
    // PATH — 21 locally, 17 in CI — so `sourceCompatibility = 11` was being compiled
    // against a different platform API on each. The 11 bytecode target below is
    // unaffected; this only fixes *which* JDK produces it.
    jvmToolchain(21)

    androidTarget {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_11) }
        publishLibraryVariants("release")
    }
    // No iosX64: Compose Multiplatform stopped publishing the Intel-simulator
    // artifacts after 1.11.0-alpha01, so the target cannot resolve `compose.runtime`.
    // Apple-silicon simulators use iosSimulatorArm64; real devices use iosArm64.
    iosArm64()
    iosSimulatorArm64()

    // DESIGN §11.3 — gated, NEVER-PUBLISHED JVM target used only for Skia golden
    // tests. Enable with -Pglint.golden. Keep it out of publishing (see below).
    if (providers.gradleProperty("glint.golden").isPresent) {
        jvm("golden")
    }

    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    applyDefaultHierarchyTemplate()

    sourceSets {
        // DESIGN §0.4 — keep skikoMain even though iOS is currently its only real
        // child. Skia code is not iOS code; adding desktop later is one line here.
        val commonMain by getting
        val skikoMain by creating { dependsOn(commonMain) }
        getByName("iosMain").dependsOn(skikoMain)
        findByName("goldenMain")?.dependsOn(skikoMain)
        // androidMain deliberately NOT in skikoMain — it uses AGSL, not SkSL.

        all {
            languageSettings.optIn("kotlin.RequiresOptIn")
            // The warning is for apps. Inside Glint it would only hide the warnings that matter.
            languageSettings.optIn("dev.glint.compose.core.ExperimentalGlintApi")
        }
    }
}

android {
    compileSdk = catalogInt("androidCompileSdk")
    defaultConfig { minSdk = catalogInt("androidMinSdk") }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

// Safety net for DESIGN §10.5: an accidentally published golden artifact is
// permanent. Fail loudly instead of silently uploading one.
tasks.matching { it.name.startsWith("publish") }.configureEach {
    doFirst {
        require(!providers.gradleProperty("glint.golden").isPresent) {
            "Refusing to publish with -Pglint.golden enabled (unpublished test target)."
        }
    }
}

// `runComposeUiTest` needs a UI host. The iOS simulator and the golden JVM target have one;
// the Android *unit-test* variant does not, so those classes crash there instead of skipping.
// Found by reading the sources, so nobody has to remember to add a new test to a list.
tasks.withType<Test>().matching { it.name.endsWith("UnitTest") }.configureEach {
    fileTree("src/commonTest/kotlin").matching { include("**/*.kt") }
        .filter { "runComposeUiTest" in it.readText() }
        .forEach { exclude("**/${it.nameWithoutExtension}*") }
}
