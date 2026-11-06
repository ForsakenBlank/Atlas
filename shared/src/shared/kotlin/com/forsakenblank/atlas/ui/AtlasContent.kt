package com.forsakenblank.atlas.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.forsakenblank.atlas.AtlasApp
import com.forsakenblank.atlas.LocalAtlas
import com.forsakenblank.atlas.ui.onboarding.WelcomeScreen
import com.forsakenblank.atlas.ui.theme.AtlasTheme

// the whole app, the phone and the pc both just drop this into their window. the pc can put its own title bar
// on top, and a second window shows one page on its own
@Composable
fun AtlasContent(app: AtlasApp, titleBar: (@Composable () -> Unit)? = null, detachedRoute: String? = null) {
    AtlasThemed(app) {
        val settings = com.forsakenblank.atlas.ui.theme.LocalSettings.current
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                titleBar?.invoke()
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    when {
                        detachedRoute != null -> DetachedPage(detachedRoute)
                        settings.onboarded -> AtlasRoot()
                        else -> WelcomeScreen(onDone = {})
                    }
                }
            }
        }
    }
}

// the theme and the app handed down, for anything drawn in a window of its own
@Composable
fun AtlasThemed(app: AtlasApp, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAtlas provides app) {
        // nothing is drawn until settings load, so the wrong theme never flashes up
        val settings by app.settings.collectAsStateWithLifecycle()
        val current = settings ?: return@CompositionLocalProvider
        AtlasTheme(current) { content() }
    }
}
