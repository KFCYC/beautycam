package com.example.beautycam.engine

import android.graphics.PointF
import com.example.beautycam.model.BeautyParams
import kotlin.math.exp
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

/**
 * 美颜处理：磨皮、美白、祛痘、瘦脸。
 * 全部基于 OpenCV 核心函数（bilateralFilter / medianBlur / remap / YCrCb 肤色检测），无需商业 API。
 */
object BeautyProcessor {

    // MediaPipe FaceMesh 下颌 / 脸颊轮廓关键点索引（用于瘦脸液化）
    private val JAW = intArrayOf(
        58, 172, 136, 150, 149, 176, 148, 152,
        377, 400, 378, 379, 397, 288, 361, 323, 93, 132, 234, 454
    )

    /** 依次执行磨皮 / 美白 / 祛痘（瘦脸由 ImageEngine 单独调用）。 */
    fun beautify(src: Mat, p: BeautyParams): Mat {
        var m = src
        val skin = skinMask(m)
        if (p.smooth > 0) m = smooth(m, skin, p.smooth / 100f)
        if (p.whiten > 0) m = whiten(m, skin, p.whiten / 100f)
        if (p.acne > 0) m = acne(m, skin, p.acne / 100f)
        skin.release()
        return m
    }

    /** 瘦脸：基于下颌关键点做局部液化，水平方向向脸中心收拢。 */
    fun slim(src: Mat, landmarks: List<PointF>, strength: Float): Mat {
        val w = src.cols()
        val h = src.rows()
        if (landmarks.size < 50) return src
        val scale = 0.5
        val mw = (w * scale).toInt()
        val mh = (h * scale).toInt()
        if (mw <= 0 || mh <= 0) return src

        // 脸中心 x = 全部关键点平均
        var cx = 0f
        for (lm in landmarks) cx += lm.x
        cx /= landmarks.size

        val sigma = (w * 0.055f).coerceAtLeast(8f)
        val sigma2 = 2f * sigma * sigma
        val maxPush = w * 0.06f * strength

        // 控制点：(x, y, 水平推动量)
        val ctrl = ArrayList<FloatArray>()
        for (idx in JAW) {
            if (idx < landmarks.size) {
                val lm = landmarks[idx]
                val dirX = (lm.x - cx) / (w / 2f).coerceAtLeast(1f)
                ctrl.add(floatArrayOf(lm.x, lm.y, dirX * maxPush))
            }
        }
        if (ctrl.isEmpty()) return src

        val invScale = 1.0 / scale
        val sigma2d = sigma2.toDouble()
        val mapX = Mat(mh, mw, CvType.CV_32FC1)
        val mapY = Mat(mh, mw, CvType.CV_32FC1)
        val bx = FloatArray(mw * mh)
        val by = FloatArray(mw * mh)
        val ctrlArr = ctrl.toTypedArray()
        var i = 0
        for (yy in 0 until mh) {
            val fy = yy * invScale
            for (xx in 0 until mw) {
                val fx = xx * invScale
                var dx = 0.0
                var sw = 0.0
                for (c in ctrlArr) {
                    val ddx = fx - c[0]
                    val ddy = fy - c[1]
                    val wgt = exp(-(ddx * ddx + ddy * ddy).toDouble() / sigma2d)
                    dx += wgt * c[2]
                    sw += wgt
                }
                if (sw > 1e-6) dx /= sw
                bx[i] = (fx + dx).toFloat()
                by[i] = fy
                i++
            }
        }
        mapX.put(0, 0, bx)
        mapY.put(0, 0, by)

        val fullX = Mat()
        val fullY = Mat()
        Imgproc.resize(mapX, fullX, Size(w.toDouble(), h.toDouble()), 0.0, 0.0, Imgproc.INTER_LINEAR)
        Imgproc.resize(mapY, fullY, Size(w.toDouble(), h.toDouble()), 0.0, 0.0, Imgproc.INTER_LINEAR)
        val out = Mat()
        Imgproc.remap(src, out, fullX, fullY, Imgproc.INTER_LINEAR, Core.BORDER_REPLICATE)
        mapX.release()
        mapY.release()
        fullX.release()
        fullY.release()
        return out
    }

