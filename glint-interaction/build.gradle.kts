plugins {
    id("glint.kmp")
    id("glint.compose")
    id("glint.lint")
    id("glint.publish")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.glintCore)
            implementation(libs.compose.foundation)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.compose.ui.test)
        }
    }
}

android { namespace = "dev.glint.compose.interaction" }

// Same constraint as glint-loading: `runComposeUiTest` needs a UI host, which the Android
// unit-test variant does not have. These run on the iOS simulator (DESIGN §11.2).
tasks.withType<Test>().configureEach {
    exclude("**/PressScaleTest*")
}
