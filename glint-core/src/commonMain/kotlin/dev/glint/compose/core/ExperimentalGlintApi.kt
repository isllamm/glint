package dev.glint.compose.core

/**
 * Marks API that may change or be removed without a major version bump.
 *
 * DESIGN §10.5: nothing graduates to stable in under one minor release. Use this
 * liberally — *stable* is a promise kept for years.
 */
@RequiresOptIn(
    level = RequiresOptIn.Level.WARNING,
    message = "This Glint API is experimental and may change without notice.",
)
@Retention(AnnotationRetention.BINARY)
@Target(
    AnnotationTarget.CLASS,
    AnnotationTarget.FUNCTION,
    AnnotationTarget.PROPERTY,
    AnnotationTarget.TYPEALIAS,
)
public annotation class ExperimentalGlintApi
