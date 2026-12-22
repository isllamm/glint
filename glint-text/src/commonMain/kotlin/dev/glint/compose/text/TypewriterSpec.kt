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
package dev.glint.compose.text

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import dev.glint.compose.core.InternalGlintApi
import dev.glint.compose.core.requireValidPeriod
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * How [TypewriterText] types.
 *
 * @param perCharacter the time one character takes. The rhythm varies a little around it, with a
 *   short rest after a comma and a longer one after a sentence.
 * @param cursor whether a cursor shows where the typing is.
 * @param cursorColor the color of the cursor. [Color.Unspecified] takes the color of the text.
 * @param keepCursor false lets the cursor blink a few times after the last character and then fade
 *   away. True leaves it standing there.
 */
@Immutable
public class TypewriterSpec(
    public val perCharacter: Duration = 45.milliseconds,
    public val cursor: Boolean = true,
    public val cursorColor: Color = Color.Unspecified,
    public val keepCursor: Boolean = false,
) {
    init {
        @OptIn(InternalGlintApi::class)
        requireValidPeriod(perCharacter, "perCharacter")
    }

    public fun copy(
        perCharacter: Duration = this.perCharacter,
        cursor: Boolean = this.cursor,
        cursorColor: Color = this.cursorColor,
        keepCursor: Boolean = this.keepCursor,
    ): TypewriterSpec =
        TypewriterSpec(
            perCharacter = perCharacter,
            cursor = cursor,
            cursorColor = cursorColor,
            keepCursor = keepCursor,
        )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TypewriterSpec) return false
        return perCharacter == other.perCharacter &&
            cursor == other.cursor &&
            cursorColor == other.cursorColor &&
            keepCursor == other.keepCursor
    }

    override fun hashCode(): Int {
        var result = perCharacter.hashCode()
        result = 31 * result + cursor.hashCode()
        result = 31 * result + cursorColor.hashCode()
        result = 31 * result + keepCursor.hashCode()
        return result
    }

    override fun toString(): String =
        "TypewriterSpec(perCharacter=$perCharacter, cursor=$cursor, cursorColor=$cursorColor, " +
            "keepCursor=$keepCursor)"
}
