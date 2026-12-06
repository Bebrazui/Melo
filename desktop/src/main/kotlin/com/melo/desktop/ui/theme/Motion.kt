package com.melo.desktop.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Пружина нажатия на кнопках (M3 Expressive: cubic-bezier(0.34, 1.85, 0.64, 1)). */
fun <T> m3eSpring() = spring<T>(
    dampingRatio = 0.55f,
    stiffness = 380f,
)

/**
 * Анимация нажатия (Press-Scale) в стиле Material 3 Expressive:
 * элемент плавно сжимается до [pressedScale] под medium-bouncy пружиной при нажатии,
 * и мягко отпружинивает обратно при отпускании.
 */
fun Modifier.pressScale(
    pressedScale: Float = 0.90f,
    interactionSource: MutableInteractionSource? = null,
): Modifier = composed {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val isPressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = m3eSpring(),
        label = "pressScale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Анимация нажатия с пружинным морфингом углов (M3 Expressive по образцу врпа.html):
 * - Сжатие масштаба до [pressedScale] (0.88f для круглых кнопок, 0.92f для капсул)
 * - Морфинг скругления от [defaultRadius] (26.dp) к [pressedRadius] (12-14.dp)
 */
fun Modifier.m3ePress(
    pressedScale: Float = 0.88f,
    defaultRadius: Dp = 26.dp,
    pressedRadius: Dp = 14.dp,
    interactionSource: MutableInteractionSource? = null,
): Modifier = composed {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val isPressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = m3eSpring(),
        label = "m3eScale",
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (isPressed) pressedRadius else defaultRadius,
        animationSpec = m3eSpring(),
        label = "m3eCornerRadius",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        clip = true
        shape = RoundedCornerShape(cornerRadius)
    }
}
