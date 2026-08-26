package com.example.beautycam.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.beautycam.MainViewModel
import com.example.beautycam.model.BackgroundMode
import com.example.beautycam.model.FilterType
import com.example.beautycam.model.ToolTab

/** 通用滑条行。 */
@Composable
fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    format: (Float) -> String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(56.dp)
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.weight(1f)
        )
        Text(
            format(value),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(48.dp),
            textAlign = TextAlign.End
        )
    }
}

/** 通用选择胶囊。 */
@Composable
fun SelectChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            label,
            color = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

/** 美颜面板：磨皮 / 美白 / 祛痘 / 瘦脸。 */
@Composable
fun BeautyPanel(vm: MainViewModel) {
    val b = vm.beauty.value
    Column {
        SliderRow("磨皮", b.smooth.toFloat(), 0f..100f,
            { vm.setBeauty(b.copy(smooth = it.toInt())) }) { it.toInt().toString() }
        SliderRow("美白", b.whiten.toFloat(), 0f..100f,
            { vm.setBeauty(b.copy(whiten = it.toInt())) }) { it.toInt().toString() }
        SliderRow("祛痘", b.acne.toFloat(), 0f..100f,
            { vm.setBeauty(b.copy(acne = it.toInt())) }) { it.toInt().toString() }
        SliderRow("瘦脸", b.slim.toFloat(), 0f..100f,
            { vm.setBeauty(b.copy(slim = it.toInt())) }) { it.toInt().toString() }
    }
}

/** 调色面板：曝光 / 对比度 / 饱和度（自动优化 + 滑条强度）。 */
@Composable
fun ColorPanel(vm: MainViewModel) {
    val c = vm.color.value
    Column {
        SliderRow("曝光", c.exposure.toFloat(), -100f..100f,
            { vm.setColor(c.copy(exposure = it.toInt())) }) { it.toInt().toString() }
        SliderRow("对比度", c.contrast.toFloat(), -100f..100f,
            { vm.setColor(c.copy(contrast = it.toInt())) }) { it.toInt().toString() }
        SliderRow("饱和度", c.saturation.toFloat(), -100f..100f,
            { vm.setColor(c.copy(saturation = it.toInt())) }) { it.toInt().toString() }
    }
}

/** 滤镜面板：预设滤镜 + 强度。 */
@Composable
fun FilterPanel(vm: MainViewModel) {
    val type = vm.filterType.value
    Column {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
            FilterType.entries.forEach { f ->
                SelectChip(f.label, f == type) { vm.setFilter(f) }
                Spacer(Modifier.width(6.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        SliderRow("强度", vm.filterStrength.value, 0f..1f,
            { vm.setFilterStrength(it) }) { "${(it * 100).toInt()}%" }
    }
}

/** 背景面板：无 / 虚化 / 替换 + 替换色 + 强度。 */
@Composable
fun BackgroundPanel(vm: MainViewModel) {
    val mode = vm.bgMode.value
    Column {
        Row(Modifier.padding(horizontal = 8.dp)) {
            BackgroundMode.entries.forEach { m ->
                SelectChip(m.label, m == mode) { vm.setBgMode(m) }
                Spacer(Modifier.width(6.dp))
            }
        }
        if (mode == BackgroundMode.REPLACE) {
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp)
            ) {
                Text("背景色", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.width(10.dp))
                val colors = listOf(
                    0xFF4CAF50.toInt(),
                    0xFF2196F3.toInt(),
                    0xFFF44336.toInt(),
                    0xFFFFC107.toInt(),
                    0xFF9C27B0.toInt(),
                    0xFF000000.toInt(),
                    0xFFFFFFFF.toInt()
                )
                colors.forEach { c ->
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(c))
                            .then(
                                if (vm.bgColor.value == c) {
                                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { vm.setBgColor(c) }
                    )
                    Spacer(Modifier.width(8.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        SliderRow("强度", vm.bgStrength.value, 0f..1f,
            { vm.setBgStrength(it) }) { "${(it * 100).toInt()}%" }
    }
}

/** 裁剪面板：比例选择 + 应用/取消。 */
@Composable
fun CropPanelContent(
    selectedAspect: Float,
    onSelectAspect: (Float) -> Unit,
    onApply: () -> Unit,
    onCancel: () -> Unit
) {
    Column(Modifier.padding(8.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            listOf(
                "自由" to 0f,
                "1:1" to 1f,
                "3:4" to 0.75f,
                "4:3" to 1.3333f,
                "9:16" to 0.5625f,
                "16:9" to 1.7778f
            ).forEach { (label, a) ->
                SelectChip(label, selectedAspect == a) { onSelectAspect(a) }
                Spacer(Modifier.width(6.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("取消") }
            Button(onClick = onApply, modifier = Modifier.weight(1f)) { Text("应用裁剪") }
        }
    }
}

/** 底部工具栏图标。 */
fun toolIcon(tab: ToolTab) = when (tab) {
    ToolTab.BEAUTY -> androidx.compose.material.icons.Icons.Filled.Face
    ToolTab.COLOR -> androidx.compose.material.icons.Icons.Filled.Palette
    ToolTab.FILTER -> androidx.compose.material.icons.Icons.Filled.Filter
    ToolTab.BACKGROUND -> androidx.compose.material.icons.Icons.Filled.Wallpaper
    ToolTab.CROP -> androidx.compose.material.icons.Icons.Filled.Crop
}
