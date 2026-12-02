// Copyright 2026, compose-coui-ui contributors
// SPDX-License-Identifier: Apache-2.0
package io.github.suqi8.coui.kmp.blur

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import io.github.suqi8.coui.kmp.blur.internal.recordLayer

/**
 * Captures the content of this composable into the given [LayerBackdrop]'s graphics layer.
 * Place this modifier on the container whose content should appear as the blurred background.
 *
 * @param backdrop The [LayerBackdrop] whose graphics layer records this composable's content.
 */
fun Modifier.layerBackdrop(backdrop: LayerBackdrop): Modifier = layerBackdrop(backdrop, drawFromRecording = false)

/**
 * Captures [backdrop] and optionally uses its recording for the visible surface too. Enable
 * [drawFromRecording] when the captured content is also the desired visible content and fits
 * within the recording bounds.
 */
fun Modifier.layerBackdrop(backdrop: LayerBackdrop, drawFromRecording: Boolean): Modifier = this then LayerBackdropElement(backdrop, drawFromRecording)

private data class LayerBackdropElement(
    val backdrop: LayerBackdrop,
    val drawFromRecording: Boolean,
) : ModifierNodeElement<LayerBackdropNode>() {

    override fun create(): LayerBackdropNode = LayerBackdropNode(backdrop, drawFromRecording)

    override fun update(node: LayerBackdropNode) {
        if (node.backdrop !== backdrop) {
            node.backdrop.layerCoordinates = null
            node.backdrop = backdrop
        }
        node.drawFromRecording = drawFromRecording
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "layerBackdrop"
        properties["backdrop"] = backdrop
        properties["drawFromRecording"] = drawFromRecording
    }
}

private class LayerBackdropNode(
    var backdrop: LayerBackdrop,
    var drawFromRecording: Boolean,
) : Modifier.Node(),
    DrawModifierNode,
    GlobalPositionAwareModifierNode {

    override fun ContentDrawScope.draw() {
        val recording = backdrop.graphicsLayer
        if (!drawFromRecording) drawContent()
        recordLayer(recording) { backdrop.onDraw(this@draw) }
        if (drawFromRecording) drawLayer(recording)
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (coordinates.isAttached) {
            backdrop.layerCoordinates = coordinates
        }
    }

    override fun onDetach() {
        backdrop.layerCoordinates = null
    }
}
