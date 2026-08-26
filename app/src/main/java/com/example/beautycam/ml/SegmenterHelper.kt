package com.example.beautycam.ml

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenter

/**
 * MediaPipe Image Segmenter（自拍分割模型）封装。
 * 返回灰度蒙版 Bitmap：人物区域为白色(255)、背景为黑色(0)。模型缺失时返回 null（功能优雅降级）。
 */
class SegmenterHelper(private val context: Context) {

    private var segmenter: ImageSegmenter? = null

    fun init(): Boolean {
        if (segmenter != null) return true
        return try {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath("selfie_segmenter.tflite")
                .build()
            val options = ImageSegmenter.ImageSegmenterOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.IMAGE)
                .setOutputCategoryMask(true)
                .setOutputConfidenceMasks(false)
                .build()
            segmenter = ImageSegmenter.createFromOptions(context, options)
            true
        } catch (t: Throwable) {
            t.printStackTrace()
            false
        }
    }

    /** 返回人物灰度蒙版（白=人，黑=背景）。 */
    fun segment(bitmap: Bitmap): Bitmap? {
        if (segmenter == null && !init()) return null
        return try {
            val mpImage = BitmapImageBuilder(bitmap).build()
            val result = segmenter?.segment(mpImage) ?: return null
            val catMask = result.categoryMask() ?: return null
            val gray = mpImageToGray(catMask) ?: return null
            // selfie 分割模型：类别 0=背景，1=人物
            val pixels = IntArray(gray.width * gray.height)
            gray.getPixels(pixels, 0, gray.width, 0, 0, gray.width, gray.height)
            for (i in pixels.indices) {
                val v = pixels[i] and 0xff
                pixels[i] = if (v == 1) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
            }
            Bitmap.createBitmap(pixels, gray.width, gray.height, Bitmap.Config.ARGB_8888)
        } catch (t: Throwable) {
            t.printStackTrace()
            null
        }
    }

    /** 把 MediaPipe 输出的单通道 MPImage 转成灰度 Bitmap（始终从像素缓冲读取，格式确定）。 */
    private fun mpImageToGray(mp: MPImage): Bitmap? {
        return try {
            val plane = mp.planes[0]
            val buffer = plane.buffer
            val w = mp.width
            val h = mp.height
            val rowStride = plane.rowStride
            val pixelStride = plane.pixelStride
            val src = ByteArray(rowStride * h)
            buffer.rewind()
            buffer.get(src)
            val pixels = IntArray(w * h)
            for (y in 0 until h) {
                var idx = y * rowStride
                for (x in 0 until w) {
                    val v = src[idx].toInt() and 0xff
                    pixels[y * w + x] = (v shl 24) or (v shl 16) or (v shl 8) or v
                    idx += pixelStride
                }
            }
            Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        } catch (t: Throwable) {
            null
        }
    }

    fun close() {
        try {
            segmenter?.close()
        } catch (_: Throwable) {
        }
        segmenter = null
    }
}
