plugins {
    id("glint.kmp")
    id("glint.compose")
    id("glint.lint")
    id("glint.publish")
}

/*
 * The aggregator — DESIGN §4.2, the "one dependency" promise.
 *
 * Everything is `api` so a consumer adding `io.github.isllamm:glint` gets every stable
 * effect with no further wiring. Unused effects cost nothing: R8 and the iOS linker drop them.
 * Modules that need a permission, a sensor or another library (`glint-sensors`,
 * `glint-haptics`, `glint-material3`) will stay opt-in (DESIGN §4.2).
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
            api(projects.glintShader)
            api(projects.glintLoading)
            api(projects.glintInteraction)
            api(projects.glintSurface)
            api(projects.glintBackground)
            api(projects.glintText)
            api(projects.glintParticles)
        }
    }
}

android { namespace = "dev.glint.compose" }
