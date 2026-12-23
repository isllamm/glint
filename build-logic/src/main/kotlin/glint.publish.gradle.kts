plugins { id("com.vanniktech.maven.publish") }

// Coordinates, POM, signing and Central Portal handling all come from
// gradle.properties + CI secrets. DESIGN §10.5.
mavenPublishing {
    publishToMavenCentral()
    // Only `publish.yml` has the key. Without this check, `publishToMavenLocal` would fail for everyone else as
    // soon as the version is a release. Maven Central refuses unsigned files, so nothing unsigned can get out.
    if (!providers.gradleProperty("signingInMemoryKey").orNull.isNullOrBlank()) signAllPublications()
}
