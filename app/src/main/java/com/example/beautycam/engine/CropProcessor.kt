package com.example.beautycam.engine

import android.graphics.Bitmap
import android.graphics.RectF

/** 基础裁剪。 */
object CropProcessor {

    /** 按矩形裁剪位图（坐标自动收敛到图像范围内）。 */
    fun crop(bmp: Bitmap, rect: RectF): Bitmap {
        val l = rect.left.coerceIn(0f, bmp.width.toFloat())
        val t = rect.top.coerceIn(0f, bmp.height.toFloat())
        val r = rect.right.coerceIn(l, bmp.width.toFloat())
        val b = rect.bottom.coerceIn(t, bmp.height.toFloat())
        val w = (r - l).toInt().coerceAtLeast(1)
        val h = (b - t).toInt().coerceAtLeast(1)
        return Bitmap.createBitmap(bmp, l.toInt(), t.toInt(), w, h)
    }
}
