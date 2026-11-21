// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.blur.optics

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.blur.couiMaterialBlurRadius
import io.github.suqi8.coui.kmp.blur.drawBackdrop
import io.github.suqi8.coui.kmp.blur.effect
import io.github.suqi8.coui.kmp.blur.isRuntimeShaderSupported

private val SurfaceLight = Brush.linearGradient(
    listOf(Color.White.copy(alpha = 0.16f), Color.Transparent, Color.Black.copy(alpha = 0.055f)),
)

private val RimLight = Brush.linearGradient(
    listOf(Color.White.copy(alpha = 0.76f), Color.Transparent, Color.White.copy(alpha = 0.36f)),
)

/**
 * Paints a refractive circular or capsule face under the content of a control.
 * Record [backdrop] on a sibling behind the control. The shape clips the face and its rim.
 * [blurRadiusPx] uses COUI view blur units. Supply zero for an already diffuse backdrop.
 * [drawTint] paints a material tint between the sampled scene and the edge lighting.
 */
fun Modifier.glassCapsule(
    backdrop: Backdrop,
    shape: Shape,
    blurRadiusPx: Float = 0f,
    drawTint: DrawScope.() -> Unit,
): Modifier {
    val clipped = clip(shape)
    if (!isRuntimeShaderSupported()) return clipped.drawBehind(drawTint)
    return clipped.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            if (blurRadiusPx > 0f) {
                val radius = couiMaterialBlurRadius(blurRadiusPx)
                padding = radius * 2f
                effect(BlurEffect(null, radius, radius, TileMode.Clamp))
            }
            capsuleRefraction(rimWidth = 6.dp, displacement = 4.dp)
        },
        onDrawSurface = {
            drawTint()
            drawRect(SurfaceLight)
            drawRoundRect(
                brush = RimLight,
                cornerRadius = CornerRadius(size.minDimension / 2f),
                style = Stroke(width = 1.5.dp.toPx()),
            )
        },
    )
}
