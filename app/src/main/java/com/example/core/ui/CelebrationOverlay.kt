package com.example.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.core.audio.SoundEffectsManager
import com.example.core.event.CelebrationBus
import com.example.core.event.CelebrationEvent
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.withFrameNanos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val color: Color,
    val size: Float,
    var rotation: Float,
    val rotationSpeed: Float,
    val isRibbon: Boolean,
    var alpha: Float = 1.0f
)

private val Palette = listOf(
    Color(0xFFFFD700), // Gold
    Color(0xFF00E5FF), // Cyan
    Color(0xFFD500F9), // Neon Purple
    Color(0xFFFF1744), // Crimson
    Color(0xFF00E676), // Emerald
    Color(0xFFFF6D00), // Bright Orange
    Color(0xFF2979FF)  // Electric Blue
)

@Composable
fun CelebrationOverlay(
    modifier: Modifier = Modifier,
    autoStart: Boolean = false,
    habitName: String = "",
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current

    val widthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val heightPx = with(density) { configuration.screenHeightDp.dp.toPx() }

    var isCelebrating by remember { mutableStateOf(false) }
    var frameSignal by remember { mutableLongStateOf(0L) }
    val particles = remember { mutableListOf<Particle>() }

    fun spawnParticles() {
        particles.clear()
        val count = 140
        val rnd = Random(System.currentTimeMillis())
        val safeW = if (widthPx > 0f) widthPx else 1080f
        val safeH = if (heightPx > 0f) heightPx else 1920f

        for (i in 0 until count) {
            val startX = rnd.nextFloat() * safeW
            val startY = safeH * 0.70f + (rnd.nextFloat() * safeH * 0.25f)
            val angleRad = (rnd.nextDouble(-155.0, -25.0)) * (Math.PI / 180.0)
            val speed = (safeH * 0.020f) + (rnd.nextFloat() * safeH * 0.040f)

            particles.add(
                Particle(
                    x = startX,
                    y = startY,
                    vx = (speed * cos(angleRad)).toFloat(),
                    vy = (speed * sin(angleRad)).toFloat(),
                    color = Palette[rnd.nextInt(Palette.size)],
                    size = (safeW * 0.018f) + (rnd.nextFloat() * safeW * 0.024f),
                    rotation = rnd.nextFloat() * 360f,
                    rotationSpeed = -20f + (rnd.nextFloat() * 40f),
                    isRibbon = rnd.nextBoolean(),
                    alpha = 1.0f
                )
            )
        }
        isCelebrating = true
    }

    LaunchedEffect(autoStart) {
        if (autoStart) {
            spawnParticles()
        }
    }

    LaunchedEffect(Unit) {
        CelebrationBus.events.collectLatest { event ->
            when (event) {
                is CelebrationEvent.TaskCompleted -> {
                    SoundEffectsManager.playApplause(context)
                }
                is CelebrationEvent.HabitCompleted -> {
                    SoundEffectsManager.playApplause(context)
                    spawnParticles()
                }
            }
        }
    }

    LaunchedEffect(isCelebrating) {
        if (!isCelebrating) return@LaunchedEffect
        var lastTime = withFrameNanos { it }
        val durationNanos = 3_800_000_000L // 3.8 seconds
        val startTime = lastTime

        val safeH = if (heightPx > 0f) heightPx else 1920f
        val gravity = safeH * 0.012f
        val drag = 0.985f

        while (isCelebrating) {
            val currentTime = withFrameNanos { it }
            val dt = ((currentTime - lastTime) / 1_000_000_000f).coerceAtMost(0.05f)
            val totalElapsed = currentTime - startTime
            lastTime = currentTime

            var aliveCount = 0
            for (p in particles) {
                p.x += p.vx
                p.y += p.vy
                p.vx *= drag
                p.vy = (p.vy + gravity * dt) * drag
                p.rotation += p.rotationSpeed
                p.alpha = (1.0f - (totalElapsed.toFloat() / durationNanos.toFloat())).coerceIn(0.0f, 1.0f)
                if (p.alpha > 0f) aliveCount++
            }

            // State update binds Canvas invalidation to frame updates
            frameSignal = currentTime

            if (totalElapsed >= durationNanos || aliveCount == 0) {
                isCelebrating = false
                particles.clear()
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        content()

        if (isCelebrating && particles.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                @Suppress("UNUSED_VARIABLE")
                val drawTick = frameSignal

                for (p in particles) {
                    if (p.alpha > 0f) {
                        withTransform({
                            translate(left = p.x, top = p.y)
                            rotate(degrees = p.rotation, pivot = Offset.Zero)
                        }) {
                            val colorWithAlpha = p.color.copy(alpha = p.alpha)
                            if (p.isRibbon) {
                                drawRect(
                                    color = colorWithAlpha,
                                    topLeft = Offset(-p.size / 2f, -p.size / 4f),
                                    size = Size(p.size * 1.8f, p.size / 2.2f)
                                )
                            } else {
                                drawCircle(
                                    color = colorWithAlpha,
                                    radius = p.size / 2f,
                                    center = Offset.Zero
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
