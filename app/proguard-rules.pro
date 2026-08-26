# 本工程未开启混淆（minifyEnabled=false），以下规则仅在开启混淆时生效
-keep class com.google.mediapipe.** { *; }
-keep class org.opencv.** { *; }
-keepclassmembers class * {
    native <methods>;
}
