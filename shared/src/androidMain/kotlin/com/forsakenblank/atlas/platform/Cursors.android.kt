package com.forsakenblank.atlas.platform

import androidx.compose.ui.input.pointer.PointerIcon

// a phone has no pointer to change, a mouse plugged in gets the plain one
fun resizeCursor(horizontal: Boolean): PointerIcon = PointerIcon.Default
