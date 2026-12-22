package dev.glint.demo.pages

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.surface.DisintegrateDefaults
import dev.glint.compose.surface.DisintegrateSpec
import dev.glint.compose.surface.disintegrate
import dev.glint.demo.Brand

private class Message(val text: String, val mine: Boolean, val picture: Boolean = false)

private val Chat =
    listOf(
        Message("Look what was in the pack!", mine = true),
        Message("The card", mine = true, picture = true),
        Message("No way. Swap it?", mine = false),
        Message("Never!", mine = true),
    )

/** A chat where a tap deletes a message. A new [round] brings all of them back. */
@Composable
internal fun DeletableChat(spec: DisintegrateSpec, round: Int) {
    val messages = remember(round) { mutableStateListOf(*Chat.toTypedArray()) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(messages, key = { "$round ${it.text}" }) { message ->
            // Every row gets its own seed, so two rows never fall apart in the same way.
            val ownSpec = spec.copy(seed = spec.seed + Chat.indexOf(message))
            DeletableMessage(message, ownSpec, Modifier.animateItem()) { messages.remove(message) }
        }
    }
}

@OptIn(ExperimentalGlintApi::class)
@Composable
private fun DeletableMessage(
    message: Message,
    spec: DisintegrateSpec,
    modifier: Modifier,
    onGone: () -> Unit,
) {
    var deleted by remember { mutableStateOf(false) }
    val gone by animateFloatAsState(
        targetValue = if (deleted) 1f else 0f,
        animationSpec = DisintegrateDefaults.Timing,
        finishedListener = { onGone() },
    )
    Box(modifier.fillMaxWidth(), if (message.mine) Alignment.CenterEnd else Alignment.CenterStart) {
        val deletable =
            Modifier
                .disintegrate(spec) { gone }
                .clickable(interactionSource = null, indication = null) { deleted = true }
        if (message.picture) {
            PlanetCard(110.dp, deletable)
        } else {
            Text(
                message.text,
                deletable
                    .background(if (message.mine) Color(0xFF3D4BC8) else Brand.Line, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                Color.White,
            )
        }
    }
}
