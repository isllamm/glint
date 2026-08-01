plugins {
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

// DESIGN §5.10 — surface stability regressions instead of discovering them in a
// profiler. Inspect build/compose-reports/*-classes.txt: every public *Spec must
// be reported as stable.
composeCompiler {
    reportsDestination.set(layout.buildDirectory.dir("compose-reports"))
    metricsDestination.set(layout.buildDirectory.dir("compose-metrics"))
}
