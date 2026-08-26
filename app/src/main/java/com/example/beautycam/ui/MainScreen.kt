package com.example.beautycam.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.onSizeChanged
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.beautycam.MainViewModel
import com.example.beautycam.model.ToolTab
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(vm: MainViewModel) {
    val context = LocalContext.current
    var selectedTool by rememberSaveable { mutableStateOf(ToolTab.BEAUTY) }
    val baseImage by vm.baseImage
    val preview by vm.preview
    val isProcessing by vm.isProcessing

    // 裁剪状态（相对图像 0..1）
    var cropFrac by remember { mutableStateOf(RectF(0f, 0f, 1f, 1f)) }
    var cropAspect by remember { mutableStateOf(0f) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    // 换图后重置裁剪与工具
    LaunchedEffect(baseImage) {
        cropFrac = RectF(0f, 0f, 1f, 1f)
        cropAspect = 0f
        selectedTool = ToolTab.BEAUTY
    }

    // 相册选择（Photo Picker，无需存储权限）
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let { vm.loadImage(it) } }

    // 拍照（系统相机）
    val tempFile = remember { File(context.cacheDir, "camera/capture.jpg") }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok -> if (ok) vm.loadImage(Uri.fromFile(tempFile)) }

    // 保存：Android 7~9 需要 WRITE_EXTERNAL_STORAGE 运行时权限
    val savePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            doSave(vm, ::toast)
        } else {
            toast("需要存储权限才能保存")
        }
    }

    fun launchCamera() {
        tempFile.parentFile?.mkdirs()
        val uri = FileProvider.getUriForFile(
            context, context.packageName + ".fileprovider", tempFile
        )
        cameraLauncher.launch(uri)
    }

    fun onSaveClick() {
        if (baseImage == null) {
            toast("请先选择或拍摄一张图片")
            return
        }
        if (Build.VERSION.SDK_INT <= 28) {
            val perm = Manifest.permission.WRITE_EXTERNAL_STORAGE
            if (ContextCompat.checkSelfPermission(context, perm) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                doSave(vm, ::toast)
            } else {
                savePermissionLauncher.launch(perm)
            }
        } else {
            doSave(vm, ::toast)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("轻颜修图") },
                actions = {
                    IconButton(onClick = {
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = "相册")
                    }
                    IconButton(onClick = { launchCamera() }) {
                        Icon(Icons.Filled.PhotoCamera, contentDescription = "拍照")
                    }
                    IconButton(onClick = { onSaveClick() }) {
                        Icon(Icons.Filled.Save, contentDescription = "保存")
                    }
                }
            )
        },
        bottomBar = {
            Column(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
            ) {
                if (selectedTool != ToolTab.CROP) {
                    ToolPanelContent(selectedTool, vm)
                } else {
                    CropPanelContent(
                        selectedAspect = cropAspect,
                        onSelectAspect = { a ->
                            cropAspect = a
                            if (a > 0f && baseImage != null) {
                                cropFrac = centeredRectOfAspect(
                                    a, baseImage!!.width, baseImage!!.height
                                )
                            }
                        },
                        onApply = {
                            if (baseImage != null) {
                                val w = baseImage!!.width.toFloat()
                                val h = baseImage!!.height.toFloat()
                                vm.applyCrop(
                                    RectF(
                                        cropFrac.left * w, cropFrac.top * h,
                                        cropFrac.right * w, cropFrac.bottom * h
                                    )
                                )
                                selectedTool = ToolTab.BEAUTY
                            }
                        },
                        onCancel = { selectedTool = ToolTab.BEAUTY }
                    )
                }
                HorizontalDivider()
                ToolbarRow(selectedTool) { selectedTool = it }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color.Black)
                .onSizeChanged { containerSize = it }
        ) {
            if (preview != null) {
                Image(
                    bitmap = preview!!.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            } else {
                Column(
                    Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Filled.AddPhotoAlternate,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("从相册选择或拍照开始编辑", color = Color.White.copy(alpha = 0.6f))
                }
            }

            if (selectedTool == ToolTab.CROP && baseImage != null) {
                CropOverlay(
                    containerSize = containerSize,
                    imageWidth = baseImage!!.width,
                    imageHeight = baseImage!!.height,
                    cropFrac = cropFrac,
                    aspect = cropAspect,
                    onCropChange = { cropFrac = it }
                )
            }

            if (isProcessing) {
                CircularProgressIndicator(
                    Modifier.align(Alignment.Center),
                    color = Color.White
                )
            }
        }
    }
}

/** 执行保存并提示结果。 */
private fun doSave(vm: MainViewModel, toast: (String) -> Unit) {
    vm.saveImage { uri ->
        if (uri != null) toast("已保存到相册") else toast("保存失败")
    }
}

/** 各工具面板容器。 */
@Composable
fun ToolPanelContent(tool: ToolTab, vm: MainViewModel) {
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 208.dp)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 4.dp)
    ) {
        when (tool) {
            ToolTab.BEAUTY -> BeautyPanel(vm)
            ToolTab.COLOR -> ColorPanel(vm)
            ToolTab.FILTER -> FilterPanel(vm)
            ToolTab.BACKGROUND -> BackgroundPanel(vm)
            ToolTab.CROP -> {}
        }
    }
}

/** 底部工具栏：美颜 / 调色 / 滤镜 / 背景 / 裁剪。 */
@Composable
fun ToolbarRow(selected: ToolTab, onSelect: (ToolTab) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(vertical = 6.dp)
    ) {
        ToolTab.entries.forEach { tab ->
            val isSel = selected == tab
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelect(tab) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    toolIcon(tab),
                    contentDescription = tab.label,
                    tint = if (isSel) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    tab.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSel) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
