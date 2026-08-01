plugins { `kotlin-dsl` }

dependencies {
    implementation(libs.kotlin.gradlePlugin)
    implementation(libs.kotlin.composeCompilerGradlePlugin)
    implementation(libs.compose.gradlePlugin)
    implementation(libs.android.gradlePlugin)
    implementation(libs.detekt.gradlePlugin)
    implementation(libs.mavenPublish.gradlePlugin)
    implementation(libs.spotless.gradlePlugin)
}
