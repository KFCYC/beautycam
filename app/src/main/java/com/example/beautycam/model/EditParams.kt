package com.example.beautycam.model

/** 美颜参数，各值范围 0..100（0 = 关闭）。 */
data class BeautyParams(
    val smooth: Int = 0,   // 磨皮
    val whiten: Int = 0,   // 美白
    val acne: Int = 0,     // 祛痘
    val slim: Int = 0      // 瘦脸
)

/** 智能调色参数，各值范围 -100..100（0 = 无调整）。 */
data class ColorParams(
    val exposure: Int = 0,    // 自动曝光
    val contrast: Int = 0,    // 自动对比度
    val saturation: Int = 0   // 饱和度
)

enum class FilterType(val label: String) {
    NONE("原图"),
    FRESH("清新"),
    RETRO("复古"),
    FILM("胶片"),
    BW("黑白"),
    WARM("暖阳"),
    COOL("冷调"),
    VIVID("鲜艳")
}

enum class BackgroundMode(val label: String) {
    NONE("无"),
    BLUR("虚化"),
    REPLACE("替换")
}

enum class ToolTab(val label: String) {
    BEAUTY("美颜"),
    COLOR("调色"),
    FILTER("滤镜"),
    BACKGROUND("背景"),
    CROP("裁剪")
}
