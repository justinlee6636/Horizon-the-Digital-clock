package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class SamiOrbMood {
    IDLE,
    WAKE_LISTENING,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR
}

@Composable
fun SamiOrbFace(
    mood: SamiOrbMood,
    voiceRms: Float = 0f,
    size: Dp = 132.dp,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "samiOrbAnim")

    val phaseSlow by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "samiPhaseSlow"
    )

    val phaseFast by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "samiPhaseFast"
    )

    val breathe by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "samiBreathe"
    )

    val speakWave by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "samiSpeakWave"
    )

    // Natural cute blinking loop
    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(mood) {
        while (true) {
            delay(if (mood == SamiOrbMood.THINKING) 2200L else 3600L)
            isBlinking = true
            delay(135L)
            isBlinking = false
        }
    }

    val targetEnergy = when (mood) {
        SamiOrbMood.IDLE -> 0.16f + 0.08f * breathe
        SamiOrbMood.WAKE_LISTENING -> 0.34f + 0.16f * breathe
        SamiOrbMood.LISTENING -> (0.48f + voiceRms * 0.52f).coerceIn(0.45f, 1.0f)
        SamiOrbMood.THINKING -> 0.65f + 0.22f * breathe
        SamiOrbMood.SPEAKING -> 0.68f + 0.28f * ((sin(speakWave) + 1f) * 0.5f)
        SamiOrbMood.ERROR -> 0.30f
    }

    val energy by animateFloatAsState(
        targetValue = targetEnergy,
        animationSpec = spring(stiffness = 280f),
        label = "samiEnergy"
    )

    val scaleBoost by animateFloatAsState(
        targetValue = when (mood) {
            SamiOrbMood.LISTENING -> 1f + voiceRms * 0.09f
            SamiOrbMood.SPEAKING -> 1.03f + 0.04f * sin(speakWave)
            SamiOrbMood.THINKING -> 1.02f + 0.02f * breathe
            else -> 1f + 0.018f * breathe
        },
        animationSpec = spring(stiffness = 300f),
        label = "samiScale"
    )

    val blinkFactor by animateFloatAsState(
        targetValue = if (isBlinking) 0.14f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "samiBlink"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseRadius = (this.size.minDimension / 2f) * 0.72f * scaleBoost

            // 1. Siri-like outer atmospheric halo & ripples
            val haloColorA = when (mood) {
                SamiOrbMood.ERROR -> Color(0xFFEF4444)
                SamiOrbMood.SPEAKING -> Color(0xFF34D399)
                SamiOrbMood.THINKING -> Color(0xFFA78BFA)
                else -> Color(0xFF38BDF8)
            }
            val haloColorB = when (mood) {
                SamiOrbMood.ERROR -> Color(0xFFF97316)
                SamiOrbMood.SPEAKING -> Color(0xFF38BDF8)
                SamiOrbMood.THINKING -> Color(0xFFF472B6)
                else -> Color(0xFFA855F7)
            }

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        haloColorA.copy(alpha = 0.44f * energy),
                        haloColorB.copy(alpha = 0.20f * energy),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * (1.42f + 0.18f * energy)
                ),
                radius = baseRadius * (1.42f + 0.18f * energy),
                center = center
            )

            // Active listening/speaking ring pulse
            if (mood == SamiOrbMood.LISTENING || mood == SamiOrbMood.SPEAKING || mood == SamiOrbMood.WAKE_LISTENING) {
                val ringRadius = baseRadius * (1.06f + 0.18f * energy)
                drawCircle(
                    color = haloColorA.copy(alpha = 0.38f * energy),
                    radius = ringRadius,
                    center = center,
                    style = Stroke(width = (baseRadius * 0.045f).coerceAtLeast(1.5f))
                )
            }

            // 2. Deep realistic glass sphere body
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1A2952),
                        Color(0xFF0D1633),
                        Color(0xFF050A1B)
                    ),
                    center = Offset(center.x - baseRadius * 0.18f, center.y - baseRadius * 0.2f),
                    radius = baseRadius * 1.15f
                ),
                radius = baseRadius,
                center = center
            )

            // 3. Siri-like swirling iridescent fluid ribbons clipped inside sphere
            val sphereClip = Path().apply {
                addOval(
                    androidx.compose.ui.geometry.Rect(
                        left = center.x - baseRadius,
                        top = center.y - baseRadius,
                        right = center.x + baseRadius,
                        bottom = center.y + baseRadius
                    )
                )
            }

            clipPath(sphereClip) {
                // Cyan / Mint ribbon
                rotate(degrees = phaseSlow, pivot = center) {
                    drawOval(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF00F5D4).copy(alpha = 0.62f * (0.65f + 0.35f * energy)),
                                Color(0xFF38BDF8).copy(alpha = 0.55f),
                                Color.Transparent
                            ),
                            start = Offset(center.x - baseRadius, center.y - baseRadius * 0.5f),
                            end = Offset(center.x + baseRadius, center.y + baseRadius * 0.7f)
                        ),
                        topLeft = Offset(
                            center.x - baseRadius * (1.05f + 0.15f * energy),
                            center.y - baseRadius * 0.58f
                        ),
                        size = Size(
                            baseRadius * 2.15f,
                            baseRadius * (1.15f + 0.25f * energy)
                        ),
                        blendMode = BlendMode.Screen
                    )
                }

                // Magenta / Violet ribbon
                rotate(degrees = phaseFast, pivot = center) {
                    drawOval(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFC084FC).copy(alpha = 0.65f),
                                Color(0xFFF472B6).copy(alpha = 0.52f * (0.6f + 0.4f * energy)),
                                Color.Transparent
                            ),
                            start = Offset(center.x + baseRadius * 0.8f, center.y - baseRadius * 0.7f),
                            end = Offset(center.x - baseRadius * 0.8f, center.y + baseRadius * 0.8f)
                        ),
                        topLeft = Offset(
                            center.x - baseRadius * 0.95f,
                            center.y - baseRadius * (0.50f + 0.15f * energy)
                        ),
                        size = Size(
                            baseRadius * 1.95f,
                            baseRadius * (1.08f + 0.22f * energy)
                        ),
                        blendMode = BlendMode.Screen
                    )
                }

                // Warm Golden Solar ribbon
                rotate(degrees = phaseSlow * 0.7f + 45f, pivot = center) {
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFBBF24).copy(alpha = 0.42f * (0.5f + 0.5f * energy)),
                                Color.Transparent
                            ),
                            center = Offset(center.x + baseRadius * 0.28f, center.y + baseRadius * 0.35f),
                            radius = baseRadius * 0.95f
                        ),
                        topLeft = Offset(center.x - baseRadius * 0.7f, center.y - baseRadius * 0.2f),
                        size = Size(baseRadius * 1.6f, baseRadius * 1.2f),
                        blendMode = BlendMode.Screen
                    )
                }

                // Glossy top-left 3D glass specular reflection
                drawOval(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.45f),
                            Color.White.copy(alpha = 0.05f),
                            Color.Transparent
                        )
                    ),
                    topLeft = Offset(center.x - baseRadius * 0.62f, center.y - baseRadius * 0.86f),
                    size = Size(baseRadius * 1.24f, baseRadius * 0.68f)
                )
            }

            // Luminous Glass Rim Highlight
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.55f),
                        haloColorA.copy(alpha = 0.45f),
                        haloColorB.copy(alpha = 0.45f)
                    )
                ),
                radius = baseRadius,
                center = center,
                style = Stroke(width = (baseRadius * 0.035f).coerceAtLeast(1.2f))
            )

            // 4. Cute Expressive Face inside the glowing orb
            val eyeOffsetX = baseRadius * 0.27f
            val lookShiftX = when (mood) {
                SamiOrbMood.THINKING -> cos(speakWave * 0.6f) * (baseRadius * 0.07f)
                else -> 0f
            }
            val eyeCenterY = center.y - baseRadius * 0.07f
            val eyeWidth = baseRadius * 0.16f
            val eyeHeightBase = baseRadius * when (mood) {
                SamiOrbMood.LISTENING -> 0.26f
                SamiOrbMood.WAKE_LISTENING -> 0.23f
                else -> 0.21f
            }
            val eyeHeight = (eyeHeightBase * blinkFactor).coerceAtLeast(baseRadius * 0.03f)

            val eyeColor = Color.White.copy(alpha = 0.96f)

            if (mood == SamiOrbMood.SPEAKING) {
                // Cute happy curved eyes (^ ^) while speaking
                val eyeStroke = Stroke(width = (baseRadius * 0.065f).coerceAtLeast(2f), cap = StrokeCap.Round)
                listOf(-1f, 1f).forEach { side ->
                    val ex = center.x + side * eyeOffsetX
                    val arcPath = Path().apply {
                        moveTo(ex - eyeWidth * 0.6f, eyeCenterY + eyeHeightBase * 0.15f)
                        quadraticTo(
                            ex,
                            eyeCenterY - eyeHeightBase * 0.55f,
                            ex + eyeWidth * 0.6f,
                            eyeCenterY + eyeHeightBase * 0.15f
                        )
                    }
                    drawPath(arcPath, color = eyeColor, style = eyeStroke)
                }
            } else {
                // Soft glowing capsule eyes with tiny catchlights
                listOf(-1f, 1f).forEach { side ->
                    val ex = center.x + side * eyeOffsetX + lookShiftX
                    drawRoundRect(
                        color = eyeColor,
                        topLeft = Offset(ex - eyeWidth / 2f, eyeCenterY - eyeHeight / 2f),
                        size = Size(eyeWidth, eyeHeight),
                        cornerRadius = CornerRadius(eyeWidth / 2f, eyeWidth / 2f)
                    )
                    if (blinkFactor > 0.6f && baseRadius >= 22f) {
                        drawCircle(
                            color = Color(0xFFBAE6FD),
                            radius = eyeWidth * 0.18f,
                            center = Offset(ex - eyeWidth * 0.14f, eyeCenterY - eyeHeight * 0.18f)
                        )
                    }
                }
            }

            // Cute expressive mouth / reactive Siri voice wave
            val mouthY = center.y + baseRadius * 0.24f
            val mouthStroke = Stroke(width = (baseRadius * 0.055f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
            when (mood) {
                SamiOrbMood.SPEAKING, SamiOrbMood.LISTENING -> {
                    val waveAmp = if (mood == SamiOrbMood.SPEAKING) {
                        baseRadius * (0.09f + 0.06f * sin(speakWave * 2f))
                    } else {
                        baseRadius * (0.04f + 0.11f * voiceRms)
                    }
                    val mouthPath = Path().apply {
                        val halfW = baseRadius * 0.23f
                        moveTo(center.x - halfW, mouthY)
                        cubicTo(
                            center.x - halfW * 0.4f,
                            mouthY - waveAmp,
                            center.x + halfW * 0.4f,
                            mouthY + waveAmp,
                            center.x + halfW,
                            mouthY
                        )
                    }
                    drawPath(mouthPath, color = eyeColor.copy(alpha = 0.92f), style = mouthStroke)
                }

                SamiOrbMood.ERROR -> {
                    val mouthPath = Path().apply {
                        val halfW = baseRadius * 0.14f
                        moveTo(center.x - halfW, mouthY + baseRadius * 0.04f)
                        quadraticTo(center.x, mouthY - baseRadius * 0.05f, center.x + halfW, mouthY + baseRadius * 0.04f)
                    }
                    drawPath(mouthPath, color = eyeColor.copy(alpha = 0.85f), style = mouthStroke)
                }

                else -> {
                    // Gentle friendly smile
                    val smilePath = Path().apply {
                        val halfW = baseRadius * 0.15f
                        moveTo(center.x - halfW, mouthY - baseRadius * 0.02f)
                        quadraticTo(center.x, mouthY + baseRadius * 0.11f, center.x + halfW, mouthY - baseRadius * 0.02f)
                    }
                    drawPath(smilePath, color = eyeColor.copy(alpha = 0.90f), style = mouthStroke)
                }
            }
        }
    }
}
