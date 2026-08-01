plugins { id("com.vanniktech.maven.publish") }

// Coordinates, POM, signing and Central Portal handling all come from
// gradle.properties + CI secrets. DESIGN §10.5.
mavenPublishing {
    publishToMavenCentral()
    signAllPublications()
}
