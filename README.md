# 轻颜修图（BeautyCam）— Android 开源修图 APP

仿「像素蛋糕」核心能力的本地离线修图应用：**一键美颜 / 智能调色 / 背景虚化·替换 / 裁剪 / 滤镜**。
全部基于开源组件（OpenCV + MediaPipe），**不依赖任何商业 API、不联网、不上传图片**，处理全程在手机本地完成。

---

## 一、功能与效果

| 功能 | 实现方式 | 说明 |
|---|---|---|
| 一键美颜 | OpenCV 肤色检测 + 双边滤波磨皮 / YCrCb 美白 / 暗斑检测祛痘 / 人脸关键点局部液化瘦脸 | 磨皮、美白、祛痘、瘦脸四项滑条独立调节 0~100 |
| 智能调色 | 自动曝光（平均亮度校正）/ 自动对比度（围绕中值拉伸）/ 饱和度 | 滑条 -100~100 控制强度 |
| 背景虚化 / 替换 | MediaPipe 自拍分割模型 + 高斯模糊 / 纯色填充 | 支持 7 种替换色，强度可调 |
| 裁剪 | 可视化裁剪框（拖动/缩放）+ 比例锁定 | 自由 / 1:1 / 3:4 / 4:3 / 9:16 / 16:9 |
| 滤镜 | 4x5 颜色矩阵 | 清新 / 复古 / 胶片 / 黑白 / 暖阳 / 冷调 / 鲜艳，强度可调 |
| 输入输出 | 系统相册（Photo Picker）+ 系统相机拍摄 | 保存到「相册/Pictures/BeautyCam」，无需存储权限（Android 10+） |
| 实时预览 | 后台线程渲染 1080px 预览，滑条实时更新，可取消旧任务 | 保存时渲染 2560px 全尺寸 |

> 说明：目标是把“像素蛋糕”的核心链路跑通、效果真实可用；并非逐像素复刻其算法。瘦脸、背景分割依赖人脸/人物检测成功，无人脸或模型缺失时对应功能自动降级为不生效，其余功能不受影响。

## 二、技术栈

- **语言 / UI**：Kotlin + Jetpack Compose（Material 3）
- **图像处理**：OpenCV 4.9.0（官方 Maven AAR，自动下载原生库）
- **机器学习**：MediaPipe Tasks Vision 0.10.14（Face Landmarker 478 关键点 + Selfie Segmenter 人物分割），模型由 Gradle 任务自动下载到 assets
- **最低系统**：Android 7.0（minSdk 24）；targetSdk 34（兼容 Android 13 / 澎湃 OS）
- **性能适配**：小米 10S（arm64-v8a，骁龙 865）默认包含 arm64-v8a ABI；全面屏/手势导航通过 `enableEdgeToEdge` + `navigationBarsPadding` 适配；预览/保存分级分辨率保证流畅

## 三、目录结构

```
BeautyCam/
├── settings.gradle.kts / build.gradle.kts / gradle.properties
├── gradle/wrapper/            # Gradle 8.7 wrapper（含 jar）
├── .github/workflows/build-apk.yml   # GitHub Actions 自动打包
└── app/
    ├── build.gradle.kts       # 依赖 + 模型自动下载任务 downloadModels
    └── src/main/
        ├── assets/            # face_landmarker.task / selfie_segmenter.tflite（首次构建自动下载）
        ├── java/com/example/beautycam/
        │   ├── MainActivity.kt / MainViewModel.kt / BeautyCamApp.kt
        │   ├── model/EditParams.kt        # 参数数据类
        │   ├── ml/OpenCVHelper.kt / FaceLandmarkerHelper.kt / SegmenterHelper.kt
        │   ├── engine/ImageEngine.kt / BeautyProcessor.kt / ColorProcessor.kt
        │   │        / FilterProcessor.kt / BackgroundProcessor.kt / CropProcessor.kt / MatOps.kt
        │   ├── ui/MainScreen.kt / ToolPanels.kt / CropOverlay.kt / theme/Theme.kt
        │   └── util/ImageLoader.kt / BitmapSaver.kt
        └── res/               # 主题、图标（自适应 + 低版本 PNG）、FileProvider 配置
```

---

## 四、在 Android Studio 中构建（从导入到出 APK）

### 前置要求
- **Android Studio**：Koala（2024.1）或更新版本（内置 JDK 17）
- 首次构建需联网：Gradle、依赖、OpenCV、MediaPipe、两个模型文件均会自动下载
- 不需要手动安装 NDK / OpenCV SDK / 不需要梯子（依赖来自 google()/mavenCentral()，模型来自 storage.googleapis.com）

### 步骤

1. **导入项目**
   - Android Studio → `File → Open` → 选择本目录 `BeautyCam` → `OK`
   - 弹出「Trust Project」时勾选 Trust

