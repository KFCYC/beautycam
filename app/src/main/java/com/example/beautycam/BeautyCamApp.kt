package com.example.beautycam

import android.app.Application
import com.example.beautycam.ml.OpenCVHelper

class BeautyCamApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // 后台预加载 OpenCV 原生库，减少首次处理等待
        Thread {
            OpenCVHelper.init()
        }.start()
    }
}
