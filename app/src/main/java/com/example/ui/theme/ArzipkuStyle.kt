package com.example.ui.theme

import android.graphics.BlurMaskFilter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.AppVisualStyle

val LocalAppVisualStyle = staticCompositionLocalOf { AppVisualStyle.MATERIAL }
val LocalIsDarkTheme = staticCompositionLocalOf { false }

object ArzipkuStyleTokens {
    fun cardCornerRadius(style: AppVisualStyle): Dp = when (style) {
        AppVisualStyle.MATERIAL -> 22.dp
        AppVisualStyle.NEO_BRUTALISM -> 6.dp
        AppVisualStyle.CLAYMORPHISM -> 28.dp
    }

    fun smallCornerRadius(style: AppVisualStyle): Dp = when (style) {
        AppVisualStyle.MATERIAL -> 14.dp
        AppVisualStyle.NEO_BRUTALISM -> 4.dp
        AppVisualStyle.CLAYMORPHISM -> 18.dp
    }

    fun pillCornerRadius(style: AppVisualStyle): Dp = when (style) {
        AppVisualStyle.MATERIAL -> 12.dp
        AppVisualStyle.NEO_BRUTALISM -> 4.dp
        AppVisualStyle.CLAYMORPHISM -> 16.dp
    }

    fun neoBorderColor(isDark: Boolean): Color =
        if (isDark) NeoDarkInk else NeoLightInk

    fun borderWidth(style: AppVisualStyle): Dp = when (style) {
        AppVisualStyle.MATERIAL -> 1.dp
        AppVisualStyle.NEO_BRUTALISM -> 2.5.dp
        AppVisualStyle.CLAYMORPHISM -> 1.2.dp
    }

    fun clayInnerHighlight(isDark: Boolean): Color =
        if (isDark) Color(0x28FFFFFF) else Color(0xEBFFFFFF)

    fun clayInnerShade(isDark: Boolean): Color =
        if (isDark) Color(0x6604060D) else Color(0x2B8898BA)
}

fun Modifier.neoBrutalistShadow(
    cornerRadius: Dp = 6.dp,
    shadowColor: Color,
    offset: Dp = 4.dp
): Modifier = this
    .padding(end = offset, bottom = offset)
    .drawBehind {
        val offsetPx = offset.toPx()
        val radiusPx = cornerRadius.toPx()
        drawRoundRect(
            color = shadowColor,
            topLeft = Offset(offsetPx, offsetPx),
            size = Size(size.width, size.height),
            cornerRadius = CornerRadius(radiusPx, radiusPx)
        )
    }

fun Modifier.clayPuffShadow(
    cornerRadius: Dp = 28.dp,
    isDark: Boolean
): Modifier = this
    .padding(horizontal = 2.dp, vertical = 3.dp)
    .drawBehind {
        val radiusPx = cornerRadius.toPx()
        val blurPx = 10.dp.toPx()
        val dx = 3.dp.toPx()
        val dy = 5.dp.toPx()

        drawIntoCanvas { canvas ->
            val shadowPaint = Paint().asFrameworkPaint().apply {
                isAntiAlias = true
                color = (if (isDark) ClayDarkShadow else ClayLightShadow).toArgb()
                maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.nativeCanvas.drawRoundRect(
                dx,
                dy,
                size.width + dx,
                size.height + dy,
                radiusPx,
                radiusPx,
                shadowPaint
            )

            val glowPaint = Paint().asFrameworkPaint().apply {
                isAntiAlias = true
                color = (if (isDark) ClayDarkGlow else ClayLightGlow).toArgb()
                maskFilter = BlurMaskFilter(8.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
            }
            val glowOffset = (-2.5).dp.toPx()
            canvas.nativeCanvas.drawRoundRect(
                glowOffset,
                glowOffset,
                size.width + glowOffset,
                size.height + glowOffset,
                radiusPx,
                radiusPx,
                glowPaint
            )
        }
    }

fun Modifier.clayInnerDepth(
    cornerRadius: Dp = 28.dp,
    isDark: Boolean
): Modifier = this.drawWithContent {
    drawContent()
    val radiusPx = cornerRadius.toPx()
    val strokePx = 2.5.dp.toPx()
    val inset = strokePx / 2f
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                ArzipkuStyleTokens.clayInnerHighlight(isDark),
                Color.Transparent,
                ArzipkuStyleTokens.clayInnerShade(isDark)
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        ),
        topLeft = Offset(inset, inset),
        size = Size(
            width = (size.width - strokePx).coerceAtLeast(1f),
            height = (size.height - strokePx).coerceAtLeast(1f)
        ),
        cornerRadius = CornerRadius(radiusPx, radiusPx),
        style = Stroke(width = strokePx)
    )
}

@Composable
fun ArzipkuStyledCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    borderColor: Color? = null,
    fillMaxWidth: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val style = LocalAppVisualStyle.current
    val isDark = LocalIsDarkTheme.current
    val resolvedRadius = cornerRadius ?: ArzipkuStyleTokens.cardCornerRadius(style)
    val shape: Shape = RoundedCornerShape(resolvedRadius)

    val outerShadowModifier = when (style) {
        AppVisualStyle.NEO_BRUTALISM -> Modifier.neoBrutalistShadow(
            cornerRadius = resolvedRadius,
            shadowColor = borderColor ?: ArzipkuStyleTokens.neoBorderColor(isDark),
            offset = 4.dp
        )
        AppVisualStyle.CLAYMORPHISM -> Modifier.clayPuffShadow(
            cornerRadius = resolvedRadius,
            isDark = isDark
        )
        AppVisualStyle.MATERIAL -> Modifier
    }

    val surfaceBorder = when (style) {
        AppVisualStyle.NEO_BRUTALISM -> BorderStroke(
            width = 2.5.dp,
            color = borderColor ?: ArzipkuStyleTokens.neoBorderColor(isDark)
        )
        AppVisualStyle.CLAYMORPHISM -> BorderStroke(
            width = 1.dp,
            color = ArzipkuStyleTokens.clayInnerHighlight(isDark).copy(
                alpha = if (isDark) 0.16f else 0.85f
            )
        )
        AppVisualStyle.MATERIAL -> BorderStroke(
            width = 1.dp,
            color = borderColor ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
        )
    }

    val innerClayModifier = if (style == AppVisualStyle.CLAYMORPHISM) {
        Modifier.clayInnerDepth(cornerRadius = resolvedRadius, isDark = isDark)
    } else {
        Modifier
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val hasClick = onClick != null

    val outerMotionModifier = if (hasClick && style != AppVisualStyle.NEO_BRUTALISM) {
        Modifier.tactilePressMotion(isPressed = isPressed, style = style, enabled = true)
    } else {
        Modifier
    }

    val surfaceMotionModifier = if (hasClick && style == AppVisualStyle.NEO_BRUTALISM) {
        Modifier.tactilePressMotion(isPressed = isPressed, style = style, enabled = true, neoShiftDp = 2.5f)
    } else {
        Modifier
    }

    Box(
        propagateMinConstraints = true,
        modifier = modifier
            .then(outerMotionModifier)
            .then(outerShadowModifier)
    ) {
        Surface(
            shape = shape,
            color = containerColor,
            border = surfaceBorder,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            modifier = (if (fillMaxWidth) Modifier.fillMaxWidth() else Modifier)
                .then(surfaceMotionModifier)
                .clip(shape)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            interactionSource = interactionSource,
                            indication = LocalIndication.current,
                            onClick = onClick
                        )
                    } else Modifier
                )
                .then(innerClayModifier)
        ) {
            Column(content = content)
        }
    }
}
