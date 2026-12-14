package com.forsakenblank.atlas.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// three widths Atlas lays itself out for. a phone, half a 1920 monitor and anything wider
enum class WindowClass { COMPACT, MEDIUM, EXPANDED }

fun windowClassFor(width: Dp): WindowClass = when {
    width < 600.dp -> WindowClass.COMPACT
    width < 1000.dp -> WindowClass.MEDIUM
    else -> WindowClass.EXPANDED
}

val LocalWindowClass = staticCompositionLocalOf { WindowClass.COMPACT }

// what the global shortcuts and the command palette can ask the open page to do
class ShellActions {
    // the page on screen says what Ctrl+N makes there
    var newItem by mutableStateOf<(() -> Unit)?>(null)
    var newItemLabel by mutableStateOf<String?>(null)

    // and what Ctrl+F searches, when it has its own search box
    var find by mutableStateOf<(() -> Unit)?>(null)

    var palette by mutableStateOf(false)
    var quickLog by mutableStateOf(false)
    var quickAdd by mutableStateOf<String?>(null) // the text it opens with, null while closed
}

val LocalShellActions = staticCompositionLocalOf { ShellActions() }

// a page registers what Ctrl+N does while it is showing
@Composable
fun RegisterNewItem(label: String, action: () -> Unit) {
    val shell = LocalShellActions.current
    val latest by rememberUpdatedState(action)
    DisposableEffect(shell, label) {
        val handler = { latest() }
        shell.newItem = handler
        shell.newItemLabel = label
        onDispose {
            if (shell.newItem === handler) {
                shell.newItem = null
                shell.newItemLabel = null
            }
        }
    }
}

@Composable
fun RegisterFind(action: () -> Unit) {
    val shell = LocalShellActions.current
    val latest by rememberUpdatedState(action)
    DisposableEffect(shell) {
        val handler = { latest() }
        shell.find = handler
        onDispose { if (shell.find === handler) shell.find = null }
    }
}
