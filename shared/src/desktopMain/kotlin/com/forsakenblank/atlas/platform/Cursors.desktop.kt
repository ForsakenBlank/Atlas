package com.forsakenblank.atlas.platform

import androidx.compose.ui.input.pointer.PointerIcon
import java.awt.Cursor

// the arrows shown over something that can be dragged to resize
fun resizeCursor(horizontal: Boolean): PointerIcon =
    PointerIcon(Cursor(if (horizontal) Cursor.E_RESIZE_CURSOR else Cursor.N_RESIZE_CURSOR))
