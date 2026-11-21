// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.blur.optics

import androidx.compose.ui.unit.Dp
import io.github.suqi8.coui.kmp.blur.BackdropEffectScope
import io.github.suqi8.coui.kmp.blur.runtimeShaderEffect

/**
 * Refracts the backdrop inward along the curved rim of a capsule or circle.
 * Apply after blur and before material tint. [rimWidth] controls the transition
 * to the undistorted center. [displacement] is the peak inward sampling offset.
 */
fun BackdropEffectScope.capsuleRefraction(rimWidth: Dp, displacement: Dp) {
    if (size.minDimension <= 0f || rimWidth.value <= 0f || displacement.value <= 0f) return
    val scale = downscaleFactor.toFloat()
    val radius = size.minDimension / 2f
    runtimeShaderEffect("COUICapsuleRefraction", CapsuleRefractionShader, "child") {
        setFloatUniform("extent", size.width / (2f * scale), size.height / (2f * scale))
        setFloatUniform("inset", padding / scale)
        setFloatUniform("band", rimWidth.toPx().coerceAtMost(radius) / scale)
        setFloatUniform("shift", displacement.toPx().coerceAtMost(radius) / scale)
    }
}

private const val CapsuleRefractionShader = """
uniform shader child;
uniform float2 extent;
uniform float inset;
uniform float band;
uniform float shift;

half4 main(float2 coord) {
    float2 p = coord - inset - extent;
    float radius = min(extent.x, extent.y);
    float2 axis = extent - radius;
    float2 normal = p - clamp(p, -axis, axis);
    float distance = length(normal);
    float weight = smoothstep(radius - band, radius, distance);
    return child.eval(coord - normal / max(distance, 0.001) * weight * shift);
}
"""
