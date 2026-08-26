package com.example.beautycam.engine

import com.example.beautycam.model.BackgroundMode
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

/** 背景虚化 / 背景替换：基于人物分割蒙版（白=人，黑=背景）。 */
object BackgroundProcessor {

    fun apply(src: Mat, personMask: Mat, mode: BackgroundMode, color: Int, strength: Float): Mat {
        val mask = Mat()
        Imgproc.resize(
            personMask,
            mask,
            Size(src.cols().toDouble(), src.rows().toDouble()),
            0.0, 0.0, Imgproc.INTER_LINEAR
        )
        // 边缘羽化
        val soft = Mat()
        Imgproc.GaussianBlur(mask, soft, Size(15.0, 15.0), 0.0, 0.0)
        val alpha = MatOps.maskToFloat(soft, 1f, 0f)

        val bg = when (mode) {
            BackgroundMode.BLUR -> {
                val radius = (strength * 25f).toInt().coerceIn(1, 40) * 2 + 1
                val blurred = Mat()
                Imgproc.GaussianBlur(
                    src, blurred,
                    Size(radius.toDouble(), radius.toDouble()), 0.0, 0.0
                )
                blurred
            }
            BackgroundMode.REPLACE -> solidColor(src.rows(), src.cols(), color)
            else -> src.clone()
        }
        val out = MatOps.blendAlpha(src, bg, alpha)
        mask.release()
        soft.release()
        alpha.release()
        bg.release()
        return out
    }

    /** 生成 RGBA 纯色背景 Mat，color 为 ARGB Int。 */
    private fun solidColor(rows: Int, cols: Int, argb: Int): Mat {
        val a = (argb ushr 24) and 0xff
        val r = (argb ushr 16) and 0xff
        val g = (argb ushr 8) and 0xff
        val b = argb and 0xff
        val m = Mat(rows, cols, CvType.CV_8UC4)
        m.setTo(Scalar(r.toDouble(), g.toDouble(), b.toDouble(), a.toDouble()))
        return m
    }
}
