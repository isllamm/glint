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
include(":glint-shader")
include(":glint-loading")
include(":glint-interaction")
include(":glint-surface")
include(":glint-background")
include(":glint-text")
include(":glint-particles")
include(":glint-sensors")     // not part of the aggregator, an app has to ask for it

// --- Not published -------------------------------------------------------------
include(":demo:shared")
include(":demo:android")

// Both draw with the golden target, so they exist only when it does (-Pglint.golden).
if (providers.gradleProperty("glint.golden").isPresent) {
    include(":tools:checks") // what every effect must pass, used by the goldenTest source sets
    include(":tools:previews") // renders the README animations from the library's own code
}
