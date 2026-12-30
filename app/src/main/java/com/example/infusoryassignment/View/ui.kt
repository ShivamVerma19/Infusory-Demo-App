package com.example.infusoryassignment.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.infusoryassignment.model.ModelInstance
import kotlin.math.roundToInt

@Composable
fun ModelContainer(
    model: ModelInstance,
    stage: ModelStage,
    screenWidth: Int,
    screenHeight: Int,
    onTransform: (Offset, Float) -> Unit,
    onToggleInteraction: () -> Unit,
    onToggleLabels: () -> Unit,
    onClose: () -> Unit
) {
    var loaded by remember { mutableStateOf<Model?>(null) }
    DisposableEffect(model.id) {
        val result = runCatching { stage.load(model.assetPath) }.getOrNull()
        loaded = result
        onDispose { result?.let(stage::remove) }
    }

    val density = LocalDensity.current
    val minSize = with(density) { 180.dp.roundToPx() }
    val maxSize = minOf(screenWidth, screenHeight)
    val size = with(density) { (220.dp * model.scale).roundToPx() }
        .coerceAtLeast(minSize).coerceAtMost(maxSize)
    val maxX = (screenWidth - size).coerceAtLeast(0).toFloat()
    val maxY = (screenHeight - size).coerceAtLeast(0).toFloat()
    val x = model.offset.x.coerceIn(0f, maxX).roundToInt()
    val y = model.offset.y.coerceIn(0f, maxY).roundToInt()

    // Tell the 3D engine where this container is
    SideEffect {
        loaded?.let {
            it.x = x
            it.y = y
            it.size = size
            stage.dirty = true
        }
    }

    // The gesture loop lives long, so it reads the latest values through this
    val handle by rememberUpdatedState<(Offset, Float) -> Unit> { pan, zoom ->
        if (model.isInteractionMode) {
            loaded?.let {
                it.yaw += pan.x * 0.4f
                it.pitch = (it.pitch + pan.y * 0.4f).coerceIn(-89f, 89f)
                it.zoom = (it.zoom * zoom).coerceIn(0.5f, 3f)
                stage.applyTransform(it)
            }
        } else {
            val target = Offset(
                (x + pan.x).coerceIn(0f, maxX),
                (y + pan.y).coerceIn(0f, maxY)
            )
            val blocked = (size >= maxSize && zoom > 1f) || (size <= minSize && zoom < 1f)
            onTransform(target - model.offset, if (blocked) 1f else zoom)
        }
    }

    Box(
        modifier = Modifier
            .offset { IntOffset(x, y) }
            .size(with(density) { size.toDp() })
            .clipToBounds()
            .border(2.dp, if (model.isInteractionMode) Color.Cyan else Color.Gray)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pinching = event.changes.count { it.pressed } >= 2
                        if (event.changes.none { it.isConsumed }) {
                            val pan = if (pinching) Offset.Zero else event.calculatePan()
                            val zoom = if (pinching) event.calculateZoom() else 1f
                            if (pan != Offset.Zero || zoom != 1f) {
                                handle(pan, zoom)
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        if (model.showLabels) Labels(stage, loaded, size)

        Row(
            Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Color.Black.copy(alpha = 0.6f))
        ) {
            BarButton(if (model.isInteractionMode) "MODE: 3D" else "MODE: UI", onToggleInteraction)
            BarButton(if (model.showLabels) "LBL: ON" else "LBL: OFF", onToggleLabels)
            BarButton("X", onClose)
        }
    }
}

@Composable
private fun RowScope.BarButton(label: String, onClick: () -> Unit) {
    Text(
        label,
        color = Color.White,
        fontSize = 12.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.weight(1f).clickable(onClick = onClick).padding(vertical = 12.dp)
    )
}

@Composable
private fun Labels(stage: ModelStage, loaded: Model?, size: Int) {
    val dp = LocalDensity.current.density
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.YELLOW
            textSize = 11 * dp
            setShadowLayer(3 * dp, 0f, 0f, android.graphics.Color.BLACK)
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val model = loaded ?: return@Canvas
        model.frame   // Reading it redraws the labels after each 3D frame
        drawIntoCanvas { canvas ->
            model.labels.forEach { label ->
                val p = stage.project(label.entity, size) ?: return@forEach
                if (p[0] !in 0f..size.toFloat() || p[1] !in 0f..size.toFloat()) return@forEach
                val width = paint.measureText(label.text)
                val side = if (p[0] < size / 2) -1 else 1
                val end = Offset(p[0] + side * 24 * dp, p[1] - 18 * dp)
                val left = (if (side < 0) end.x - width else end.x)
                    .coerceIn(0f, (size - width).coerceAtLeast(0f))
                drawLine(Color.White, Offset(p[0], p[1]), end, dp)
                canvas.nativeCanvas.drawText(label.text, left, end.y, paint)
            }
        }
    }
}
