package com.example.ui.theme

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AppVisualStyle
import kotlinx.coroutines.delay

object ArzipkuMotionSpecs {
    val QuickSpring = spring<Float>(
        dampingRatio = 0.65f,
        stiffness = Spring.StiffnessMedium
    )

    val SnappySpring = spring<Float>(
        dampingRatio = 0.72f,
        stiffness = Spring.StiffnessMediumLow
    )

    val SoftClaySpring = spring<Float>(
        dampingRatio = 0.52f,
        stiffness = Spring.StiffnessMediumLow
    )

    val NeoCrispSpring = spring<Float>(
        dampingRatio = 0.85f,
        stiffness = Spring.StiffnessHigh
    )

    val ColorTween = tween<Color>(
        durationMillis = 220,
        easing = FastOutSlowInEasing
    )

    const val DURATION_FAST = 180
    const val DURATION_NORMAL = 240
    const val DURATION_EXPAND = 260
}

/**
 * Tactile press animation adapted to the active [AppVisualStyle]:
 * - Material: crisp scale down
 * - Claymorphism: soft squishy spring
 * - Neo-Brutalism: mechanical press down-right into its shadow
 */
fun Modifier.tactilePressMotion(
    isPressed: Boolean,
    style: AppVisualStyle,
    enabled: Boolean = true,
    neoShiftDp: Float = 2.5f
): Modifier = composed {
    val active = isPressed && enabled
    val scaleTarget = when {
        !active -> 1f
        style == AppVisualStyle.CLAYMORPHISM -> 0.955f
        style == AppVisualStyle.NEO_BRUTALISM -> 0.99f
        else -> 0.97f
    }
    val scaleSpec = when (style) {
        AppVisualStyle.CLAYMORPHISM -> ArzipkuMotionSpecs.SoftClaySpring
        AppVisualStyle.NEO_BRUTALISM -> ArzipkuMotionSpecs.NeoCrispSpring
        AppVisualStyle.MATERIAL -> ArzipkuMotionSpecs.QuickSpring
    }
    val scale by animateFloatAsState(
        targetValue = scaleTarget,
        animationSpec = scaleSpec,
        label = "tactileScale"
    )

    val density = LocalDensity.current
    val neoOffsetPx = with(density) { neoShiftDp.dp.toPx() }
    val translationTarget = if (active && style == AppVisualStyle.NEO_BRUTALISM) neoOffsetPx else 0f
    val translation by animateFloatAsState(
        targetValue = translationTarget,
        animationSpec = ArzipkuMotionSpecs.NeoCrispSpring,
        label = "tactileNeoTranslation"
    )

    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        translationX = translation
        translationY = translation
    }
}

/**
 * Gentle ambient vertical float for decorative badges and illustrations.
 */
fun Modifier.ambientFloat(
    enabled: Boolean = true,
    amplitudeDp: Float = 5f,
    durationMillis: Int = 2800
): Modifier = composed {
    if (!enabled) return@composed this
    val transition = rememberInfiniteTransition(label = "ambientFloat")
    val offsetDp by transition.animateFloat(
        initialValue = -amplitudeDp,
        targetValue = amplitudeDp,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambientFloatOffset"
    )
    val density = LocalDensity.current
    this.graphicsLayer {
        translationY = with(density) { offsetDp.dp.toPx() }
    }
}

/**
 * Subtle staggered fade + slide-up entrance capped for fast perceived responsiveness.
 */
@Composable
fun StaggeredEntrance(
    index: Int,
    modifier: Modifier = Modifier,
    staggerMillis: Int = 45,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val delayMs = (index.coerceIn(0, 6) * staggerMillis).toLong()
        if (delayMs > 0L) delay(delayMs)
        visible = true
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(240, easing = FastOutSlowInEasing)) +
            slideInVertically(
                animationSpec = tween(260, easing = FastOutSlowInEasing),
                initialOffsetY = { (it / 5).coerceAtMost(48) }
            ),
        modifier = modifier
    ) {
        content()
    }
}

/**
 * Smooth vertical rolling counter for numeric metrics.
 */
@Composable
fun AnimatedCounterText(
    count: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null
) {
    AnimatedContent(
        targetState = count,
        transitionSpec = {
            if (targetState >= initialState) {
                (slideInVertically(tween(220, easing = FastOutSlowInEasing)) { height -> height / 2 } +
                    fadeIn(tween(180))) togetherWith
                    (slideOutVertically(tween(180)) { height -> -height / 2 } + fadeOut(tween(140)))
            } else {
                (slideInVertically(tween(220, easing = FastOutSlowInEasing)) { height -> -height / 2 } +
                    fadeIn(tween(180))) togetherWith
                    (slideOutVertically(tween(180)) { height -> height / 2 } + fadeOut(tween(140)))
            }
        },
        label = "animatedCounter",
        modifier = modifier
    ) { targetCount ->
        Text(
            text = targetCount.toString(),
            style = style,
            color = color,
            fontWeight = fontWeight
        )
    }
}

/**
 * Sync icon that spins continuously while [isSyncing] is true.
 */
@Composable
fun RotatingSyncIcon(
    isSyncing: Boolean,
    imageVector: ImageVector,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val rotation = if (isSyncing) {
        val infiniteTransition = rememberInfiniteTransition(label = "syncSpin")
        val angle by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 950, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "syncAngle"
        )
        angle
    } else {
        0f
    }

    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.graphicsLayer {
            rotationZ = rotation
        }
    )
}

/**
 * Gently pulsing AI sparkle icon when Gemini AI is actively thinking or streaming.
 */
@Composable
fun PulsingSparkleIcon(
    isActive: Boolean,
    imageVector: ImageVector,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val scale: Float
    val alpha: Float
    if (isActive) {
        val transition = rememberInfiniteTransition(label = "sparklePulse")
        val s by transition.animateFloat(
            initialValue = 0.90f,
            targetValue = 1.18f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sparkleScale"
        )
        val a by transition.animateFloat(
            initialValue = 0.65f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sparkleAlpha"
        )
        scale = s
        alpha = a
    } else {
        scale = 1f
        alpha = 1f
    }

    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = tint.copy(alpha = tint.alpha * alpha),
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    )
}
