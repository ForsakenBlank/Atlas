package com.forsakenblank.atlas.ui.shell

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.forsakenblank.atlas.data.BackgroundKind
import com.forsakenblank.atlas.platform.decodeImage
import com.forsakenblank.atlas.ui.common.atlasApp
import com.forsakenblank.atlas.ui.theme.LocalSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

const val BACKGROUND_FILE = "background-picture"

fun backgroundFile(dir: File) = File(dir, BACKGROUND_FILE)

// true when something is drawn behind the pages, so they leave their own background off
@Composable
fun hasBackdrop(): Boolean {
    val s = LocalSettings.current
    return s.background != BackgroundKind.NONE || s.backgroundImage
}

// the picture and the moving background behind every page
@Composable
fun Backdrop(modifier: Modifier = Modifier) {
    val settings = LocalSettings.current
    val app = atlasApp()
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (settings.backgroundImage) {
            var image by remember { mutableStateOf<ImageBitmap?>(null) }
            LaunchedEffect(settings.backgroundImage, app.backgroundVersion.value) {
                image = withContext(Dispatchers.IO) {
                    backgroundFile(app.platform.appDir).takeIf { it.exists() }?.readBytes()?.let(::decodeImage)
                }
            }
            image?.let {
                Image(
                    bitmap = it,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().blur(settings.backgroundBlur.dp),
                )
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = settings.backgroundDim.coerceIn(0f, 0.95f))))
            }
        }
        if (!settings.reduceMotion || settings.background == BackgroundKind.STARFIELD) {
            when (settings.background) {
                BackgroundKind.NONE -> Unit
                BackgroundKind.MESH -> MeshDrift(settings.backgroundIntensity)
                BackgroundKind.AURORA -> Aurora(settings.backgroundIntensity)
                BackgroundKind.STARFIELD -> Starfield(settings.backgroundIntensity, still = settings.reduceMotion)
            }
        }
    }
}

// soft blobs of the theme's colours drifting slowly
@Composable
private fun MeshDrift(intensity: Float) {
    val colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.secondary)
    val t by rememberInfiniteTransition(label = "mesh").animateFloat(0f, 1f, infiniteRepeatable(tween(40_000, easing = LinearEasing)), label = "t")
    Canvas(Modifier.fillMaxSize()) {
        val a = 0.10f + intensity * 0.25f
        colors.forEachIndexed { i, c ->
            val phase = (t + i / 3f) * 2 * PI.toFloat()
            val center = Offset(
                size.width * (0.5f + 0.35f * cos(phase + i)),
                size.height * (0.5f + 0.35f * sin(phase * 0.8f + i * 2)),
            )
            val radius = size.maxDimension * (0.45f + 0.1f * sin(phase * 1.3f))
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = a), Color.Transparent), center, radius), radius, center)
        }
    }
}

// curtains of light swaying near the top
@Composable
private fun Aurora(intensity: Float) {
    val c1 = MaterialTheme.colorScheme.primary
    val c2 = MaterialTheme.colorScheme.tertiary
    val t by rememberInfiniteTransition(label = "aurora").animateFloat(0f, 1f, infiniteRepeatable(tween(18_000, easing = LinearEasing), RepeatMode.Reverse), label = "t")
    Canvas(Modifier.fillMaxSize()) {
        val a = 0.08f + intensity * 0.22f
        for (band in 0 until 4) {
            val shift = sin((t * 2 + band * 0.7f) * PI.toFloat()) * size.width * 0.12f
            val top = size.height * (0.05f + band * 0.06f)
            drawRect(
                Brush.verticalGradient(listOf(Color.Transparent, (if (band % 2 == 0) c1 else c2).copy(alpha = a), Color.Transparent), startY = top, endY = top + size.height * 0.45f),
                topLeft = Offset(shift - size.width * 0.1f + band * size.width * 0.05f, top),
                size = androidx.compose.ui.geometry.Size(size.width * 1.2f, size.height * 0.45f),
            )
        }
    }
}

// slowly twinkling stars
@Composable
private fun Starfield(intensity: Float, still: Boolean) {
    val stars = remember { List(160) { Triple(Random.nextFloat(), Random.nextFloat(), Random.nextFloat()) } }
    val color = MaterialTheme.colorScheme.onBackground
    val t by rememberInfiniteTransition(label = "stars").animateFloat(0f, 1f, infiniteRepeatable(tween(6_000, easing = LinearEasing)), label = "t")
    Canvas(Modifier.fillMaxSize()) {
        stars.forEach { (x, y, s) ->
            val twinkle = if (still) 0.7f else 0.5f + 0.5f * sin((t + s) * 2 * PI.toFloat())
            drawCircle(color.copy(alpha = (0.15f + intensity * 0.6f) * twinkle * (0.4f + s * 0.6f)), radius = 0.8f + s * 1.8f, center = Offset(x * size.width, y * size.height))
        }
    }
}
