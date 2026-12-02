// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import io.github.suqi8.coui.kmp.effect.MaterialBackdropProvider
import io.github.suqi8.coui.kmp.effect.MaterialBackdropSpec
import io.github.suqi8.coui.kmp.effect.TouchMotion
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlin.math.abs
import kotlin.math.roundToInt

private val LensFollow = TouchMotion.spring(response = 0.14f, bounce = 0f, visibilityThreshold = 0.5f)
private val LensSettle = TouchMotion.spring(response = 0.35f, bounce = 0.35f, visibilityThreshold = 0.5f)
private val LensPress = TouchMotion.spring(response = 0.3f, bounce = 0.2f, visibilityThreshold = 0.001f)
internal val FloatingNavigationLensOverflow = FloatingNavigationBarDefaults.ItemSpacing * 4

internal data class FloatingNavigationLensDrag(val x: Float, val verticalDelta: Float)

@Composable
internal fun FloatingNavigationSelectionLens(
    state: FloatingNavigationBarState,
    backdropProvider: MaterialBackdropProvider,
    backdropSpec: MaterialBackdropSpec,
    modifier: Modifier = Modifier,
) {
    val item = state.currentSelection() ?: state.lensPressedItem ?: return
    val anchor = state.itemBounds.getOrNull(state.items.indexOf(item)) ?: return
    val drag = state.lensDrag
    val pointerX = drag?.x
    val held = drag != null
    val settleCenter = remember { Animatable(anchor.center.x, visibilityThreshold = 0.5f) }
    var lastHeldCenter by remember { mutableStateOf<Float?>(null) }
    SideEffect { if (pointerX != null) lastHeldCenter = pointerX }
    LaunchedEffect(held, anchor.center.x) {
        if (!held) {
            lastHeldCenter?.let {
                settleCenter.snapTo(it)
                lastHeldCenter = null
            }
            settleCenter.animateTo(anchor.center.x, LensSettle)
        }
    }
    val trailingCenter by animateFloatAsState(pointerX ?: anchor.center.x, LensFollow)
    val verticalDelta by animateFloatAsState(drag?.verticalDelta ?: 0f, if (held) LensFollow else LensSettle)
    val liftState = animateFloatAsState(if (held) 1f else 0f, LensPress)
    val lift by liftState
    val glass = remember(backdropProvider, backdropSpec, liftState) {
        // Sample the same page as the bar, with less blur so details bend through the lens.
        backdropProvider.selectionLensBackdrop(backdropSpec.copy(blurRadiusPx = backdropSpec.blurRadiusPx * 0.4f), CircleShape) {
            liftState.value.coerceIn(0f, 1f)
        }
    }
    val tint = COUITheme.colorScheme.labelPrimary.copy(alpha = 0.06f)
    val shadow = remember { floatingNavigationBarShadow(FloatingNavigationBarDefaults.ItemSpacing / 2) }
    Layout(
        content = {
            Box(
                Modifier.dropShadow(CircleShape) {
                    radius = shadow.radius.toPx()
                    offset = Offset(0f, shadow.offset.y.toPx())
                    color = shadow.color.copy(alpha = shadow.alpha * lift.coerceIn(0f, 1f))
                }.then(glass).background(tint, CircleShape),
            )
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val spacing = FloatingNavigationBarDefaults.ItemSpacing.toPx()
        val press = lift.coerceIn(0f, 1f)
        val center = pointerX ?: lastHeldCenter ?: settleCenter.value
        // Stretch along travel and compress vertically while the finger pulls the lens.
        val strain = (abs(center - trailingCenter) / anchor.width.coerceAtLeast(1f)).coerceIn(0f, 1f) * press
        val overhang = (spacing * press * 1.5f).roundToInt()
        val lensWidth = (anchor.width + spacing * (4f * press + strain)).roundToInt()
            .coerceIn(0, width + 2 * overhang)
        val lensHeight = (anchor.height + spacing * (4f * press - strain - 0.5f)).roundToInt()
            .coerceAtLeast(0)
        val verticalLimit = spacing * 1.5f
        val verticalOffset = (verticalLimit * verticalDelta / (verticalLimit + abs(verticalDelta))).roundToInt()
        val lens = measurables.single().measure(Constraints.fixed(lensWidth, lensHeight))
        layout(width, height) {
            // Bounds and pointer positions already use physical coordinates, including in RTL.
            val left = (center - lensWidth / 2f).roundToInt().coerceIn(-overhang, width - lensWidth + overhang)
            lens.place(left, (height - lensHeight) / 2 + verticalOffset)
        }
    }
}
