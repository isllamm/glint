plugins {
    id("glint.kmp")
    id("glint.compose")
    id("glint.publish")
}

/**
 * The aggregator — DESIGN §4.2, the "one dependency" promise.
 *
 * Everything is `api` so a consumer adding `dev.glint:glint` gets every stable
 * effect with no further wiring. Deliberately excluded, per DESIGN §4.2: heavy or
 * platform-conditional modules (`glint-particles`, `glint-sensors`,
 * `glint-haptics`, `glint-material3`) stay opt-in.
 */
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.glintCore)
            api(projects.glintLoading)
            api(projects.glintInteraction)
        }
    }
}

android { namespace = "dev.glint.compose" }