2. **等待 Gradle 同步**
   - 首次同步会下载 Gradle 8.7、AGP 8.5.2、依赖与模型（约 5~15 分钟，视网速）
   - 进度见底部状态栏；同步成功显示 `BUILD SUCCESSFUL`，无红色报错

3. **构建 APK**
   - 菜单 `Build → Build Bundle(s) / APK(s) → Build APK(s)`
   - 或右上角 Run ▶（连接小米 10S 真机可直接安装运行调试）
   - 完成后 APK 位于：`app/build/outputs/apk/debug/app-debug.apk`

4. **安装到小米 10S**
   - 开启「开发者选项」→「USB 调试」，用数据线连接电脑
   - Android Studio 直接点 Run；或把 APK 传到手机后点击安装
   - 安装第三方应用需在小米上开启「安装未知应用」权限（系统会提示）

### 常见问题

| 问题 | 解决 |
|---|---|
| 同步时提示 Gradle 版本不符 | 保持项目自带的 Gradle 8.7 wrapper，不要升级 |
| `Unable to resolve ... opencv / tasks-vision` | 确认网络可访问 `repo.maven.apache.org` 与 `dl.google.com`，`File → Sync Project` 重试 |
| 首次构建很慢 / 卡在下载模型 | 正常，模型约 3MB + 7MB；可先 `./gradlew downloadModels` 单独预下载 |
| 手机上瘦脸/背景不生效 | 多为未检测到人脸/人物，或模型未下载成功；其余功能不受影响 |
| APK 过大（约 60~80MB） | 只因 OpenCV 含多 ABI；只保留 arm64-v8a 可减半（见 `app/build.gradle.kts` 的 `ndk.abiFilters`） |

---

## 五、GitHub Actions 自动打包 APK（推荐，无需本机环境）

1. 新建 GitHub 仓库，把整个 `BeautyCam` 目录推送上去（`.github/workflows/build-apk.yml` 已内置）
2. 进入仓库 `Actions` 页 → 左侧 `Build APK` → `Run workflow`（或直接 push 到 main）
3. 约 8~15 分钟构建完成；在 `Actions → 本次运行 → Artifacts` 下载 `app-debug-apk.zip`，解压得到 `app-debug.apk`
4. 把 APK 传到小米 10S 安装即可

> 工作流说明：使用 `gradle/actions/setup-gradle@v3` 指定 Gradle 8.7，即使本机没有 wrapper 也能构建；构建时会自动执行 `downloadModels` 下载模型、`assembleDebug` 产出 APK 并上传为 Artifact。

## 六、在线构建 / 测试的其他途径

- **appetize.io / 在线模拟器**：这是 **APK 运行测试**平台（上传已构建的 APK 在云端浏览器里跑），**不能直接编译出 APK**。可把上一步 GitHub Actions 产出的 `app-debug.apk` 上传到 appetize.io 在线预览效果。
- **Codemagic / Bitrise / 腾讯云 CODING 等 CI**：都支持 Android 工程；核心步骤与上文 GitHub Actions 相同（JDK 17 → Gradle 8.7 → `gradle :app:assembleDebug`）。
- **GitHub Codespaces（云端 VS Code）**：打开仓库后运行终端命令即可构建：
  ```bash
  chmod +x gradlew && ./gradlew :app:assembleDebug
  # APK 在 app/build/outputs/apk/debug/app-debug.apk
  ```

## 七、手动命令行构建（Mac / Linux / Windows）

```bash
cd BeautyCam
chmod +x gradlew          # Windows 跳过
./gradlew :app:assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

---

## 八、技术要点速览

- **磨皮**：YCrCb 肤色阈值（Cr 133~173, Cb 77~127）生成蒙版 → `bilateralFilter` 保边磨皮 → 按蒙版混合
- **美白**：YCrCb 空间提亮 Y、降 Cr（减黄）、升 Cb（增蓝），按肤色蒙版混合
- **祛痘**：灰度中值滤波差值检测局部暗斑 → 仅对斑点区域做更强平滑
- **瘦脸**：Face Landmarker 下颌/脸颊 20 个关键点（MediaPipe 标准索引）→ 高斯加权位移场 → `remap` 局部液化（水平向脸心收拢）
- **背景**：Selfie Segmenter 输出人物蒙版（类别 1）→ 羽化 → 前景与高斯模糊/纯色背景按 alpha 混合
- **模型缺失优雅降级**：OpenCV/MediaPipe 初始化失败均不会崩溃，功能自动跳过

## 九、法律与合规

- 本项目使用的 OpenCV（Apache-2.0）与 MediaPipe（Apache-2.0）均为开源许可，可商用需自行确认。
- 图片处理完全本地进行，不上传、不联网，无隐私合规风险。
