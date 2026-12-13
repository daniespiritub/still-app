// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 danivex. Additional terms (GPL-3.0 section 7): see ADDITIONAL_TERMS.md

package io.github.stillapp.android.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Material's emphasized-decelerate curve: things arrive fast and settle softly. */
val Settle = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** Sections settle in once when the screen opens, a short rise one after another. */
fun Modifier.reveal(order: Int): Modifier = composed {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(order * 45L)
        p.animateTo(1f, tween(460, easing = Settle))
    }
    graphicsLayer {
        alpha = p.value
        translationY = (1f - p.value) * 20.dp.toPx()
    }
}

/** A pressed control gives a little under the finger and springs back. */
fun Modifier.pressScale(source: InteractionSource, pressed: Float = 0.96f): Modifier = composed {
    val down by source.collectIsPressedAsState()
    val s by animateFloatAsState(
        if (down) pressed else 1f,
        spring(dampingRatio = 0.55f, stiffness = 700f),
        label = "press",
    )
    graphicsLayer { scaleX = s; scaleY = s }
}

/** Four bars that move while the music plays and rest low when it does not. */
@Composable
fun Equalizer(color: Color, moving: Boolean, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "eq")
    val bars = List(4) { i ->
        t.animateFloat(
            initialValue = 0.22f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(460 + i * 110, easing = FastOutSlowInEasing),
                RepeatMode.Reverse,
                StartOffset(i * 170),
            ),
            label = "bar$i",
        )
    }
    Canvas(modifier) {
        val n = bars.size
        val w = size.width / (n * 2 - 1)
        bars.forEachIndexed { i, b ->
            val h = size.height * (if (moving) b.value else 0.22f + 0.08f * (i % 2))
            drawRoundRect(
                color,
                topLeft = Offset(i * 2 * w, size.height - h),
                size = Size(w, h),
                cornerRadius = CornerRadius(w / 2, w / 2),
            )
        }
    }
}
