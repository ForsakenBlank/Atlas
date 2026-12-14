package com.forsakenblank.atlas

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.forsakenblank.atlas.data.CardStyle
import com.forsakenblank.atlas.data.ScoreGame
import com.forsakenblank.atlas.data.Section
import com.forsakenblank.atlas.data.StarterPacks
import com.forsakenblank.atlas.platform.DeviceKind
import com.forsakenblank.atlas.platform.buildAtlasDatabase
import com.forsakenblank.atlas.platform.settingsDataStore
import com.forsakenblank.atlas.ui.AtlasContent
import com.forsakenblank.atlas.util.Score
import com.forsakenblank.atlas.util.ScoreRules
import com.forsakenblank.atlas.util.ScoreState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

// draws Atlas at the window widths it has to look right at, into the folder given with -Patlas.screenshots=...
// it is skipped in a normal test run
class ScreenshotTest {

    private val widths = listOf(400 to 860, 683 to 900, 960 to 1000, 1280 to 1000, 1720 to 1050)

    private class Owner : LifecycleOwner, ViewModelStoreOwner {
        private val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry
        override val viewModelStore = ViewModelStore()
    }

    @Test
    fun windowWidths() {
        val out = System.getProperty("atlas.screenshots")
        assumeTrue("set -Patlas.screenshots=folder to draw screenshots", out != null)
        val folder = File(out!!).apply { mkdirs() }
        val shots = listOf<Pair<String, (AtlasApp) -> Unit>>(
            "home" to { app -> app.updateSettings { it.copy(startSection = Section.HOME) } },
            "score" to { app ->
                app.updateSettings { it.copy(startSection = Section.HOME) }
                app.launches.tryEmit(Launch.SCORE)
            },
            "track" to { app -> app.updateSettings { it.copy(startSection = Section.TRACK) } },
            "tools" to { app -> app.updateSettings { it.copy(startSection = Section.TOOLS) } },
            "notes" to { app -> app.updateSettings { it.copy(startSection = Section.NOTES, cardStyle = CardStyle.GLASS) } },
            "board" to { app -> app.updateSettings { it.copy(startSection = Section.TASKS, taskView = "board", tabs = listOf(Section.HOME, Section.TASKS, Section.MONEY, Section.TRACK)) } },
            "money" to { app -> app.updateSettings { it.copy(startSection = Section.MONEY, tabs = listOf(Section.HOME, Section.TASKS, Section.MONEY, Section.TRACK)) } },
        )
        for ((name, setUp) in shots) {
            for ((w, h) in widths) {
                val app = sampleApp()
                setUp(app)
                Thread.sleep(800)
                draw(app, w, h, File(folder, "$name-$w.png"))
                app.database.close()
            }
        }
    }

    private fun sampleApp(): AtlasApp = runBlocking {
        val dir = Files.createTempDirectory("atlas-shot").toFile()
        val app = AtlasApp(TestPlatform("Test PC", DeviceKind.PC), buildAtlasDatabase(dir), settingsDataStore(dir))
        withContext(Dispatchers.IO) {
            app.settingsStore.update { it.copy(onboarded = true, userName = "Sam") }
            StarterPacks.take(3).forEach { app.repository.addStarterPack(it) }
            app.repository.quickAddTask("Buy milk")
            var state = ScoreState(
                players = listOf("Sam", "Alex", "Jo", "Priya").mapIndexed { i, n -> Score.newPlayer(i, n) },
                rules = ScoreRules(target = 100),
            )
            listOf(12L, 7L, 21L, 3L, 9L, 15L).forEachIndexed { i, d -> state = Score.add(state, state.players[i % 4].id, d) }
            val id = app.repository.saveScoreGame(ScoreGame(name = "Card night", json = Score.encode(state)))
            app.settingsStore.update { it.copy(lastScoreGame = id) }
        }
        app.settingsStore.settings.first()
        app
    }

    // navigation wants the main thread, so every frame is drawn there and the waiting happens off it
    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        javax.swing.SwingUtilities.invokeAndWait { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    private fun draw(app: AtlasApp, width: Int, height: Int, file: File) {
        val owner = onMain { Owner() }
        val scene = onMain {
            ImageComposeScene(width, height, Density(1f), coroutineContext = Dispatchers.Main) {
                CompositionLocalProvider(LocalLifecycleOwner provides owner, LocalViewModelStoreOwner provides owner) {
                    AtlasContent(app)
                }
            }
        }
        var time = 0L
        // a few frames with real time between them, so the database answers and animations settle
        repeat(40) {
            onMain { scene.render(time) }
            time += 50_000_000L
            Thread.sleep(40)
        }
        val image = onMain { scene.render(time) }
        file.writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        onMain { scene.close() }
    }
}
