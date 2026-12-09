package com.example.avatar

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AnimationQuality
import com.example.data.AvatarView
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonRuby
import com.example.ui.theme.ImperialGold
import com.example.ui.theme.ObsidianBlack
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class AvatarPresenceState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

private data class EmberSeed(
    val xFraction: Float,
    val yPhase: Float,
    val radiusDp: Float,
    val speedFactor: Float,
    val isCrimson: Boolean
)

@Composable
fun MyraAvatarStage(
    avatarView: AvatarView,
    presenceState: AvatarPresenceState,
    speechAmplitude: Float,
    micAmplitude: Float,
    animationQuality: AnimationQuality,
    onCycleAvatarView: (AvatarView) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val infiniteTransition = rememberInfiniteTransition(label = "myra_life_loop")

    // Breathing rhythm (chest & gentle float)
    val breathPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath_phase"
    )

    // Arcane halo rotation for thinking & ambient glow
    val haloAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "halo_angle"
    )

    // Ember float progress
    val emberProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ember_progress"
    )

    // Natural eye blinking cycle
    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(Random.nextLong(2900L, 4800L))
            isBlinking = true
            delay(130L)
            isBlinking = false
            if (Random.nextFloat() < 0.25f) {
                delay(160L)
                isBlinking = true
                delay(110L)
                isBlinking = false
            }
        }
    }

    val blinkProgress by animateFloatAsState(
        targetValue = if (isBlinking) 1f else 0f,
        animationSpec = tween(durationMillis = 85),
        label = "blink_progress"
    )

    val smoothedSpeechAmp by animateFloatAsState(
        targetValue = if (presenceState == AvatarPresenceState.SPEAKING) speechAmplitude else 0f,
        animationSpec = tween(durationMillis = 60),
        label = "speech_amp"
    )

    val smoothedMicAmp by animateFloatAsState(
        targetValue = if (presenceState == AvatarPresenceState.LISTENING) micAmplitude else 0f,
        animationSpec = tween(durationMillis = 70),
        label = "mic_amp"
    )

    // Smooth 3D rotation between Front (0°), Side (42°), and Back (180°)
    val targetAngle = when (avatarView) {
        AvatarView.FRONT -> 0f
        AvatarView.SIDE -> 28f
        AvatarView.BACK -> 180f
    }
    val animatedRotationY by animateFloatAsState(
        targetValue = targetAngle,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessLow
        ),
        label = "avatar_3d_rotation"
    )

    val embers = remember(animationQuality) {
        val rnd = Random(42)
        List(animationQuality.particleCount) { idx ->
            EmberSeed(
                xFraction = rnd.nextFloat(),
                yPhase = rnd.nextFloat(),
                radiusDp = 1.4f + rnd.nextFloat() * 2.4f,
                speedFactor = 0.6f + rnd.nextFloat() * 0.8f,
                isCrimson = idx % 4 == 0
            )
        }
    }

    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier = modifier
            .pointerInput(avatarView) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccumulator = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        dragAccumulator += dragAmount
                    },
                    onDragEnd = {
                        if (dragAccumulator > 65f) {
                            val prev = when (avatarView) {
                                AvatarView.FRONT -> AvatarView.BACK
                                AvatarView.SIDE -> AvatarView.FRONT
                                AvatarView.BACK -> AvatarView.SIDE
                            }
                            onCycleAvatarView(prev)
                        } else if (dragAccumulator < -65f) {
                            val next = when (avatarView) {
                                AvatarView.FRONT -> AvatarView.SIDE
                                AvatarView.SIDE -> AvatarView.BACK
                                AvatarView.BACK -> AvatarView.FRONT
                            }
                            onCycleAvatarView(next)
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // 1. Background Arcane Halo, Voice Spectrum & Floating Embers
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.43f)
            val baseRadius = minOf(size.width, size.height) * 0.36f
            val activeEnergy = when (presenceState) {
                AvatarPresenceState.SPEAKING -> 0.25f + smoothedSpeechAmp * 0.75f
                AvatarPresenceState.LISTENING -> 0.2f + smoothedMicAmp * 0.8f
                AvatarPresenceState.THINKING -> 0.45f
                AvatarPresenceState.IDLE -> 0.08f + breathPhase * 0.06f
            }

            // Soft radial dark-fantasy aura behind MYRA
            val auraColor = when (presenceState) {
                AvatarPresenceState.LISTENING -> CrimsonRuby
                AvatarPresenceState.SPEAKING -> ImperialGold
                AvatarPresenceState.THINKING -> ChampagneGold
                AvatarPresenceState.IDLE -> ImperialGold
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        auraColor.copy(alpha = 0.24f * activeEnergy + 0.08f),
                        ImperialGold.copy(alpha = 0.09f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * (1.35f + activeEnergy * 0.35f)
                ),
                radius = baseRadius * (1.35f + activeEnergy * 0.35f),
                center = center
            )

            // Rotating arcane ring
            val ringRadius = baseRadius * (0.98f + activeEnergy * 0.14f)
            drawArc(
                color = ImperialGold.copy(alpha = 0.28f + activeEnergy * 0.35f),
                startAngle = haloAngle,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
                size = Size(ringRadius * 2f, ringRadius * 2f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = CrimsonRuby.copy(alpha = 0.22f + activeEnergy * 0.4f),
                startAngle = haloAngle + 180f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(center.x - ringRadius * 1.08f, center.y - ringRadius * 1.08f),
                size = Size(ringRadius * 2.16f, ringRadius * 2.16f),
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
            )

            // Live voice waveform bars radiating softly during speaking or listening
            if (presenceState == AvatarPresenceState.SPEAKING || presenceState == AvatarPresenceState.LISTENING) {
                val barCount = 32
                val waveEnergy = if (presenceState == AvatarPresenceState.SPEAKING) smoothedSpeechAmp else smoothedMicAmp
                val waveColor = if (presenceState == AvatarPresenceState.LISTENING) CrimsonRuby else ChampagneGold
                for (i in 0 until barCount) {
                    val angleRad = ((i.toFloat() / barCount) * 2.0 * PI) + (haloAngle * PI / 180.0)
                    val harmonic = sin(i * 1.7 + emberProgress * 12.0).toFloat() * 0.5f + 0.5f
                    val barLen = (6.dp.toPx()) + (waveEnergy * harmonic * 24.dp.toPx())
                    val rStart = ringRadius * 1.12f
                    val rEnd = rStart + barLen
                    drawLine(
                        color = waveColor.copy(alpha = 0.35f + waveEnergy * 0.5f),
                        start = Offset(
                            center.x + (cos(angleRad) * rStart).toFloat(),
                            center.y + (sin(angleRad) * rStart).toFloat()
                        ),
                        end = Offset(
                            center.x + (cos(angleRad) * rEnd).toFloat(),
                            center.y + (sin(angleRad) * rEnd).toFloat()
                        ),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Ambient golden/crimson floating embers
            embers.forEach { seed ->
                val yProg = (seed.yPhase - emberProgress * seed.speedFactor).let {
                    if (it < 0f) it + 1f else it
                }
                val xDrift = sin((yProg * 2f * PI).toFloat() + seed.xFraction * 6f) * 14.dp.toPx()
                val pos = Offset(
                    x = seed.xFraction * size.width + xDrift,
                    y = yProg * size.height
                )
                val alpha = sin(yProg * PI).toFloat().coerceIn(0f, 1f) * 0.55f
                drawCircle(
                    color = (if (seed.isCrimson) CrimsonRuby else ImperialGold).copy(alpha = alpha),
                    radius = seed.radiusDp.dp.toPx(),
                    center = pos
                )
            }
        }

        // 2. 3D-Rotated Breathing MYRA Character Frame
        val isShowingBack = animatedRotationY > 90f
        val effectiveDrawable = when {
            isShowingBack -> R.drawable.img_myra_back
            animatedRotationY > 14f -> R.drawable.img_myra_side
            else -> R.drawable.img_myra_front
        }

        val breathingScaleY = 1f + (breathPhase * 0.015f) + (smoothedSpeechAmp * 0.012f)
        val breathingOffsetY = with(density) { ((-4f * breathPhase) - (smoothedSpeechAmp * 2.5f)).dp.toPx() }
        val localRotY = if (isShowingBack) animatedRotationY - 180f else animatedRotationY

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .graphicsLayer {
                    rotationY = localRotY
                    cameraDistance = 14f * density.density
                    scaleY = breathingScaleY
                    scaleX = 1f + (breathPhase * 0.006f)
                    translationY = breathingOffsetY
                }
                .clip(RoundedCornerShape(28.dp)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = effectiveDrawable),
                contentDescription = "MYRA AI ${avatarView.label} view",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Subtle dark-fantasy vignette so MYRA blends seamlessly into the Obsidian stage
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to ObsidianBlack.copy(alpha = 0.25f),
                        0.2f to Color.Transparent,
                        0.68f to Color.Transparent,
                        1.0f to ObsidianBlack.copy(alpha = 0.96f)
                    )
                )

                // Facial Micro-Animation Layer (visible on Front / Side views)
                if (!isShowingBack) {
                    val isSide = animatedRotationY > 14f
                    val eyeCenterY = size.height * if (isSide) 0.378f else 0.365f
                    val leftEyeX = size.width * if (isSide) 0.42f else 0.435f
                    val rightEyeX = size.width * if (isSide) 0.535f else 0.575f

                    // Natural blinking eyelid overlay
                    if (blinkProgress > 0.05f) {
                        val lidThickness = (4.5.dp.toPx()) * blinkProgress
                        val eyeSpan = 16.dp.toPx()
                        listOf(leftEyeX, rightEyeX).forEach { ex ->
                            val path = Path().apply {
                                moveTo(ex - eyeSpan, eyeCenterY)
                                quadraticTo(
                                    ex,
                                    eyeCenterY + lidThickness * 1.4f,
                                    ex + eyeSpan,
                                    eyeCenterY
                                )
                            }
                            drawPath(
                                path = path,
                                color = Color(0xFF2B1F24).copy(alpha = 0.78f * blinkProgress),
                                style = Stroke(width = lidThickness, cap = StrokeCap.Round)
                            )
                        }
                    }

                    // Voice lip-sync resonance indicator around mouth during real PCM playback
                    if (smoothedSpeechAmp > 0.04f) {
                        val mouthX = size.width * if (isSide) 0.455f else 0.502f
                        val mouthY = size.height * if (isSide) 0.452f else 0.442f
                        val mouthOpen = (2.dp.toPx()) + (smoothedSpeechAmp * 6.5.dp.toPx())
                        val mouthWidth = 10.dp.toPx() + smoothedSpeechAmp * 4.dp.toPx()

                        drawOval(
                            color = Color(0xFF9E3A47).copy(alpha = 0.45f * smoothedSpeechAmp),
                            topLeft = Offset(mouthX - mouthWidth * 0.5f, mouthY - mouthOpen * 0.4f),
                            size = Size(mouthWidth, mouthOpen)
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    ChampagneGold.copy(alpha = 0.28f * smoothedSpeechAmp),
                                    Color.Transparent
                                ),
                                center = Offset(mouthX, mouthY),
                                radius = 26.dp.toPx()
                            ),
                            radius = 26.dp.toPx(),
                            center = Offset(mouthX, mouthY)
                        )
                    }
                }
            }
        }
    }
}
