plugins {
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinAndroid) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.bcv)
    alias(libs.plugins.dokka)
    alias(libs.plugins.mavenPublish) apply false
}

// Binary compatibility validator — see DESIGN §10.4.
// Non-published modules must never contribute to the public ABI dump.
apiValidation {
    ignoredProjects.addAll(listOf("demo", "shared", "android", "glint"))
    @OptIn(kotlinx.validation.ExperimentalBCVApi::class)
    klib { enabled = true }   // covers the iOS ABI, not just the JVM
}
