plugins {
    id("glint.kmp")
    id("glint.compose")
    id("glint.lint")
    id("glint.publish")
}

/*
 * The aggregator — DESIGN §4.2, the "one dependency" promise.
 *
 * Everything is `api` so a consumer adding `dev.glint:glint` gets every stable
 * effect with no further wiring. Deliberately excluded, per DESIGN §4.2: heavy or
 * platform-conditional modules (`glint-particles`, `glint-sensors`,
 * `glint-haptics`, `glint-material3`) stay opt-in.
 *
 * This module has no source, on purpose. These dependencies are the entire product.
 * It previously carried a `Glint.VERSION` constant, removed because it was hardcoded
 * to a value that would disagree with `VERSION_NAME` from the first tagged release,
 * and because `const val` is inlined into consumers at compile time — so it would keep
 * reporting whatever they compiled against even after upgrading. A version constant
 * that can lie is worse than none.
 *
 * Having no public API is also what makes this module's entry in
 * `apiValidation.ignoredProjects` honest rather than a published ABI going unchecked.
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
