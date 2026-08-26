package com.example.beautycam.engine

import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar

/** 通用 Mat 混合工具（OpenCV 核心函数实现，全部可自动下载的原生库支持）。 */
object MatOps {

    /** 全局线性混合：out = src*(1-k) + other*k，k∈[0,1]。 */
    fun blendGlobal(src: Mat, other: Mat, k: Float): Mat {
        val fSrc = Mat()
        src.convertTo(fSrc, CvType.CV_32F)
        val fOther = Mat()
        other.convertTo(fOther, CvType.CV_32F)
        val out = Mat()
        Core.addWeighted(fSrc, (1f - k).toDouble(), fOther, k.toDouble(), 0.0, out)
        val out8 = Mat()
        out.convertTo(out8, CvType.CV_8U)
        fSrc.release()
        fOther.release()
        out.release()
        return out8
    }

    /** 按蒙版混合：out = src + (other - src) * mask32，mask32 为 32F 单通道(0..1)。 */
    fun blendToward(src: Mat, other: Mat, mask32: Mat): Mat {
        val fSrc = Mat()
        src.convertTo(fSrc, CvType.CV_32F)
        val fOther = Mat()
        other.convertTo(fOther, CvType.CV_32F)
        val diff = Mat()
        Core.subtract(fOther, fSrc, diff)
        val weighted = Mat()
        Core.multiply(diff, mask32, weighted)
        val out = Mat()
        Core.add(fSrc, weighted, out)
        val out8 = Mat()
        out.convertTo(out8, CvType.CV_8U)
        fSrc.release()
        fOther.release()
        diff.release()
        weighted.release()
        out.release()
        return out8
    }

    /** 按前景 alpha 混合：out = fg*alpha + bg*(1-alpha)。alpha 为 32F 单通道(0..1)。 */
    fun blendAlpha(fg: Mat, bg: Mat, alpha32: Mat): Mat {
        val inv = Mat()
        Core.subtract(Scalar.all(1.0), alpha32, inv)
        val f = ArrayList<Mat>()
        Core.split(fg, f)
        val b = ArrayList<Mat>()
        Core.split(bg, b)
        val outCh = ArrayList<Mat>()
        for (i in f.indices) {
            val fa = Mat()
            Core.multiply(f[i], alpha32, fa)
            val ba = Mat()
            Core.multiply(b[i], inv, ba)
            val o = Mat()
            Core.add(fa, ba, o)
            val o8 = Mat()
            o.convertTo(o8, CvType.CV_8U)
            outCh.add(o8)
            fa.release()
            ba.release()
            o.release()
        }
        val dst = Mat()
        Core.merge(outCh, dst)
        inv.release()
        return dst
    }

    /** 8U 单通道蒙版 -> 32F 单通道(0..1)，可叠加强度与偏置。 */
    fun maskToFloat(mask8u: Mat, strength: Float = 1f, offset: Float = 0f): Mat {
        val m = Mat()
        mask8u.convertTo(m, CvType.CV_32F)
        Core.multiply(m, Scalar.all(1.0 / 255.0), m)
        Core.multiply(m, Scalar.all(strength.toDouble()), m)
        if (offset != 0f) {
            Core.add(m, Scalar.all(offset.toDouble()), m)
        }
        return m
    }
}
