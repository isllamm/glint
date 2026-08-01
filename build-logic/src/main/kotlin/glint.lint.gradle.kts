import org.gradle.api.artifacts.VersionCatalogsExtension

plugins {
    id("io.gitlab.arturbosch.detekt")
    id("com.diffplug.spotless")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
val ktlintVersion = libs.findVersion("ktlint").get().requiredVersion

detekt {
    parallel = true
    buildUponDefaultConfig = true
    config.setFrom(rootProject.file("config/detekt/detekt.yml"))
    // DESIGN §10.4 — KMP needs the metadata source set analysed for common code.
    source.setFrom(
        "src/commonMain/kotlin",
        "src/androidMain/kotlin",
        "src/iosMain/kotlin",
        "src/skikoMain/kotlin",
        "src/commonTest/kotlin",
    )
}

// DESIGN §10.1 ("enforce per-file headers with Spotless") and §10.4. An Apache-2.0
// library with a NOTICE file and no source headers is an inconsistency a first-time
// contributor will copy. Everything reported here is auto-fixable: `./gradlew
// spotlessApply`. ktlint reads .editorconfig, which already disables function-naming
// so @Composable PascalCase passes.
spotless {
    kotlin {
        target("src/**/*.kt")
        ktlint(ktlintVersion).setEditorConfigPath(rootProject.file(".editorconfig"))
        licenseHeaderFile(rootProject.file("config/spotless/copyright.txt"))
    }
    kotlinGradle {
        target("*.gradle.kts")
        ktlint(ktlintVersion).setEditorConfigPath(rootProject.file(".editorconfig"))
    }
}
