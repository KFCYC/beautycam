package com.example.beautycam.engine

import com.example.beautycam.model.FilterType
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar

/** 滤镜：通过 4x5 颜色矩阵实现多款风格，强度由滑条控制。 */
object FilterProcessor {

    fun apply(src: Mat, type: FilterType, strength: Float): Mat {
        val adjusted = applyMatrix(src, matrixFor(type))
        val k = strength.coerceIn(0f, 1f)
        val out = MatOps.blendGlobal(src, adjusted, k)
        adjusted.release()
        return out
    }

    /** 4x5 颜色矩阵（RGBA 顺序，offset 单位 0..255）。 */
    fun matrixFor(type: FilterType): FloatArray = when (type) {
        FilterType.NONE -> floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        FilterType.FRESH -> floatArrayOf(
            1.02f, 0f, 0.04f, 0f, 6f,
            0f, 1.02f, 0f, 0f, 6f,
            0.04f, 0f, 1.05f, 0f, 10f,
            0f, 0f, 0f, 1f, 0f
        )
        FilterType.RETRO -> floatArrayOf(
            1.07f, 0.03f, 0f, 0f, 5f,
            0f, 1.01f, 0f, 0f, 3f,
            0f, 0f, 0.87f, 0f, -8f,
            0f, 0f, 0f, 1f, 0f
        )
        FilterType.FILM -> floatArrayOf(
            0.95f, 0f, 0f, 0f, 20f,
            0f, 0.96f, 0f, 0f, 20f,
            0f, 0f, 0.94f, 0f, 20f,
            0f, 0f, 0f, 1f, 0f
        )
        FilterType.BW -> floatArrayOf(
            0.299f, 0.587f, 0.114f, 0f, 0f,
            0.299f, 0.587f, 0.114f, 0f, 0f,
            0.299f, 0.587f, 0.114f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        FilterType.WARM -> floatArrayOf(
            1.12f, 0.02f, 0f, 0f, 8f,
            0f, 1.04f, 0f, 0f, 2f,
            0f, 0f, 0.82f, 0f, -12f,
            0f, 0f, 0f, 1f, 0f
        )
        FilterType.COOL -> floatArrayOf(
            0.90f, 0f, 0.02f, 0f, -8f,
            0f, 0.98f, 0.02f, 0f, -4f,
            0f, 0f, 1.12f, 0f, 10f,
            0f, 0f, 0f, 1f, 0f
        )
        FilterType.VIVID -> floatArrayOf(
            1.245f, -0.205f, -0.040f, 0f, 0f,
            -0.105f, 1.145f, -0.040f, 0f, 0f,
            -0.105f, -0.205f, 1.073f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    }

    /** 把 4x5 颜色矩阵作用于 RGBA Mat。 */
    private fun applyMatrix(src: Mat, m: FloatArray): Mat {
        val f = Mat()
        src.convertTo(f, CvType.CV_32F)
        val ch = ArrayList<Mat>()
        Core.split(f, ch)
        val r = ch[0]
        val g = ch[1]
        val b = ch[2]
        val a = if (ch.size > 3) ch[3] else null
        val outCh = ArrayList<Mat>()
        val t = Mat()
        for (c in 0 until 4) {
            val o = Mat()
            Core.multiply(r, Scalar.all(m[c * 5].toDouble()), o)
            Core.multiply(g, Scalar.all(m[c * 5 + 1].toDouble()), t)
            Core.add(o, t, o)
            Core.multiply(b, Scalar.all(m[c * 5 + 2].toDouble()), t)
            Core.add(o, t, o)
            if (a != null) {
                Core.multiply(a, Scalar.all(m[c * 5 + 3].toDouble()), t)
                Core.add(o, t, o)
            }
            Core.add(o, Scalar.all(m[c * 5 + 4].toDouble()), o)
            outCh.add(o)
        }
        val merged = Mat()
        Core.merge(outCh, merged)
        val out = Mat()
        merged.convertTo(out, CvType.CV_8U)
        f.release()
        merged.release()
        t.release()
        for (mch in ch) mch.release()
        return out
    }
}
