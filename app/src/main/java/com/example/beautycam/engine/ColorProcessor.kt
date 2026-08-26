package com.example.beautycam.engine

import com.example.beautycam.model.ColorParams
import kotlin.math.abs
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc

/** 智能调色：自动曝光、自动对比度、饱和度，滑条控制强度（0=无调整）。 */
object ColorProcessor {

    fun process(src: Mat, p: ColorParams): Mat {
        var m = src
        if (p.exposure != 0) m = exposure(m, p.exposure)
        if (p.contrast != 0) m = contrast(m, p.contrast)
        if (p.saturation != 0) m = saturation(m, p.saturation)
        return m
    }

    /** 自动曝光：以平均亮度为基准向目标亮度校正，结果按 |e|/100 与原件混合。 */
    private fun exposure(src: Mat, e: Int): Mat {
        val strength = abs(e) / 100f
        val yuv = Mat()
        Imgproc.cvtColor(src, yuv, Imgproc.COLOR_RGBA2YCrCb)
        val ch = ArrayList<Mat>()
        Core.split(yuv, ch)
        val mean = Core.mean(ch[0]).`val`[0]
        val target = 128.0 + e * 0.5
        val factor = (target / mean.coerceAtLeast(1.0)).coerceIn(0.5, 1.8)
        val f = Mat()
        src.convertTo(f, CvType.CV_32F)
        Core.multiply(f, Scalar.all(factor), f)
        val adjusted = Mat()
        f.convertTo(adjusted, CvType.CV_8U)
        val out = MatOps.blendGlobal(src, adjusted, strength)
        yuv.release()
        f.release()
        adjusted.release()
        for (m in ch) m.release()
        return out
    }

    /** 自动对比度：围绕 128 线性拉伸。 */
    private fun contrast(src: Mat, c: Int): Mat {
        val strength = abs(c) / 100f
        val factor = 1.0 + c / 100.0 * 0.9
        val f = Mat()
        src.convertTo(f, CvType.CV_32F)
        Core.subtract(f, Scalar.all(128.0), f)
        Core.multiply(f, Scalar.all(factor), f)
        Core.add(f, Scalar.all(128.0), f)
        val adjusted = Mat()
        f.convertTo(adjusted, CvType.CV_8U)
        val out = MatOps.blendGlobal(src, adjusted, strength)
        f.release()
        adjusted.release()
        return out
    }

    /** 饱和度：按亮度加权调整。 */
    private fun saturation(src: Mat, s: Int): Mat {
        val strength = abs(s) / 100f
        val sat = 1.0 + s / 100.0 * 1.2
        val f = Mat()
        src.convertTo(f, CvType.CV_32F)
        val ch = ArrayList<Mat>()
        Core.split(f, ch)
        val lum = Mat()
        Core.addWeighted(ch[0], 0.299, ch[1], 0.587, 0.0, lum)
        Core.addWeighted(lum, 1.0, ch[2], 0.114, 0.0, lum)
        val inv = 1.0 - sat
        val outCh = ArrayList<Mat>()
        for (i in 0 until minOf(ch.size, 3)) {
            val a = Mat()
            Core.multiply(lum, Scalar.all(inv), a)
            val b = Mat()
            Core.multiply(ch[i], Scalar.all(sat), b)
            val o = Mat()
            Core.add(a, b, o)
            outCh.add(o)
        }
        if (ch.size > 3) outCh.add(ch[3])
        val merged = Mat()
        Core.merge(outCh, merged)
        val adjusted = Mat()
        merged.convertTo(adjusted, CvType.CV_8U)
        val out = MatOps.blendGlobal(src, adjusted, strength)
        f.release()
        lum.release()
        merged.release()
        adjusted.release()
        for (m in ch) m.release()
        return out
    }
}
