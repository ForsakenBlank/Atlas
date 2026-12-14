package com.forsakenblank.atlas.ui.common

import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.forsakenblank.atlas.platform.DeviceKind
import com.forsakenblank.atlas.platform.platform
import com.forsakenblank.atlas.ui.theme.LocalSettings
import kotlinx.coroutines.delay

@Composable
fun isPc(): Boolean = platform().kind == DeviceKind.PC

// the hand pointer over anything you can click, only the mouse ever sees it
fun Modifier.handCursor(): Modifier = pointerHoverIcon(PointerIcon.Hand)

// buttons and cards sink a touch while pressed
@Composable
fun Modifier.pressScale(source: InteractionSource, pressed: Float = 0.97f): Modifier {
    val isPressed by source.collectIsPressedAsState()
    val still = LocalSettings.current.reduceMotion
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !still) pressed else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

// a right click anywhere in this element, with where it happened inside it
@Composable
fun Modifier.onSecondaryClick(action: (Offset) -> Unit): Modifier {
    val latest by rememberUpdatedState(action)
    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                    val at = event.changes.first().position
                    event.changes.forEach { it.consume() }
                    latest(at)
                }
            }
        }
    }
}

// a click that also knows about right clicks and long presses. on the pc a right click opens the menu where the
// mouse is, on the phone a long press opens it as a sheet from the bottom
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.atlasClickable(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onDoubleClick: (() -> Unit)? = null,
    menu: (() -> Menu)? = null,
    enabled: Boolean = true,
    scaleOnPress: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
): Modifier {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val host = LocalMenuHost.current
    val pc = isPc()
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val longClick = onLongClick ?: if (menu != null) {
        { host.show(menu(), null) }
    } else {
        null
    }
    return this
        .onGloballyPositioned { coords = it }
        .then(
            if (menu != null && enabled) {
                Modifier.onSecondaryClick { at -> host.show(menu(), coords?.takeIf { it.isAttached }?.localToWindow(at)) }
            } else {
                Modifier
            }
        )
        .then(if (scaleOnPress) Modifier.pressScale(source) else Modifier)
        .then(if (enabled && pc) Modifier.handCursor() else Modifier)
        .combinedClickable(
            interactionSource = source,
            indication = LocalIndication.current,
            enabled = enabled,
            onClick = onClick,
            onLongClick = longClick,
            onDoubleClick = onDoubleClick,
        )
}

// just the right click menu, for things that already handle their own taps
@Composable
fun Modifier.contextMenu(menu: () -> Menu): Modifier {
    val host = LocalMenuHost.current
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    return this
        .onGloballyPositioned { coords = it }
        .onSecondaryClick { at -> host.show(menu(), coords?.takeIf { it.isAttached }?.localToWindow(at)) }
}

// tooltips

// an icon inside a button reports its description here, so the button can show it on hover
val LocalIconLabel = compositionLocalOf<MutableState<String?>?> { null }

// keyboard shortcuts named on tooltips, by what the button says it does
fun shortcutFor(label: String?): String? = when (label?.lowercase()) {
    "search" -> "Ctrl+F"
    "settings" -> "Ctrl+,"
    "back" -> "Esc"
    "undo" -> "Ctrl+Z"
    "redo" -> "Ctrl+Y"
    "full screen" -> "F"
    "command palette" -> "Ctrl+K"
    "quick log" -> "Ctrl+L"
    "quick add" -> "Ctrl+Space"
    else -> null
}

