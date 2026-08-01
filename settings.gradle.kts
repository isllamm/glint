@file:Suppress("UnstableApiUsage")

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

// NOT "glint": the aggregator module is `:glint`, and type-safe project accessors
// generate one getter per project *plus* one for the root — identical names collide
// and the generated RootProjectAccessor fails to compile. The published aggregator
// artifact id must stay `glint`, so the root build is the one that gets renamed.
rootProject.name = "glint-root"

pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

// --- Published library modules -------------------------------------------------
include(":glint")             // aggregator — the "one dependency" promise
include(":glint-core")
include(":glint-loading")
include(":glint-interaction")

// --- Not published -------------------------------------------------------------
include(":demo:shared")
include(":demo:android")
