plugins { id("io.gitlab.arturbosch.detekt") }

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
