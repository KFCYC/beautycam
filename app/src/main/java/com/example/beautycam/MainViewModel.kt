package com.example.beautycam

import android.app.Application
import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.RectF
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.beautycam.engine.CropProcessor
import com.example.beautycam.engine.ImageEngine
import com.example.beautycam.ml.FaceLandmarkerHelper
import com.example.beautycam.ml.SegmenterHelper
import com.example.beautycam.model.BackgroundMode
import com.example.beautycam.model.BeautyParams
import com.example.beautycam.model.ColorParams
import com.example.beautycam.model.FilterType
import com.example.beautycam.util.BitmapSaver
import com.example.beautycam.util.ImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.imgproc.Imgproc

/**
 * 主 ViewModel：持有原图/工作图/预览图状态，负责 ML 特征（人脸关键点、人物蒙版）缓存
 * 与异步图像处理编排（预览 1080px、保存 2560px，均离线运行）。
 */
class MainViewModel(app: Application) : AndroidViewModel(app) {

    var fullImage by mutableStateOf<Bitmap?>(null)
        private set
    var baseImage by mutableStateOf<Bitmap?>(null)
        private set
    var preview by mutableStateOf<Bitmap?>(null)
        private set
    var isProcessing by mutableStateOf(false)
        private set

    val beauty = mutableStateOf(BeautyParams())
    val color = mutableStateOf(ColorParams())
    val filterType = mutableStateOf(FilterType.NONE)
    val filterStrength = mutableStateOf(0.6f)
    val bgMode = mutableStateOf(BackgroundMode.NONE)
    val bgColor = mutableStateOf(0xFF4CAF50.toInt())
    val bgStrength = mutableStateOf(0.5f)

    var cropRect by mutableStateOf<RectF?>(null)
        private set

    private var landmarks: List<PointF>? = null
    private var personMask: Mat? = null
    private var faceHelper: FaceLandmarkerHelper? = null
    private var segmenterHelper: SegmenterHelper? = null
    private var mlReady = false
    private var job: Job? = null

    // —— 图片加载 ——
    fun loadImage(uri: Uri) {
        viewModelScope.launch {
            isProcessing = true
            val loaded = withContext(Dispatchers.IO) {
                ImageLoader.load(getApplication(), uri)
            }
            if (loaded == null) {
                toast("图片加载失败")
                isProcessing = false
                return@launch
            }
            fullImage?.let { if (it != loaded) it.recycle() }
            baseImage?.let { if (it != loaded) it.recycle() }
            fullImage = loaded
            baseImage = loaded
            cropRect = null
            landmarks = null
            personMask?.release()
            personMask = null
            beauty.value = BeautyParams()
            color.value = ColorParams()
            filterType.value = FilterType.NONE
            bgMode.value = BackgroundMode.NONE
            ensureMl()
            computeMlFeatures()
            reprocess()
        }
    }

    private fun ensureMl() {
        if (!mlReady) {
            val app = getApplication<Application>()
            faceHelper = FaceLandmarkerHelper(app)
            segmenterHelper = SegmenterHelper(app)
            mlReady = true
        }
    }

    /** 后台计算人脸关键点 + 人物蒙版（结果以归一化/低分辨率形式缓存）。 */
    private fun computeMlFeatures() {
        val img = baseImage ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val detectBmp = ImageLoader.scaleDown(img, 640)
            val lm = faceHelper?.detect(detectBmp)
            val seg = segmenterHelper?.segment(detectBmp)
            val mask = seg?.let { bmp ->
                val m = Mat()
                Utils.bitmapToMat(bmp, m)
                val gray = Mat()
                Imgproc.cvtColor(m, gray, Imgproc.COLOR_RGBA2GRAY)
                m.release()
                gray
            }
            if (lm != null) landmarks = lm
            if (mask != null) {
                personMask?.release()
                personMask = mask
            }
            if (detectBmp != img) detectBmp.recycle()
            withContext(Dispatchers.Main) { reprocess() }
        }
    }

    // —— 参数更新（每次触发重新渲染预览） ——
    fun setBeauty(p: BeautyParams) {
        beauty.value = p
        reprocess()
    }

    fun setColor(p: ColorParams) {
        color.value = p
        reprocess()
    }

    fun setFilter(t: FilterType) {
        filterType.value = t
        reprocess()
    }

    fun setFilterStrength(v: Float) {
        filterStrength.value = v
        reprocess()
    }

    fun setBgMode(m: BackgroundMode) {
        bgMode.value = m
        reprocess()
    }

    fun setBgColor(c: Int) {
        bgColor.value = c
        reprocess()
    }

    fun setBgStrength(v: Float) {
        bgStrength.value = v
        reprocess()
    }

    /** 应用裁剪：裁剪 fullImage 生成新的 baseImage，并重算 ML 特征。 */
    fun applyCrop(rect: RectF) {
        val img = fullImage ?: return
        val clamped = clampRect(rect, img.width, img.height)
        val cropped = CropProcessor.crop(img, clamped)
        baseImage?.let { if (it != img) it.recycle() }
        baseImage = cropped
        cropRect = clamped
        landmarks = null
        personMask?.release()
        personMask = null
        computeMlFeatures()
        reprocess()
    }

    private fun clampRect(rect: RectF, w: Int, h: Int): RectF {
        val l = rect.left.coerceIn(0f, w.toFloat())
        val t = rect.top.coerceIn(0f, h.toFloat())
        val r = rect.right.coerceIn(l + 1, w.toFloat())
        val b = rect.bottom.coerceIn(t + 1, h.toFloat())
        return RectF(l, t, r, b)
    }

    /** 用当前参数渲染 1080px 预览（后台线程，可取消旧任务避免滑条卡顿）。 */
    private fun reprocess() {
        val img = baseImage ?: return
        job?.cancel()
        job = viewModelScope.launch {
            isProcessing = true
            val previewSrc = withContext(Dispatchers.Default) {
                if (img.width > 1080 || img.height > 1080) {
                    ImageLoader.scaleDown(img, 1080)
                } else {
                    img
                }
            }
            val out = withContext(Dispatchers.Default) {
                ImageEngine.process(
                    previewSrc,
                    beauty.value,
                    color.value,
                    filterType.value,
                    filterStrength.value,
                    bgMode.value,
                    bgColor.value,
                    bgStrength.value,
                    landmarks,
                    personMask
                )
            }
            val old = preview
            preview = out
            old?.let {
                if (it != img && it != previewSrc && it != out) it.recycle()
            }
            isProcessing = false
        }
    }

    /** 用当前参数渲染 2560px 全尺寸结果并保存到相册。 */
    fun saveImage(onDone: (Uri?) -> Unit) {
        val img = baseImage ?: return
        viewModelScope.launch {
            isProcessing = true
            val result = withContext(Dispatchers.Default) {
                val full = if (img.width > 2560 || img.height > 2560) {
                    ImageLoader.scaleDown(img, 2560)
                } else {
                    img
                }
                val processed = ImageEngine.process(
                    full,
                    beauty.value,
                    color.value,
                    filterType.value,
                    filterStrength.value,
                    bgMode.value,
                    bgColor.value,
                    bgStrength.value,
                    landmarks,
                    personMask
                )
                BitmapSaver.save(getApplication(), processed)
            }
            isProcessing = false
            onDone(result)
        }
    }

    private fun toast(msg: String) {
        Toast.makeText(getApplication(), msg, Toast.LENGTH_SHORT).show()
    }

    override fun onCleared() {
        super.onCleared()
        personMask?.release()
        faceHelper?.close()
        segmenterHelper?.close()
    }
}
