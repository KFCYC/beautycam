package com.example.beautycam.ml

import org.opencv.android.OpenCVLoader

/** OpenCV 原生库初始化（官方 Maven AAR，重复调用安全）。 */
object OpenCVHelper {

    @Volatile
    private var ready = false

    fun init(): Boolean {
        if (ready) return true
        return try {
            val ok = OpenCVLoader.initLocal()
            if (!ok) {
                // 兜底：直接加载 AAR 内置的原生库
                System.loadLibrary("opencv_java4")
            }
            ready = true
            true
        } catch (t: Throwable) {
            t.printStackTrace()
            false
        }
    }
}
