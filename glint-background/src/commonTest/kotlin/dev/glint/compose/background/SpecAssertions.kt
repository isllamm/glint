/*
 * Copyright 2026 The Glint Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package dev.glint.compose.background

import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Effects are compared by their spec. A field that is missing from the hand-written `equals` means
 * that changing it does nothing on the screen, and no other test would notice.
 */
internal fun <T> assertEveryFieldCounts(
    base: T,
    same: T,
    changed: Map<String, T>,
) {
    assertEquals(base, same)
    assertEquals(base.hashCode(), same.hashCode())
    assertEquals(base.toString(), same.toString())
    assertNotEquals<Any?>(base, "not a spec")
    for ((field, spec) in changed) {
        assertNotEquals(base, spec, "equals ignores '$field'")
        assertNotEquals(base.hashCode(), spec.hashCode(), "hashCode ignores '$field'")
        assertTrue("$field=" in base.toString(), "toString leaves out '$field'")
    }
}

/** Bad values must fail where the caller wrote them, with a message that names the parameter. */
internal fun assertRejects(parameter: String, block: () -> Unit) {
    val message = assertFailsWith<IllegalArgumentException> { block() }.message.orEmpty()
    assertTrue(message.startsWith(parameter), "the message should start with '$parameter', was: $message")
}

internal val BadPeriods: List<Duration> = listOf(Duration.ZERO, (-1).milliseconds, Duration.INFINITE)

internal val BadFractions: List<Float> = listOf(-0.01f, 1.01f, Float.NaN, Float.POSITIVE_INFINITY)
