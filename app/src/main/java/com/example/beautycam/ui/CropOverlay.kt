package com.example.beautycam.ui

import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.min

/**
 * 裁剪覆盖层。cropFrac 为相对图像(0..1)的裁剪矩形；aspect>0 时锁定宽高比。
 * 交互：拖动矩形内部 = 移动；拖动右下角圆点 = 调整大小。
 */
@Composable
fun CropOverlay(
    containerSize: IntSize,
    imageWidth: Int,
    imageHeight: Int,
    cropFrac: RectF,
    aspect: Float,
    onCropChange: (RectF) -> Unit
) {
    if (containerSize.width <= 0 || containerSize.height <= 0) return
    if (imageWidth <= 0 || imageHeight <= 0) return
    val fit = computeFitRect(containerSize.width, containerSize.height, imageWidth, imageHeight)
    if (fit.width() <= 0f || fit.height() <= 0f) return

    val handleR = with(LocalDensity.current) { 14.dp.toPx() }
    val currentCrop by rememberUpdatedState(cropFrac)
    var mode by remember { mutableStateOf("move") }

    Canvas(
        modifier = Modifier.pointerInput(aspect, fit) {
            detectDragGestures(
                onDragStart = { offset ->
                    val r = cropRectPx(currentCrop, fit)
                    val cc = Offset(r.right, r.bottom)
                    val dx = offset.x - cc.x
                    val dy = offset.y - cc.y
                    mode = if (dx * dx + dy * dy <= (handleR * 2.2f) * (handleR * 2.2f)) {
                        "resize"
                    } else {
                        "move"
                    }
                },
                onDrag = { change, delta ->
                    val dxFrac = delta.x / fit.width()
                    val dyFrac = delta.y / fit.height()
                    val cur = currentCrop
                    if (mode == "move") {
                        val w = cur.width()
                        val h = cur.height()
                        val nl = (cur.left + dxFrac).coerceIn(0f, 1f - w)
                        val nt = (cur.top + dyFrac).coerceIn(0f, 1f - h)
                        onCropChange(RectF(nl, nt, nl + w, nt + h))
                    } else {
                        var nr = (cur.right + dxFrac).coerceIn(cur.left + 0.05f, 1f)
                        var nb = (cur.bottom + dyFrac).coerceIn(cur.top + 0.05f, 1f)
                        if (aspect > 0f) {
                            val targetW = (nb - cur.top) * aspect
                            if (cur.left + targetW <= 1f) {
                                nr = cur.left + targetW
                            } else {
                                nr = 1f
                                nb = cur.top + (nr - cur.left) / aspect
                            }
                        }
                        onCropChange(RectF(cur.left, cur.top, nr, nb))
                    }
                    change.consume()
                }
            )
        }
    ) {
        val rectPx = cropRectPx(currentCrop, fit)
        val dim = Color.Black.copy(alpha = 0.45f)
        // 四周压暗
        drawRect(dim, topLeft = Offset(fit.left, fit.top), size = Size(fit.width(), rectPx.top - fit.top))
        drawRect(dim, topLeft = Offset(fit.left, rectPx.bottom), size = Size(fit.width(), fit.bottom - rectPx.bottom))
        drawRect(dim, topLeft = Offset(fit.left, rectPx.top), size = Size(rectPx.left - fit.left, rectPx.height))
        drawRect(dim, topLeft = Offset(rectPx.right, rectPx.top), size = Size(fit.right - rectPx.right, rectPx.height))
        // 边框
        drawRect(
            color = Color.White,
            topLeft = rectPx.topLeft,
            size = rectPx.size,
            style = Stroke(width = 2.dp.toPx())
        )
        // 三分线
        val gridColor = Color.White.copy(alpha = 0.5f)
        val stroke = 1.dp.toPx()
        for (i in 1..2) {
            val fx = rectPx.left + rectPx.width * i / 3f
            drawLine(gridColor, Offset(fx, rectPx.top), Offset(fx, rectPx.bottom), stroke)
        }
        for (j in 1..2) {
            val fy = rectPx.top + rectPx.height * j / 3f
            drawLine(gridColor, Offset(rectPx.left, fy), Offset(rectPx.right, fy), stroke)
        }
        // 四个角点
        drawCircle(Color.White, radius = handleR, center = Offset(rectPx.left, rectPx.top))
        drawCircle(Color.White, radius = handleR, center = Offset(rectPx.right, rectPx.top))
        drawCircle(Color.White, radius = handleR, center = Offset(rectPx.left, rectPx.bottom))
        drawCircle(Color.White, radius = handleR, center = Offset(rectPx.right, rectPx.bottom))
    }
}

/** 把裁剪矩形（0..1）换算成展示区像素坐标。 */
private fun cropRectPx(crop: RectF, fit: RectF): Rect {
    return Rect(
        fit.left + crop.left * fit.width(),
        fit.top + crop.top * fit.height(),
        fit.left + crop.right * fit.width(),
        fit.top + crop.bottom * fit.height()
    )
}

/** 计算图片在容器内按等比缩放后的展示区域（ContentScale.Fit）。 */
fun computeFitRect(containerW: Int, containerH: Int, imgW: Int, imgH: Int): RectF {
    if (containerW <= 0 || containerH <= 0 || imgW <= 0 || imgH <= 0) return RectF()
    val scale = minOf(containerW.toFloat() / imgW, containerH.toFloat() / imgH)
    val w = imgW * scale
    val h = imgH * scale
    val l = (containerW - w) / 2f
    val t = (containerH - h) / 2f
    return RectF(l, t, l + w, t + h)
}

/** 在图像内生成指定宽高比（w/h）的最大居中裁剪矩形（0..1）。 */
fun centeredRectOfAspect(aspect: Float, imgW: Int, imgH: Int): RectF {
    if (imgW <= 0 || imgH <= 0) return RectF(0f, 0f, 1f, 1f)
    val imgAspect = imgW.toFloat() / imgH
    var w = 1f
    var h = 1f
    if (aspect >= imgAspect) {
        h = imgAspect / aspect
    } else {
        w = aspect / imgAspect
    }
    val l = (1f - w) / 2f
    val t = (1f - h) / 2f
    return RectF(l, t, l + w, t + h)
}
