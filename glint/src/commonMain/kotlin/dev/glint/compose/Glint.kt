package dev.glint.compose

/**
 * Marker for the aggregator artifact. This module contains no logic — it exists so
 * that a single `dev.glint:glint` dependency pulls in every stable effect module
 * (DESIGN §4.2).
 */
public object Glint {
    public const val VERSION: String = "0.1.0-SNAPSHOT"
}
