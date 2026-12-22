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
            api(projects.glintShader)
            implementation(libs.compose.foundation)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.compose.ui.test)
        }
    }
}

android { namespace = "dev.glint.compose.background" }