    /** 肤色蒙版（YCrCb 阈值），输出 8U 单通道，255=皮肤。 */
    private fun skinMask(src: Mat): Mat {
        val ycrcb = Mat()
        Imgproc.cvtColor(src, ycrcb, Imgproc.COLOR_RGBA2YCrCb)
        val ch = ArrayList<Mat>()
        Core.split(ycrcb, ch)
        val cr = Mat()
        Core.inRange(ch[1], Scalar(133.0), Scalar(173.0), cr)
        val cb = Mat()
        Core.inRange(ch[2], Scalar(77.0), Scalar(127.0), cb)
        Core.bitwise_and(cr, cb, cr)
        val kernel = Mat.ones(3, 3, CvType.CV_8U)
        Imgproc.erode(cr, cr, kernel)
        Imgproc.dilate(cr, cr, kernel)
        Imgproc.dilate(cr, cr, kernel)
        kernel.release()
        ycrcb.release()
        cb.release()
        for (m in ch) m.release()
        return cr
    }

    /** 磨皮：双边滤波（保边磨皮）+ 蒙版混合。 */
    private fun smooth(src: Mat, skin: Mat, strength: Float): Mat {
        val blur = Mat()
        Imgproc.bilateralFilter(src, blur, 9, 50.0, 50.0)
        // 蒙版 = 肤色*0.8 + 0.2，保证皮肤强磨、整体轻微柔化
        val mask = MatOps.maskToFloat(skin, 0.8f, 0.2f)
        Core.multiply(mask, Scalar.all(strength.toDouble()), mask)
        val out = MatOps.blendToward(src, blur, mask)
        blur.release()
        mask.release()
        return out
    }

    /** 美白：YCrCb 空间提亮 + 减黄（降低 Cr）+ 增蓝（提高 Cb），按肤色蒙版混合。 */
    private fun whiten(src: Mat, skin: Mat, strength: Float): Mat {
        val ycrcb = Mat()
        Imgproc.cvtColor(src, ycrcb, Imgproc.COLOR_RGBA2YCrCb)
        val ch = ArrayList<Mat>()
        Core.split(ycrcb, ch)
        val y = Mat()
        ch[0].convertTo(y, CvType.CV_32F)
        Core.multiply(y, Scalar.all(1.0 + 0.30 * strength), y)
        Core.min(y, Scalar.all(255.0), y)
        val cr = Mat()
        ch[1].convertTo(cr, CvType.CV_32F)
        Core.subtract(cr, Scalar.all(14.0 * strength), cr)
        Core.min(cr, Scalar.all(255.0), cr)
        Core.max(cr, Scalar.all(0.0), cr)
        val cb = Mat()
        ch[2].convertTo(cb, CvType.CV_32F)
        Core.add(cb, Scalar.all(8.0 * strength), cb)
        Core.min(cb, Scalar.all(255.0), cb)
        Core.max(cb, Scalar.all(0.0), cb)
        val y8 = Mat()
        y.convertTo(y8, CvType.CV_8U)
        val cr8 = Mat()
        cr.convertTo(cr8, CvType.CV_8U)
        val cb8 = Mat()
        cb.convertTo(cb8, CvType.CV_8U)
        // 仅合并 Y/Cr/Cb 三个通道再转回 RGBA（cvtColor YCrCb2RGBA 需要 3 通道输入）
        val merged = Mat()
        Core.merge(listOf(y8, cr8, cb8), merged)
        val whitened = Mat()
        Imgproc.cvtColor(merged, whitened, Imgproc.COLOR_YCrCb2RGBA)
        val mask = MatOps.maskToFloat(skin, 0.9f, 0f)
        Core.multiply(mask, Scalar.all(strength.toDouble()), mask)
        val out = MatOps.blendToward(src, whitened, mask)
        ycrcb.release()
        merged.release()
        whitened.release()
        mask.release()
        for (m in ch) m.release()
        return out
    }

    /** 祛痘：检测皮肤暗斑（局部亮度明显低于邻域中值）后局部强柔化。 */
    private fun acne(src: Mat, skin: Mat, strength: Float): Mat {
        val gray = Mat()
        Imgproc.cvtColor(src, gray, Imgproc.COLOR_RGBA2GRAY)
        val local = Mat()
        Imgproc.medianBlur(gray, local, 5)
        val diff = Mat()
        Core.subtract(local, gray, diff)
        val spot = Mat()
        Imgproc.threshold(diff, spot, 12.0, 255.0, Imgproc.THRESH_BINARY)
        val spotSkin = Mat()
        Core.bitwise_and(spot, skin, spotSkin)
        // 斑点区域做较强中值滤波平滑
        val spotSmooth = Mat()
        Imgproc.medianBlur(src, spotSmooth, 7)
        val mask = MatOps.maskToFloat(spotSkin, 1f, 0f)
        Core.multiply(mask, Scalar.all(strength.toDouble()), mask)
        val out = MatOps.blendToward(src, spotSmooth, mask)
        gray.release()
        local.release()
        diff.release()
        spot.release()
        spotSkin.release()
        spotSmooth.release()
        mask.release()
        return out
    }
}
