package com.demon.streamvault.ui.util

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme

/**
 * TV-friendly focus styling:
 * - Focusable for D-pad
 * - Scale up on focus
 * - Orange glow border on focus (Crunchyroll-like accent)
 */
@Composable
fun Modifier.tvFocusableCard(
    onClick: () -> Unit,
    cornerRadius: Dp = 8.dp
): Modifier {
    val isTv = isTvMode()
    if (!isTv) {
        // Normal touch behavior
        return this.clickable(onClick = onClick)
    }
    var focused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isTv && focused) 1.06f else 1f,
        label = "tvCardScale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isTv && focused) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "tvCardBorder"
    )

    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }

    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(shape)
        .border(width = 2.dp, color = borderColor, shape = shape)
        .onFocusChanged { focused = it.isFocused }
        .focusable(enabled = true)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
}

/**
 * Smaller TV focus style for chips/icon buttons.
 */
@Composable
fun Modifier.tvFocusable(
    onClick: () -> Unit,
    cornerRadius: Dp = 12.dp
): Modifier {
    val isTv = isTvMode()
    if (!isTv) {
        return this.clickable(onClick = onClick)
    }
    var focused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (focused) 1.08f else 1f,
        label = "tvFocusScale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (focused) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "tvFocusBorder"
    )

    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }

    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(shape)
        .border(width = 2.dp, color = borderColor, shape = shape)
        .onFocusChanged { focused = it.isFocused }
        .focusable(enabled = true)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
}

/**
 * Focus ring only (for components that already handle onClick).
 */
@Composable
fun Modifier.tvFocusRing(
    cornerRadius: Dp = 12.dp
): Modifier {
    val isTv = isTvMode()
    if (!isTv) return this

    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.06f else 1f,
        label = "tvFocusRingScale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (focused) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "tvFocusRingBorder"
    )
    val shape = RoundedCornerShape(cornerRadius)

    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(shape)
        .border(width = 2.dp, color = borderColor, shape = shape)
        .onFocusChanged { focused = it.isFocused }
        .focusable(enabled = true)
}
