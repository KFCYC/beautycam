package com.example.beautycam.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PointF
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker

/**
 * MediaPipe Face Landmarker 封装。
 * 检测单张人脸并返回 478 个归一化(0..1)关键点；未检测到或模型缺失时返回 null（功能优雅降级）。
 */
class FaceLandmarkerHelper(private val context: Context) {

    private var landmarker: FaceLandmarker? = null

    fun init(): Boolean {
        if (landmarker != null) return true
        return try {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath("face_landmarker.task")
                .build()
            val options = FaceLandmarker.FaceLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.IMAGE)
                .setNumFaces(1)
                .setMinFaceDetectionConfidence(0.5f)
                .setMinFacePresenceConfidence(0.5f)
                .setMinTrackingConfidence(0.5f)
                .build()
            landmarker = FaceLandmarker.createFromOptions(context, options)
            true
        } catch (t: Throwable) {
            t.printStackTrace()
            false
        }
    }

    /** 返回人脸关键点（归一化 0..1），无人脸返回 null。 */
    fun detect(bitmap: Bitmap): List<PointF>? {
        if (landmarker == null && !init()) return null
        return try {
            val mpImage = BitmapImageBuilder(bitmap).build()
            val result = landmarker?.detect(mpImage) ?: return null
            val faces = result.faceLandmarks()
            if (faces == null || faces.isEmpty()) return null
            faces[0].landmarks()?.map { PointF(it.x(), it.y()) }
        } catch (t: Throwable) {
            t.printStackTrace()
            null
        }
    }

    fun close() {
        try {
            landmarker?.close()
        } catch (_: Throwable) {
        }
        landmarker = null
    }
}
