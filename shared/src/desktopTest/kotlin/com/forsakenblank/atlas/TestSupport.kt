package com.forsakenblank.atlas

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import com.forsakenblank.atlas.data.Countdown
import com.forsakenblank.atlas.data.CountdownKind
import com.forsakenblank.atlas.data.Event
import com.forsakenblank.atlas.data.ItemType
import com.forsakenblank.atlas.data.MoneyAccount
import com.forsakenblank.atlas.data.MoneyEntry
import com.forsakenblank.atlas.data.MoneyQuick
import com.forsakenblank.atlas.data.Repeat
import com.forsakenblank.atlas.data.StarterPacks
import com.forsakenblank.atlas.data.Subject
import com.forsakenblank.atlas.data.Task
import com.forsakenblank.atlas.data.Term
import com.forsakenblank.atlas.data.TimetableSlot
import com.forsakenblank.atlas.data.TrackerKind
import com.forsakenblank.atlas.platform.DeviceKind
import com.forsakenblank.atlas.platform.FileReader
import com.forsakenblank.atlas.platform.FileWriter
import com.forsakenblank.atlas.platform.Platform
import com.forsakenblank.atlas.platform.ReminderHost
import com.forsakenblank.atlas.platform.buildAtlasDatabase
import com.forsakenblank.atlas.platform.settingsDataStore
import com.forsakenblank.atlas.sync.ClientStep
import com.forsakenblank.atlas.util.Reminder
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

// a phone or pc with nothing behind it, for tests
class TestPlatform(override val deviceName: String, override val kind: DeviceKind) : Platform {
    override val hasWallpaperColours = false
    override fun elapsedMillis() = System.nanoTime() / 1_000_000
    override fun vibrate(millis: Long) = Unit
    override fun share(subject: String?, text: String): String? = null
    override val reminders = object : ReminderHost {
        override fun allowed() = true
        override fun canAsk() = false
        override fun openSettings() = Unit
        override fun sendTest() = Unit
        override suspend fun schedule(planned: List<Reminder>, enabled: Boolean) = Unit

        @Composable
        override fun rememberPermissionRequest(onResult: (Boolean) -> Unit): () -> Unit = {}
    }

    @Composable
    override fun wallpaperColours(dark: Boolean): ColorScheme? = null

    @Composable
    override fun BackHandler(enabled: Boolean, onBack: () -> Unit) = Unit

    @Composable
    override fun KeepScreenOn(on: Boolean) = Unit

    @Composable
    override fun rememberSaveFile(mimeType: String, onPicked: (FileWriter?) -> Unit): (String) -> Unit = {}

    @Composable
    override fun rememberOpenFile(onPicked: (FileReader?) -> Unit): () -> Unit = {}

    @Composable
    override fun rememberOpenBytes(extensions: List<String>, onPicked: (ByteArray?, String?) -> Unit): () -> Unit = {}

    override val appDir: java.io.File = java.nio.file.Files.createTempDirectory("atlas-test").toFile()
}