@Composable
fun WithTooltip(text: String?, source: InteractionSource, content: @Composable () -> Unit) {
    Box {
        content()
        if (text != null && isPc()) {
            val hovered by source.collectIsHoveredAsState()
            var show by remember { mutableStateOf(false) }
            LaunchedEffect(hovered) {
                if (hovered) {
                    delay(450)
                    show = true
                } else {
                    show = false
                }
            }
            if (show) {
                Popup(popupPositionProvider = BelowAnchor, properties = PopupProperties(focusable = false)) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                        shadowElevation = 4.dp,
                    ) {
                        val shortcut = shortcutFor(text)
                        Text(
                            if (shortcut != null) "$text   $shortcut" else text,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

// under the anchor and centred on it, or above when there is no room below
private object BelowAnchor : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val gap = 6
        val x = (anchorBounds.center.x - popupContentSize.width / 2).coerceIn(4, (windowSize.width - popupContentSize.width - 4).coerceAtLeast(4))
        val below = anchorBounds.bottom + gap
        val y = if (below + popupContentSize.height > windowSize.height) anchorBounds.top - gap - popupContentSize.height else below
        return IntOffset(x, y)
    }
}

// the material buttons with a hand pointer, a small press and, for icon buttons, a tooltip with the shortcut

@Composable
fun IconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
    interactionSource: MutableInteractionSource? = null,
    tooltip: String? = null,
    content: @Composable () -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val label = remember { mutableStateOf<String?>(null) }
    WithTooltip(tooltip ?: label.value, source) {
        androidx.compose.material3.IconButton(
            onClick = onClick,
            modifier = modifier.pressScale(source, 0.88f).then(if (enabled) Modifier.handCursor() else Modifier),
            enabled = enabled,
            colors = colors,
            interactionSource = source,
        ) {
            CompositionLocalProvider(LocalIconLabel provides label) { content() }
        }
    }
}

@Composable
fun FilledTonalIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = IconButtonDefaults.filledShape,
    colors: IconButtonColors = IconButtonDefaults.filledTonalIconButtonColors(),
    interactionSource: MutableInteractionSource? = null,
    tooltip: String? = null,
    content: @Composable () -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val label = remember { mutableStateOf<String?>(null) }
    WithTooltip(tooltip ?: label.value, source) {
        androidx.compose.material3.FilledTonalIconButton(
            onClick = onClick,
            modifier = modifier.pressScale(source, 0.9f).then(if (enabled) Modifier.handCursor() else Modifier),
            enabled = enabled,
            shape = shape,
            colors = colors,
            interactionSource = source,
        ) {
            CompositionLocalProvider(LocalIconLabel provides label) { content() }
        }
    }
}

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    elevation: ButtonElevation? = ButtonDefaults.buttonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    androidx.compose.material3.Button(
        onClick, modifier.pressScale(source).then(if (enabled) Modifier.handCursor() else Modifier),
        enabled, shape, colors, elevation, border, contentPadding, source, content,
    )
}

@Composable
fun FilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.filledTonalShape,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    elevation: ButtonElevation? = ButtonDefaults.filledTonalButtonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    androidx.compose.material3.FilledTonalButton(
        onClick, modifier.pressScale(source).then(if (enabled) Modifier.handCursor() else Modifier),
        enabled, shape, colors, elevation, border, contentPadding, source, content,
    )
}

@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.outlinedShape,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = ButtonDefaults.outlinedButtonBorder(enabled),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    androidx.compose.material3.OutlinedButton(
        onClick, modifier.pressScale(source).then(if (enabled) Modifier.handCursor() else Modifier),
        enabled, shape, colors, elevation, border, contentPadding, source, content,
    )
}

@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.textShape,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    androidx.compose.material3.TextButton(
        onClick, modifier.pressScale(source).then(if (enabled) Modifier.handCursor() else Modifier),
        enabled, shape, colors, elevation, border, contentPadding, source, content,
    )
}

// ctrl click adds one to the selection, shift click takes in everything between it and the last one picked.
// gives back the new selection, or null for a plain click
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun rememberMultiSelect(): (all: List<Long>, id: Long, selected: Set<Long>) -> Set<Long>? {
    val info = androidx.compose.ui.platform.LocalWindowInfo.current
    val anchor = remember { longArrayOf(-1L) }
    return { all, id, selected ->
        val keys = info.keyboardModifiers
        when {
            keys.isShiftPressed && anchor[0] >= 0 && anchor[0] in all -> {
                val a = all.indexOf(anchor[0])
                val b = all.indexOf(id)
                selected + all.subList(minOf(a, b), maxOf(a, b) + 1)
            }
            keys.isCtrlPressed || keys.isMetaPressed -> {
                anchor[0] = id
                if (id in selected) selected - id else selected + id
            }
            else -> {
                anchor[0] = id
                null
            }
        }
    }
}
