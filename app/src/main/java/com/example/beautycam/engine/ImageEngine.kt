package com.example.beautycam.engine

import android.graphics.Bitmap
import android.graphics.PointF
import com.example.beautycam.ml.OpenCVHelper
import com.example.beautycam.model.BackgroundMode
import com.example.beautycam.model.BeautyParams
import com.example.beautycam.model.ColorParams
import com.example.beautycam.model.FilterType
import org.opencv.android.Utils
import org.opencv.core.Mat

/**
 * 图像处理编排：瘦脸 -> 磨皮/美白/祛痘 -> 智能调色 -> 滤镜 -> 背景。
 * 输入输出均为 ARGB_8888 Bitmap，全部离线处理。
 */
object ImageEngine {

    fun process(
        src: Bitmap,
        beauty: BeautyParams,
        color: ColorParams,
        filter: FilterType,
        filterStrength: Float,
        bgMode: BackgroundMode,
        bgColor: Int,
        bgStrength: Float,
        landmarks: List<PointF>?,   // 归一化(0..1)人脸关键点，可为空
        personMask: Mat?            // 人物灰度蒙版(CV_8UC1)，可为空
    ): Bitmap {
        if (!OpenCVHelper.init()) return src

        val srcMat = Mat()
        Utils.bitmapToMat(src, srcMat)
        var m = srcMat

        if (beauty.slim > 0 && !landmarks.isNullOrEmpty()) {
            m = BeautyProcessor.slim(m, landmarks, beauty.slim / 100f)
        }
        if (beauty.smooth > 0 || beauty.whiten > 0 || beauty.acne > 0) {
            m = BeautyProcessor.beautify(m, beauty)
        }
        if (color.exposure != 0 || color.contrast != 0 || color.saturation != 0) {
            m = ColorProcessor.process(m, color)
        }
        if (filter != FilterType.NONE) {
            m = FilterProcessor.apply(m, filter, filterStrength)
        }
        if (bgMode != BackgroundMode.NONE && personMask != null) {
            m = BackgroundProcessor.apply(m, personMask, bgMode, bgColor, bgStrength)
        }

        val out = Bitmap.createBitmap(m.cols(), m.rows(), Bitmap.Config.ARGB_8888)
        Utils.matToBitmap(m, out)
        m.release()
        return out
    }
}
