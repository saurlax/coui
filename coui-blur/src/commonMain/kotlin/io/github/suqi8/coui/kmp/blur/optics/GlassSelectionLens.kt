// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.blur.optics

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.blur.BlurColors
import io.github.suqi8.coui.kmp.blur.LayerBackdrop
import io.github.suqi8.coui.kmp.blur.ViewBlurStyle
import io.github.suqi8.coui.kmp.blur.blendColors
import io.github.suqi8.coui.kmp.blur.couiMaterialBlurRadius
import io.github.suqi8.coui.kmp.blur.drawBackdrop
import io.github.suqi8.coui.kmp.blur.effect
import io.github.suqi8.coui.kmp.blur.runtimeShaderEffect
import io.github.suqi8.coui.kmp.blur.toBlurColors

/** Draws a clear capsule with a refracting, prismatic rim while [formation] approaches 1. */
fun Modifier.glassSelectionLens(
    backdrop: Backdrop,
    shape: Shape,
    blurRadiusPx: Float,
    formation: () -> Float,
): Modifier = glassSelectionLens(backdrop, shape, blurRadiusPx, BlurColors(), formation)

/** Draws the selection lens with the color layers from [style] beneath its prismatic highlights. */
fun Modifier.glassSelectionLens(
    backdrop: Backdrop,
    shape: Shape,
    style: ViewBlurStyle,
    formation: () -> Float,
): Modifier = glassSelectionLens(backdrop, shape, style.blurRadiusPx, style.toBlurColors(), formation)

/**
 * Refracts the page and the rendered capsule together. [capsule] must capture only the bar
 * surface beneath the lens, so the actual material and outline can be seen through it.
 */
fun Modifier.glassSelectionLens(
    backdrop: LayerBackdrop,
    capsule: LayerBackdrop,
    shape: Shape,
    blurRadiusPx: Float,
    formation: () -> Float,
): Modifier {
    val scene = object : Backdrop {
        override val isCoordinatesDependent: Boolean get() = true

        override fun DrawScope.drawBackdrop(
            density: Density,
            coordinates: LayoutCoordinates?,
            layerBlock: (GraphicsLayerScope.() -> Unit)?,
            downscaleFactor: Int,
        ) {
            with(backdrop) { drawBackdrop(density, coordinates, layerBlock, downscaleFactor) }
            with(capsule) { drawBackdrop(density, coordinates, layerBlock, downscaleFactor) }
        }
    }
    return glassSelectionLens(scene, shape, blurRadiusPx, formation)
}

private fun Modifier.glassSelectionLens(
    backdrop: Backdrop,
    shape: Shape,
    blurRadiusPx: Float,
    materialColors: BlurColors,
    formation: () -> Float,
): Modifier = drawBackdrop(
    backdrop = backdrop,
    shape = { shape },
    effects = {
        val lift = formation().coerceIn(0f, 1f)
        val radius = couiMaterialBlurRadius(blurRadiusPx * 0.35f)
        val bevel = minOf(14.dp.toPx(), size.minDimension * 0.25f)
        // The outer face pulls in content beyond the outline. Keep that area in the recording.
        padding = bevel + radius * 2f
        if (blurRadiusPx > 0f) effect(BlurEffect(null, radius, radius, TileMode.Clamp))
        blendColors(materialColors)
        if (bevel > 0f && lift > 0f) {
            val scale = downscaleFactor.toFloat()
            runtimeShaderEffect("COUISelectionLens", SELECTION_LENS_SHADER, "child") {
                setFloatUniform("extent", size.width / (2f * scale), size.height / (2f * scale))
                setFloatUniform("inset", padding / scale)
                setFloatUniform("bevel", bevel / scale)
                setFloatUniform("lift", lift)
            }
        }
    },
)

private const val SELECTION_LENS_SHADER = """
uniform shader child;
uniform float2 extent;
uniform float inset;
uniform float bevel;
uniform float lift;

half4 main(float2 coord) {
    float radius = min(extent.x, extent.y);
    float2 p = coord - inset - extent;
    float2 axis = extent - radius;
    float2 q = p - clamp(p, -axis, axis);
    float distance = length(q);
    float depth = radius - distance;
    if (depth >= bevel || depth < -1.0) return child.eval(coord);

    float2 n = q / max(distance, 0.001);
    float u = clamp(depth / bevel, 0.0, 1.0);
    // The outer face folds in the surroundings, then rejoins the clear center.
    float fold = 0.76 * pow(1.0 - u, 3.0) - 0.30 * sin(3.141593 * u);
    float2 sampleAt = coord + n * (bevel * lift * fold);
    float2 dispersion = n * (bevel * lift * 0.16 * (1.0 - smoothstep(0.08, 0.6, u)));
    half4 mid = child.eval(sampleAt);
    half3 rgb = half3(child.eval(sampleAt - dispersion).r, mid.g, child.eval(sampleAt + dispersion).b);

    // Opposing reflections give the bevel a spectral sheen even over a flat page.
    float facing = dot(n, float2(-0.70, -0.71));
    float key = pow(max(facing, 0.0), 2.0);
    float counter = pow(max(-facing, 0.0), 3.0);
    float rim = 1.0 - smoothstep(0.0, 0.18, u);
    float glow = exp(-6.0 * u) * (1.0 - smoothstep(0.55, 1.0, u));
    rgb = mix(rgb, half3(0.42, 0.74, 1.0) * mid.a, half(lift * key * (rim * 0.38 + glow * 0.14)));
    rgb = mix(rgb, half3(1.0, 0.70, 0.48) * mid.a, half(lift * counter * (rim * 0.30 + glow * 0.11)));
    float glintCenter = (u - 0.23) * 8.0;
    float glint = exp(-glintCenter * glintCenter) * (key + 0.55 * counter);
    rgb = mix(rgb, half3(mid.a), half(0.42 * lift * glint));
    return half4(clamp(rgb, half3(0.0), half3(mid.a)), mid.a);
}
"""
