package com.forsakenblank.atlas.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

// the bundled fonts are app assets under fonts/, one file per weight
@Composable
fun bundledFontFamily(file: String): FontFamily {
    val assets = LocalContext.current.assets
    return remember(file) {
        FontFamily(BUNDLED_WEIGHTS.map { weight -> Font("fonts/$file-$weight.ttf", assets, FontWeight(weight)) })
    }
}

val BUNDLED_WEIGHTS = listOf(400, 500, 600, 700)
