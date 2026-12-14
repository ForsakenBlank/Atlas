package com.forsakenblank.atlas.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font

// the bundled fonts sit on the classpath under fonts/, one file per weight
@Composable
fun bundledFontFamily(file: String): FontFamily = remember(file) {
    FontFamily(BUNDLED_WEIGHTS.map { weight -> Font("fonts/$file-$weight.ttf", FontWeight(weight)) })
}

val BUNDLED_WEIGHTS = listOf(400, 500, 600, 700)
