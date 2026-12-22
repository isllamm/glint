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
            api(libs.compose.foundation) // InteractionSource is part of the public API
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.compose.ui.test)
        }
    }
}

android { namespace = "dev.glint.compose.interaction" }
