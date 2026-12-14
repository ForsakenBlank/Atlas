package com.forsakenblank.atlas.desktop

import kotlinx.coroutines.launch

import kotlinx.coroutines.flow.first

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.forsakenblank.atlas.AtlasApp
import com.forsakenblank.atlas.platform.buildAtlasDatabase
import com.forsakenblank.atlas.platform.settingsDataStore
import com.forsakenblank.atlas.ui.AtlasContent
import com.forsakenblank.atlas.ui.AtlasThemed
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import java.awt.Dimension
import java.awt.Toolkit
import java.io.File
import java.io.RandomAccessFile
import javax.swing.JOptionPane
import kotlin.system.exitProcess

fun main() {
    setWindowClass()
    val dataDir = dataDir()
    if (!holdSingleInstanceLock(dataDir)) {
        JOptionPane.showMessageDialog(null, "Atlas is already open.", "Atlas", JOptionPane.INFORMATION_MESSAGE)
        exitProcess(0)
    }

    val platform = DesktopPlatform(dataDir)
    val app = AtlasApp(platform, buildAtlasDatabase(dataDir), settingsDataStore(dataDir))
    platform.reminders.onNewDay = { app.rescheduleReminders() }
    // a tracker reminder is skipped once today's goal is met, and pops up in the corner with a Log button
    platform.reminders.deliver = { reminder ->
        val settings = app.settingsStore.settings.first()
        val trackerId = reminder.trackerId
        if (trackerId == null) {
            platform.reminders.show(reminder.title, reminder.text)
        } else {
            val summary = com.forsakenblank.atlas.ui.track.todaySummaries(app.repository).first().firstOrNull { it.id == trackerId }
            if (summary != null && !summary.goalMet) {
                if (settings.luminescentPopups) {
                    platform.showPopup(
                        com.forsakenblank.atlas.platform.CornerPopup(
                            title = reminder.title,
                            body = summary.todayLabel(),
                            action = "Log",
                            onAction = { app.appScope.launch { app.repository.tap(trackerId) } },
                            color = reminder.color,
                        ),
                    )
                }
                if (settings.systemNotifications || !settings.luminescentPopups) platform.reminders.show(reminder.title, reminder.text)
            }
        }
    }
    app.start()

    // first time on a scaled hyprland monitor the interface and the window both start at the monitor's size
    val firstScale = if (File(dataDir, "window.json").exists()) null else Hyprland.suggestedScale()
    firstScale?.let { scale -> app.updateSettings { it.copy(uiScale = scale) } }
    val saved = WindowMemory.load(dataDir).let { window ->
        if (firstScale == null) window else window.copy(width = window.width * firstScale, height = window.height * firstScale)
    }

    application {
        val state = rememberWindowState(
            size = DpSize(saved.width.dp, saved.height.dp),
            position = if (saved.x != null && saved.y != null) WindowPosition(saved.x.dp, saved.y.dp) else WindowPosition.PlatformDefault,
        )

        // the app icon setting picks the colours of the window and taskbar icon
        val settings by app.settings.collectAsState()
        val iconFile = "atlas-${settings?.appIcon?.file ?: "dark"}.png"

        val native = settings?.nativeTitleBar ?: false
        // the frame can not change on an open window, so switching it opens the window again
        key(native) {
            Window(
                onCloseRequest = {
                    WindowMemory.save(dataDir, state)
                    exitApplication()
                },
                state = state,
                title = "Atlas",
                icon = painterResource(iconFile),
                undecorated = !native,
                // escape and the mouse back button work like the phone's back gesture
                onPreviewKeyEvent = { event ->
                    event.type == KeyEventType.KeyDown && event.key == Key.Escape && platform.back.handle()
                },
            ) {
                window.minimumSize = Dimension(360, 520)
                platform.back.watchMouse(window)
                Box(Modifier.fillMaxSize()) {
                    AtlasContent(
                        app,
                        titleBar = if (native) null else {
                            {
                                TitleBar(state, "Atlas", onJump = { app.launches.tryEmit(com.forsakenblank.atlas.Launch.PALETTE) }, onClose = {
                                    WindowMemory.save(dataDir, state)
                                    exitApplication()
                                })
                            }
                        },
                    )
                    if (!native) ResizeEdges(window, state)
                }
            }
        }

        // notes and sheets opened in a window of their own
        platform.windows.toList().forEach { (route, title) ->
            key(route) {
                Window(
                    onCloseRequest = { platform.windows.removeAll { it.first == route } },
                    title = "$title - Atlas",
                    icon = painterResource(iconFile),
                    state = rememberWindowState(size = DpSize(560.dp, 720.dp)),
                ) {
                    window.minimumSize = Dimension(360, 400)
                    AtlasContent(app, detachedRoute = route)
                }
            }
        }

        // tracker reminders and finished timers pop up in the bottom right corner, Luminescent style
        platform.popups.toList().forEachIndexed { index, popup ->
            key(popup) {
                val screen = Toolkit.getDefaultToolkit().screenSize
                Window(
                    onCloseRequest = { platform.popups.remove(popup) },
                    title = popup.title,
                    undecorated = true,
                    transparent = true,
                    alwaysOnTop = true,
                    focusable = false,
                    resizable = false,
                    state = rememberWindowState(
                        size = DpSize(360.dp, 150.dp),
                        position = WindowPosition((screen.width - 380).dp, (screen.height - 200 - index * 160).dp),
                    ),
                ) {
                    AtlasThemed(app) { CornerPopupCard(popup) { platform.popups.remove(popup) } }
                }
            }
        }

        if (isWindows()) WindowsTray(platform, onOpen = { state.isMinimized = false }, onQuit = {
            WindowMemory.save(dataDir, state)
            exitApplication()
        })
    }
}

// on linux every window gets a class name, hyprland rules and app launchers match against it
private fun setWindowClass() {
    if (isWindows()) return
    runCatching {
        val toolkit = Toolkit.getDefaultToolkit()
        val field = toolkit.javaClass.getDeclaredField("awtAppClassName")
        field.isAccessible = true
        field.set(toolkit, "atlas")
    }
}

// the same places Luminescent uses, so nothing ends up next to the program itself
fun dataDir(): File {
    val dir = if (isWindows()) {
        File(System.getenv("LOCALAPPDATA") ?: (System.getProperty("user.home") + "\\AppData\\Local"), "Atlas")
    } else {
        val xdg = System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() } ?: (System.getProperty("user.home") + "/.local/share")
        File(xdg, "atlas")
    }
    dir.mkdirs()
    return dir
}

// two copies writing the same database would trip over each other
private var instanceLock: Any? = null

private fun holdSingleInstanceLock(dataDir: File): Boolean {
    val channel = RandomAccessFile(File(dataDir, ".lock"), "rw").channel
    val lock = runCatching { channel.tryLock() }.getOrNull() ?: return false
    instanceLock = lock
    return true
}

fun isWindows(): Boolean = System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)
