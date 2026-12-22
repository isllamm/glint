package dev.glint.demo

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.glint.compose.core.ExperimentalGlintApi
import dev.glint.compose.core.LocalMotionPreference
import dev.glint.compose.core.MotionPreference
import dev.glint.compose.shader.LocalShaderSupport
import dev.glint.compose.shader.ShaderSupport
import dev.glint.demo.pages.BackgroundPages
import dev.glint.demo.pages.GlassPage
import dev.glint.demo.pages.InteractionPages
import dev.glint.demo.pages.LoadingPages
import dev.glint.demo.pages.ParticlePages
import dev.glint.demo.pages.SurfacePages
import dev.glint.demo.pages.TextPages

private val Pages: List<DemoPage> =
    LoadingPages + SurfacePages + GlassPage + BackgroundPages + InteractionPages + TextPages + ParticlePages

/**
 * The demo app: every effect running, and a page for each with a control for every setting.
 *
 * Two switches at the top matter as much as the effects. One shows what phones without shaders
 * draw, the other turns on reduced motion. Nothing should ever disappear or look broken.
 */
@OptIn(ExperimentalGlintApi::class, ExperimentalComposeUiApi::class)
@Composable
fun GlintGallery() {
    var oldAndroid by rememberSaveable { mutableStateOf(false) }
    var lessMotion by rememberSaveable { mutableStateOf(false) }
    var openTitle by rememberSaveable { mutableStateOf<String?>(null) }

    // Effects follow the phone's own motion setting without this. It is only here for the switch.
    val motion = if (lessMotion) MotionPreference(reduceMotion = true) else MotionPreference.Default
    val support = if (oldAndroid) ShaderSupport.Unsupported("switched off in the demo") else LocalShaderSupport.current
    CompositionLocalProvider(LocalMotionPreference provides motion, LocalShaderSupport provides support) {
        MaterialTheme(BrandColors) {
            Surface(Modifier.fillMaxSize()) {
                BackHandler(enabled = openTitle != null) { openTitle = null }
                AnimatedContent(openTitle, transitionSpec = { fadeIn() togetherWith fadeOut() }) { title ->
                    val page = Pages.find { it.title == title }
                    if (page != null) {
                        Page(page) { openTitle = null }
                    } else {
                        Home(
                            oldAndroid = oldAndroid,
                            onOldAndroid = { oldAndroid = it },
                            lessMotion = lessMotion,
                            onLessMotion = { lessMotion = it },
                            onOpen = { openTitle = it.title },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Home(
    oldAndroid: Boolean,
    onOldAndroid: (Boolean) -> Unit,
    lessMotion: Boolean,
    onLessMotion: (Boolean) -> Unit,
    onOpen: (DemoPage) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Glint", style = MaterialTheme.typography.displaySmall)
                Text("${Pages.size} effects, one codebase.", color = Brand.Muted)
                SwitchSetting("Show the look on older Android", oldAndroid, onOldAndroid)
                SwitchSetting("Reduce motion", lessMotion, onLessMotion)
            }
        }
        DemoGroup.entries.forEach { group ->
            val pages = Pages.filter { it.group == group }
            if (pages.isEmpty()) return@forEach
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
            items(pages, key = { it.title }) { Card(it) { onOpen(it) } }
        }
    }
}

@Composable
private fun Card(
    page: DemoPage,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Brand.Surface)
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(20.dp)), Alignment.Center) {
            page.thumbnail(this)
        }
        Text(
            text = page.title,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun Page(
    page: DemoPage,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .safeDrawingPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            text = "‹ All effects",
            color = Brand.Primary,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onBack).padding(8.dp),
        )
        Text(page.title, style = MaterialTheme.typography.headlineMedium)
        Text(page.line, color = Brand.Muted)
        page.content(this)
    }
}

private val BrandColors =
    darkColorScheme(
        primary = Brand.Primary,
        onPrimary = Brand.Ink,
        background = Brand.Ink,
        onBackground = Brand.Text,
        surface = Brand.Ink,
        onSurface = Brand.Text,
        surfaceContainerHighest = Brand.Line,
        outline = Brand.Muted,
    )
