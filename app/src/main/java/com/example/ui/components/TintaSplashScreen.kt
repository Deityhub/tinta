package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TintaSplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val onBg = MaterialTheme.colorScheme.onBackground
    val onBgMuted = MaterialTheme.colorScheme.onSurfaceVariant

    val auraProgress = remember { Animatable(0f) }
    val pillarProgress = remember { Animatable(0f) }
    val chevronProgress = remember { Animatable(0f) }
    val haloProgress = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val textOffsetY = remember { Animatable(18f) }
    val exitAlpha = remember { Animatable(1f) }
    val exitScale = remember { Animatable(1f) }
    val shimmerSweep = remember { Animatable(-0.5f) }

    LaunchedEffect(Unit) {
        launch {
            auraProgress.animateTo(1f, tween(durationMillis = 850, easing = FastOutSlowInEasing))
        }
        launch {
            pillarProgress.animateTo(1f, tween(durationMillis = 480, easing = FastOutSlowInEasing))
        }
        launch {
            delay(140L)
            chevronProgress.animateTo(1f, tween(durationMillis = 520, easing = FastOutSlowInEasing))
        }
        launch {
            delay(200L)
            haloProgress.animateTo(1f, tween(durationMillis = 780, easing = FastOutSlowInEasing))
        }
        launch {
            delay(300L)
            launch {
                textAlpha.animateTo(1f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
            }
            launch {
                textOffsetY.animateTo(
                    0f,
                    spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            }
        }
        launch {
            delay(420L)
            shimmerSweep.animateTo(1.5f, tween(durationMillis = 750, easing = LinearEasing))
        }

        delay(1250L)
        launch {
            exitScale.animateTo(1.06f, tween(durationMillis = 360, easing = FastOutSlowInEasing))
        }
        exitAlpha.animateTo(0f, tween(durationMillis = 360, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .alpha(exitAlpha.value)
            .background(bgColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished,
            )
            .testTag("splash_screen"),
    ) {
        // Atmospheric refracted prism aura behind the mark
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.45f
            val maxR = minOf(w, h) * 0.72f
            val a = auraProgress.value

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = 0.28f * a),
                        primary.copy(alpha = 0.08f * a),
                        Color.Transparent,
                    ),
                    center = Offset(cx - w * 0.14f, cy - h * 0.06f),
                    radius = maxR * (0.65f + 0.35f * a),
                ),
                center = Offset(cx - w * 0.14f, cy - h * 0.06f),
                radius = maxR * (0.65f + 0.35f * a),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tertiary.copy(alpha = 0.22f * a),
                        secondary.copy(alpha = 0.07f * a),
                        Color.Transparent,
                    ),
                    center = Offset(cx + w * 0.16f, cy + h * 0.05f),
                    radius = maxR * (0.55f + 0.35f * a),
                ),
                center = Offset(cx + w * 0.16f, cy + h * 0.05f),
                radius = maxR * (0.55f + 0.35f * a),
            )

            // Subtle expanding glass refraction ring
            if (haloProgress.value > 0f && haloProgress.value < 1f) {
                val ringRadius = (46.dp.toPx()) + haloProgress.value * (110.dp.toPx())
                drawCircle(
                    color = primary.copy(alpha = (1f - haloProgress.value) * 0.34f),
                    radius = ringRadius,
                    center = Offset(cx, h * 0.455f),
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .scale(exitScale.value)
                .offset(y = (-24).dp),
        ) {
            // Animated Tinta sculpted ribbon fold monogram
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(104.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Soft circular glass container halo
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                primary.copy(alpha = 0.16f * pillarProgress.value),
                                tertiary.copy(alpha = 0.14f * chevronProgress.value),
                            ),
                        ),
                        radius = w * 0.46f * (0.85f + 0.15f * pillarProgress.value),
                    )
                    drawCircle(
                        color = onBg.copy(alpha = 0.08f * pillarProgress.value),
                        radius = w * 0.46f * (0.85f + 0.15f * pillarProgress.value),
                        style = Stroke(width = 1.dp.toPx()),
                    )

                    // First diagonal silk fold sweeps upward
                    val pillarP = pillarProgress.value.coerceIn(0f, 1f)
                    if (pillarP > 0.02f) {
                        val backFold = Path().apply {
                            moveTo(w * 0.25f, h * 0.62f)
                            lineTo(w * 0.60f, h * 0.24f)
                        }
                        val backMeasure = PathMeasure().apply { setPath(backFold, false) }
                        val animatedBack = Path()
                        backMeasure.getSegment(0f, backMeasure.length * pillarP, animatedBack, true)
                        drawPath(
                            path = animatedBack,
                            brush = Brush.linearGradient(
                                colors = listOf(primary, primary.copy(alpha = 0.88f), secondary),
                                start = Offset(w * 0.25f, h * 0.62f),
                                end = Offset(w * 0.60f, h * 0.24f),
                            ),
                            style = Stroke(
                                width = w * 0.145f,
                                cap = StrokeCap.Round,
                            ),
                        )
                    }

                    // Front sculpted ink-ribbon fold & drop sweeps in with PathMeasure
                    val chevP = chevronProgress.value.coerceIn(0f, 1f)
                    if (chevP > 0.02f) {
                        val fullWing = Path().apply {
                            moveTo(w * 0.36f, h * 0.75f)
                            lineTo(w * 0.74f, h * 0.32f)
                            quadraticTo(w * 0.80f, h * 0.56f, w * 0.66f, h * 0.73f)
                        }
                        val measure = PathMeasure().apply { setPath(fullWing, false) }
                        val animatedWing = Path()
                        measure.getSegment(0f, measure.length * chevP, animatedWing, true)
                        drawPath(
                            path = animatedWing,
                            brush = Brush.linearGradient(
                                colors = listOf(secondary, tertiary, secondary),
                                start = Offset(w * 0.36f, h * 0.75f),
                                end = Offset(w * 0.76f, h * 0.32f),
                            ),
                            style = Stroke(
                                width = w * 0.14f,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .alpha(textAlpha.value)
                    .offset { IntOffset(0, textOffsetY.value.dp.roundToPx()) },
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 36.sp,
                    letterSpacing = (-0.5).sp,
                    color = onBg,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "COLOR CRAFTED FOR YOUR SCREEN",
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 2.4.sp,
                    color = onBgMuted,
                )
                Spacer(modifier = Modifier.height(22.dp))
                // Sleek traveling prism accent bar
                Box(
                    modifier = Modifier
                        .width(88.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(onBg.copy(alpha = 0.08f)),
                ) {
                    val s = shimmerSweep.value
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    primary,
                                    tertiary,
                                    Color.Transparent,
                                ),
                                startX = size.width * (s - 0.45f),
                                endX = size.width * (s + 0.45f),
                            ),
                        )
                    }
                }
            }
        }
    }
}
