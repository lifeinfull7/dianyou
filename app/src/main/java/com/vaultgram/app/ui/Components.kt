package com.vaultgram.app.ui

import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.vaultgram.app.data.backup.RestoreMode
import com.vaultgram.app.data.backup.StorageStats
import com.vaultgram.app.data.local.ChatWithLastMessage
import com.vaultgram.app.data.local.MessageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.vaultgram.app.ui.theme.LocalVaultPalette
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val PresetEmojis = listOf(
    "✉️", "🔒", "💬", "📸", "🎬", "📝",
    "💡", "📁", "🛡️", "🌟", "🔖", "🏡"
)

val PresetColors = listOf(
    0xFFC86B3C, 0xFFD97706, 0xFF2AABEE, 0xFF10B981,
    0xFF8B5CF6, 0xFFEC4899, 0xFFEF4444, 0xFF06B6D4
)

fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(Locale.US, "%.2f MB", mb)
    return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}

fun formatTime(timestamp: Long): String {
    val sdf = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

fun formatFullDateTime(timestamp: Long): String {
    val sdf = SimpleDateFormat("yyyy年MM月dd日 HH:mm:ss", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

fun highlightKeyword(
    text: String,
    query: String,
    highlightBg: Color,
    highlightFg: Color
): AnnotatedString {
    val q = query.trim()
    if (q.isEmpty() || text.isEmpty()) return AnnotatedString(text)
    val lowerText = text.lowercase(Locale.getDefault())
    val lowerQuery = q.lowercase(Locale.getDefault())
    return buildAnnotatedString {
        var cursor = 0
        while (cursor < text.length) {
            val matchIndex = lowerText.indexOf(lowerQuery, cursor)
            if (matchIndex < 0) {
                append(text.substring(cursor))
                break
            }
            if (matchIndex > cursor) {
                append(text.substring(cursor, matchIndex))
            }
            withStyle(
                SpanStyle(
                    background = highlightBg,
                    color = highlightFg,
                    fontWeight = FontWeight.Bold
                )
            ) {
                append(text.substring(matchIndex, matchIndex + q.length))
            }
            cursor = matchIndex + q.length
        }
    }
}

@Composable
private fun IconAndColorPickerSection(
    emoji: String,
    onEmojiChange: (String) -> Unit,
    colorHex: Long,
    onColorChange: (Long) -> Unit
) {
    val palette = LocalVaultPalette.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Color(colorHex)),
                contentAlignment = Alignment.Center
            ) {
                Text(emoji.ifBlank { "✉️" }, fontSize = 22.sp)
            }
            OutlinedTextField(
                value = emoji,
                onValueChange = { input ->
                    if (input.length <= 4) onEmojiChange(input)
                },
                label = { Text("自定义图标 / 汉字") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Text("预设图标", color = palette.textSecondary, fontSize = 12.sp)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PresetEmojis.chunked(6).forEach { rowEmojis ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    rowEmojis.forEach { e ->
                        val selected = emoji == e
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) palette.accent.copy(alpha = 0.25f) else palette.bgDeep
                                )
                                .then(
                                    if (selected) Modifier.border(1.5.dp, palette.accent, CircleShape)
                                    else Modifier
                                )
                                .clickable { onEmojiChange(e) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(e, fontSize = 18.sp)
                        }
                    }
                }
            }
        }

        Text("主题色", color = palette.textSecondary, fontSize = 12.sp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PresetColors.forEach { c ->
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(c))
                        .clickable { onColorChange(c) },
                    contentAlignment = Alignment.Center
                ) {
                    if (colorHex == c) {
                        Text("✓", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun ChatEditorDialog(
    title: String,
    initialName: String = "",
    initialEmoji: String = "✉️",
    initialColor: Long = 0xFFC86B3C,
    initialDescription: String = "",
    showSetAsDefaultOption: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (name: String, emoji: String, colorHex: Long, description: String, saveAsDefault: Boolean) -> Unit
) {
    val palette = LocalVaultPalette.current
    var name by remember { mutableStateOf(initialName) }
    var emoji by remember { mutableStateOf(initialEmoji) }
    var colorHex by remember { mutableLongStateOf(initialColor) }
    var description by remember { mutableStateOf(initialDescription) }
    var saveAsDefault by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.bgSurface,
        title = { Text(title, color = palette.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("聊天 / 群组名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("备注（可选）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                IconAndColorPickerSection(
                    emoji = emoji,
                    onEmojiChange = { emoji = it },
                    colorHex = colorHex,
                    onColorChange = { colorHex = it }
                )
                if (showSetAsDefaultOption) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { saveAsDefault = !saveAsDefault },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = saveAsDefault,
                            onCheckedChange = { saveAsDefault = it }
                        )
                        Text(
                            text = "将该图标与颜色设为默认建群图标",
                            color = palette.textPrimary,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onConfirm(name, emoji.ifBlank { "✉️" }, colorHex, description, saveAsDefault)
                    }
                },
                enabled = name.isNotBlank()
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = palette.textSecondary)
            }
        }
    )
}

@Composable
fun DefaultGroupIconDialog(
    currentEmoji: String,
    currentColor: Long,
    onDismiss: () -> Unit,
    onSave: (emoji: String, colorHex: Long) -> Unit
) {
    val palette = LocalVaultPalette.current
    var emoji by remember { mutableStateOf(currentEmoji) }
    var colorHex by remember { mutableLongStateOf(currentColor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.bgSurface,
        title = {
            Column {
                Text("设置默认建群图标", color = palette.textPrimary, fontWeight = FontWeight.Bold)
                Text(
                    "之后新建聊天/群组时将自动使用该图标与主题色",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                IconAndColorPickerSection(
                    emoji = emoji,
                    onEmojiChange = { emoji = it },
                    colorHex = colorHex,
                    onColorChange = { colorHex = it }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(emoji.ifBlank { "✉️" }, colorHex)
                    onDismiss()
                }
            ) {
                Text("设为默认")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = palette.textSecondary)
            }
        }
    )
}

@Composable
fun BackupRestoreDialog(
    stats: StorageStats,
    onDismiss: () -> Unit,
    onExportClick: () -> Unit,
    onRestoreClick: (RestoreMode) -> Unit
) {
    val palette = LocalVaultPalette.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.bgSurface,
        title = {
            Column {
                Text("本地备份与恢复 (.vgram)", color = palette.textPrimary, fontWeight = FontWeight.Bold)
                Text(
                    "纯离线打包 · 无损原图原视频",
                    color = palette.offlineGreen,
                    fontSize = 12.sp
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.bgDeep)
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("当前本机电邮数据", color = palette.textSecondary, fontSize = 12.sp)
                        Text(
                            "聊天室：${stats.chatCount} 个 · 消息：${stats.messageCount} 条",
                            color = palette.textPrimary,
                            fontSize = 14.sp
                        )
                        Text(
                            "原图/视频文件：${stats.mediaCount} 个 · 占用 ${formatBytes(stats.totalMediaBytes)}",
                            color = palette.textPrimary,
                            fontSize = 14.sp
                        )
                    }
                }

                Button(
                    onClick = {
                        onDismiss()
                        onExportClick()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("导出全量本地备份 (.vgram)")
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onRestoreClick(RestoreMode.MERGE)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("合并导入备份（保留现有聊天）")
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onRestoreClick(RestoreMode.OVERWRITE)
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.dangerRed),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("覆盖恢复备份（清空后还原）")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭", color = palette.textSecondary)
            }
        }
    )
}

private data class LoadedImageVisual(
    val width: Int,
    val height: Int,
    val isLongImage: Boolean,
    val tiles: List<ImageBitmap> = emptyList()
)

private suspend fun loadImageVisual(file: File): LoadedImageVisual? = withContext(Dispatchers.IO) {
    runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        if (rawW <= 0 || rawH <= 0) return@runCatching null

        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val isRotated = orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
            orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
            orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
            orientation == ExifInterface.ORIENTATION_TRANSVERSE

        val displayW = if (isRotated) rawH else rawW
        val displayH = if (isRotated) rawW else rawH
        val isLongImage = displayH.toFloat() / displayW.toFloat() >= 2.2f

        // 长截图采用原生 BitmapRegionDecoder 分块高清解码，避免模糊与 GPU 纹理超限
        val tiles = mutableListOf<ImageBitmap>()
        if (isLongImage && orientation == ExifInterface.ORIENTATION_NORMAL) {
            runCatching {
                val decoder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    BitmapRegionDecoder.newInstance(file.absolutePath)
                } else {
                    @Suppress("DEPRECATION")
                    BitmapRegionDecoder.newInstance(file.absolutePath, false)
                }
                try {
                    var sample = 1
                    while (rawW / sample > 1440) {
                        sample *= 2
                    }
                    val stripHeight = 2048 * sample
                    var top = 0
                    val decodeOpts = BitmapFactory.Options().apply {
                        inSampleSize = sample
                    }
                    while (top < rawH) {
                        val bottom = minOf(top + stripHeight, rawH)
                        val bmp = decoder.decodeRegion(Rect(0, top, rawW, bottom), decodeOpts)
                        if (bmp != null) {
                            tiles.add(bmp.asImageBitmap())
                        }
                        top = bottom
                    }
                } finally {
                    decoder.recycle()
                }
            }
        }

        LoadedImageVisual(
            width = displayW,
            height = displayH,
            isLongImage = isLongImage,
            tiles = tiles
        )
    }.getOrNull()
}

@Composable
fun MediaViewerDialog(
    initialMessage: MessageEntity,
    imageMessages: List<MessageEntity>,
    getMediaFile: (String) -> File,
    onDismiss: () -> Unit,
    onDownloadOriginal: (MessageEntity) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            val isImageMode = initialMessage.type == "IMAGE"
            val gallery = remember(initialMessage.id, imageMessages) {
                if (isImageMode) {
                    if (imageMessages.any { it.id == initialMessage.id }) imageMessages
                    else listOf(initialMessage)
                } else {
                    listOf(initialMessage)
                }
            }
            val initialIndex = remember(initialMessage.id, gallery) {
                gallery.indexOfFirst { it.id == initialMessage.id }.coerceAtLeast(0)
            }
            val pagerState = rememberPagerState(initialPage = initialIndex) { gallery.size }
            val currentMessage = if (isImageMode) {
                gallery.getOrElse(pagerState.currentPage) { initialMessage }
            } else {
                initialMessage
            }

            var isCurrentPageZoomed by remember { mutableStateOf(false) }
            var currentPageCanScrollTop by remember { mutableStateOf(false) }
            var scrollToTopSignal by remember { mutableIntStateOf(0) }

            LaunchedEffect(pagerState.currentPage) {
                isCurrentPageZoomed = false
                currentPageCanScrollTop = false
            }

            if (isImageMode) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !isCurrentPageZoomed,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val pageMsg = gallery[page]
                    val pageFile = pageMsg.mediaFileName?.let { getMediaFile(it) }
                    val scope = rememberCoroutineScope()

                    var loadedVisual by remember(pageMsg.id) { mutableStateOf<LoadedImageVisual?>(null) }
                    var containerSize by remember(pageMsg.id) { mutableStateOf(IntSize.Zero) }
                    var scale by remember(pageMsg.id) { mutableFloatStateOf(1f) }
                    val offsetXAnim = remember(pageMsg.id) { Animatable(0f) }
                    val offsetYAnim = remember(pageMsg.id) { Animatable(0f) }

                    val latestVisual by rememberUpdatedState(loadedVisual)
                    val latestContainerSize by rememberUpdatedState(containerSize)
                    val latestCurrentPage by rememberUpdatedState(pagerState.currentPage)

                    LaunchedEffect(pageFile?.absolutePath) {
                        if (pageFile != null && pageFile.exists()) {
                            loadedVisual = loadImageVisual(pageFile)
                        }
                    }

                    fun computeMaxOffsets(targetScale: Float): Pair<Float, Float> {
                        val cw = latestContainerSize.width.toFloat()
                        val ch = latestContainerSize.height.toFloat()
                        if (cw <= 0f || ch <= 0f) return 0f to 0f
                        val visual = latestVisual
                        val fittedW: Float
                        val fittedH: Float
                        if (visual != null && visual.width > 0 && visual.height > 0) {
                            val imgRatio = visual.width.toFloat() / visual.height.toFloat()
                            val boxRatio = cw / ch
                            if (imgRatio > boxRatio) {
                                fittedW = cw
                                fittedH = cw / imgRatio
                            } else {
                                fittedH = ch
                                fittedW = ch * imgRatio
                            }
                        } else {
                            fittedW = cw
                            fittedH = ch
                        }
                        val maxX = ((fittedW * targetScale - cw) / 2f).coerceAtLeast(0f)
                        val maxY = ((fittedH * targetScale - ch) / 2f).coerceAtLeast(0f)
                        return maxX to maxY
                    }

                    fun computeFitWidthScale(): Float {
                        val cw = latestContainerSize.width.toFloat()
                        val ch = latestContainerSize.height.toFloat()
                        val visual = latestVisual ?: return 2.5f
                        if (cw <= 0f || ch <= 0f || visual.width <= 0 || visual.height <= 0) return 2.5f
                        val imgRatio = visual.width.toFloat() / visual.height.toFloat()
                        val boxRatio = cw / ch
                        return if (imgRatio < boxRatio) {
                            (boxRatio / imgRatio).coerceIn(1f, 20f)
                        } else {
                            2.5f
                        }
                    }

                    fun computeMaxAllowedScale(): Float {
                        return maxOf(6f, computeFitWidthScale() * 3f).coerceAtMost(25f)
                    }

                    fun syncZoomFlags(newScale: Float) {
                        if (latestCurrentPage == page) {
                            val (_, maxY) = computeMaxOffsets(newScale)
                            isCurrentPageZoomed = newScale > 1.01f
                            currentPageCanScrollTop = newScale > 1.01f && maxY > 10f
                        }
                    }

                    LaunchedEffect(pagerState.currentPage, scale, containerSize, loadedVisual) {
                        if (pagerState.currentPage != page) {
                            scale = 1f
                            offsetXAnim.updateBounds(null, null)
                            offsetYAnim.updateBounds(null, null)
                            offsetXAnim.snapTo(0f)
                            offsetYAnim.snapTo(0f)
                        } else {
                            syncZoomFlags(scale)
                        }
                    }

                    LaunchedEffect(scrollToTopSignal) {
                        if (scrollToTopSignal > 0 && pagerState.currentPage == page) {
                            val (_, maxY) = computeMaxOffsets(scale)
                            offsetYAnim.stop()
                            offsetYAnim.updateBounds(-maxY, maxY)
                            offsetYAnim.animateTo(maxY)
                        }
                    }

                    if (pageFile != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .onSizeChanged { containerSize = it }
                                .pointerInput(pageMsg.id) {
                                    detectTapGestures(
                                        onDoubleTap = {
                                            scope.launch {
                                                offsetXAnim.stop()
                                                offsetYAnim.stop()
                                                if (scale > 1.05f) {
                                                    scale = 1f
                                                    syncZoomFlags(1f)
                                                    offsetXAnim.updateBounds(null, null)
                                                    offsetYAnim.updateBounds(null, null)
                                                    offsetXAnim.snapTo(0f)
                                                    offsetYAnim.snapTo(0f)
                                                } else {
                                                    val visual = latestVisual
                                                    val maxAllowed = computeMaxAllowedScale()
                                                    val targetScale = if (visual?.isLongImage == true) {
                                                        maxOf(2.5f, computeFitWidthScale()).coerceAtMost(maxAllowed)
                                                    } else {
                                                        2.5f
                                                    }
                                                    scale = targetScale
                                                    syncZoomFlags(targetScale)
                                                    val (newMaxX, newMaxY) = computeMaxOffsets(targetScale)
                                                    offsetXAnim.updateBounds(-newMaxX, newMaxX)
                                                    offsetYAnim.updateBounds(-newMaxY, newMaxY)
                                                    offsetXAnim.snapTo(0f)
                                                    // 长截图双击放大后自动定位到最顶端，方便从上往下顺畅阅读
                                                    offsetYAnim.snapTo(
                                                        if (visual?.isLongImage == true) newMaxY else 0f
                                                    )
                                                }
                                            }
                                        }
                                    )
                                }
                                .pointerInput(pageMsg.id) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        if (scale > 1.01f) {
                                            scope.launch {
                                                offsetXAnim.stop()
                                                offsetYAnim.stop()
                                            }
                                        }
                                        val velocityTracker = VelocityTracker()
                                        var currentX = offsetXAnim.value
                                        var currentY = offsetYAnim.value
                                        var hasDraggedSingleFinger = false
                                        var hadMultiTouch = false

                                        do {
                                            val event = awaitPointerEvent()
                                            val pressedChanges = event.changes.filter { it.pressed }
                                            val pointerCount = pressedChanges.size
                                            if (pointerCount > 1) {
                                                hadMultiTouch = true
                                            }

                                            if (pointerCount > 1 || scale > 1.01f) {
                                                val zoomChange = event.calculateZoom()
                                                val panChange = event.calculatePan()
                                                val maxAllowed = computeMaxAllowedScale()
                                                val newScale = (scale * zoomChange).coerceIn(1f, maxAllowed)
                                                val (maxX, maxY) = computeMaxOffsets(newScale)

                                                if (newScale > 1.01f) {
                                                    currentX = (currentX + panChange.x).coerceIn(-maxX, maxX)
                                                    currentY = (currentY + panChange.y).coerceIn(-maxY, maxY)
                                                    val snapX = currentX
                                                    val snapY = currentY
                                                    scale = newScale
                                                    syncZoomFlags(newScale)
                                                    scope.launch {
                                                        offsetXAnim.updateBounds(-maxX, maxX)
                                                        offsetYAnim.updateBounds(-maxY, maxY)
                                                        offsetXAnim.snapTo(snapX)
                                                        offsetYAnim.snapTo(snapY)
                                                    }
                                                    if (pointerCount == 1 && !hadMultiTouch) {
                                                        val ch = pressedChanges.first()
                                                        velocityTracker.addPosition(ch.uptimeMillis, ch.position)
                                                        if (panChange != Offset.Zero) {
                                                            hasDraggedSingleFinger = true
                                                        }
                                                    }
                                                    event.changes.forEach {
                                                        if (it.positionChanged()) it.consume()
                                                    }
                                                } else {
                                                    currentX = 0f
                                                    currentY = 0f
                                                    scale = 1f
                                                    syncZoomFlags(1f)
                                                    scope.launch {
                                                        offsetXAnim.updateBounds(null, null)
                                                        offsetYAnim.updateBounds(null, null)
                                                        offsetXAnim.snapTo(0f)
                                                        offsetYAnim.snapTo(0f)
                                                    }
                                                    if (pointerCount > 1) {
                                                        event.changes.forEach {
                                                            if (it.positionChanged()) it.consume()
                                                        }
                                                    }
                                                }
                                            }
                                        } while (event.changes.any { it.pressed })

                                        if (hasDraggedSingleFinger && !hadMultiTouch && scale > 1.01f) {
                                            val velocity = velocityTracker.calculateVelocity()
                                            val (maxX, maxY) = computeMaxOffsets(scale)
                                            scope.launch {
                                                offsetXAnim.updateBounds(-maxX, maxX)
                                                offsetXAnim.animateDecay(
                                                    initialVelocity = velocity.x,
                                                    animationSpec = exponentialDecay(frictionMultiplier = 1.8f)
                                                )
                                            }
                                            scope.launch {
                                                offsetYAnim.updateBounds(-maxY, maxY)
                                                offsetYAnim.animateDecay(
                                                    initialVelocity = velocity.y,
                                                    animationSpec = exponentialDecay(frictionMultiplier = 1.8f)
                                                )
                                            }
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            val visual = loadedVisual
                            if (visual != null && visual.isLongImage && visual.tiles.isNotEmpty()) {
                                val imgRatio = visual.width.toFloat() / visual.height.toFloat()
                                Column(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .aspectRatio(imgRatio, matchHeightConstraintsFirst = true)
                                        .graphicsLayer(
                                            scaleX = scale,
                                            scaleY = scale,
                                            translationX = offsetXAnim.value,
                                            translationY = offsetYAnim.value
                                        )
                                ) {
                                    visual.tiles.forEach { tile ->
                                        Image(
                                            bitmap = tile,
                                            contentDescription = pageMsg.originalFileName,
                                            contentScale = ContentScale.FillBounds,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(tile.height.toFloat())
                                        )
                                    }
                                }
                            } else {
                                AsyncImage(
                                    model = pageFile,
                                    contentDescription = pageMsg.originalFileName,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer(
                                            scaleX = scale,
                                            scaleY = scale,
                                            translationX = offsetXAnim.value,
                                            translationY = offsetYAnim.value
                                        )
                                )
                            }
                        }
                    }
                }
            } else if (initialMessage.type == "VIDEO") {
                val videoFile = initialMessage.mediaFileName?.let { getMediaFile(it) }
                if (videoFile != null) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                setVideoURI(Uri.fromFile(videoFile))
                                setOnPreparedListener { mp ->
                                    mp.isLooping = false
                                    start()
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .align(Alignment.Center)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentMessage.originalFileName ?: "原文件",
                        color = Color.White,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = if (isImageMode && gallery.size > 1) {
                        "${pagerState.currentPage + 1} / ${gallery.size} · 无损原文件 · ${formatBytes(currentMessage.fileSize)}"
                    } else {
                        "无损原文件 · ${formatBytes(currentMessage.fileSize)}"
                    }
                    Text(
                        text = subtitle,
                        color = Color.LightGray,
                        fontSize = 11.sp
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                if (isImageMode && currentPageCanScrollTop) {
                    IconButton(onClick = { scrollToTopSignal++ }) {
                        Icon(
                            Icons.Default.VerticalAlignTop,
                            contentDescription = "回到图片最顶端",
                            tint = Color.White
                        )
                    }
                }
                IconButton(onClick = { onDownloadOriginal(currentMessage) }) {
                    Icon(Icons.Default.Download, contentDescription = "保存原文件", tint = Color.White)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "关闭", tint = Color.White)
                }
            }
        }
    }
}

@Composable
fun EditMessageDialog(
    message: MessageEntity,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val palette = LocalVaultPalette.current
    var text by remember(message.id) { mutableStateOf(message.text) }
    val isPureText = message.type == "TEXT"
    val canSave = if (isPureText) text.isNotBlank() else true

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.bgSurface,
        title = {
            Text(
                text = if (isPureText) "编辑消息" else "编辑附带文字",
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(if (isPureText) "消息内容" else "文字说明（可留空）") },
                minLines = 3,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text) },
                enabled = canSave
            ) {
                Text("保存修改")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = palette.textSecondary)
            }
        }
    )
}

@Composable
fun MessageDetailsDialog(
    message: MessageEntity,
    onDismiss: () -> Unit
) {
    val palette = LocalVaultPalette.current
    val editList = remember(message.editHistory) { message.editTimestamps() }
    val typeLabel = when (message.type) {
        "IMAGE" -> "原图"
        "VIDEO" -> "原视频"
        "FILE" -> "原文件"
        else -> "文字"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.bgSurface,
        title = {
            Text("信息详情", color = palette.textPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.bgDeep)
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("发送时间", color = palette.textSecondary, fontSize = 12.sp)
                        Text(
                            text = formatFullDateTime(message.createdAt),
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.bgDeep)
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (editList.isEmpty()) "编辑记录" else "编辑记录（共 ${editList.size} 次）",
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                        if (editList.isEmpty()) {
                            Text(
                                text = "未编辑",
                                color = palette.textPrimary,
                                fontSize = 14.sp
                            )
                        } else {
                            editList.forEachIndexed { idx, ts ->
                                Text(
                                    text = "第 ${idx + 1} 次编辑：${formatFullDateTime(ts)}",
                                    color = palette.textPrimary,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.bgDeep)
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("消息属性", color = palette.textSecondary, fontSize = 12.sp)
                        Text("类型：$typeLabel", color = palette.textPrimary, fontSize = 13.sp)
                        if (!message.originalFileName.isNullOrBlank()) {
                            Text(
                                text = "文件名：${message.originalFileName}",
                                color = palette.textPrimary,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "大小：${formatBytes(message.fileSize)}",
                                color = palette.textPrimary,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭", color = palette.accent)
            }
        }
    )
}

@Composable
fun ShareTargetPickerDialog(
    payload: IncomingSharePayload,
    chats: List<ChatWithLastMessage>,
    onSelectChat: (ChatWithLastMessage) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalVaultPalette.current
    val summary = buildString {
        if (payload.uris.isNotEmpty()) {
            if (payload.uris.size == 1) {
                append("文件：${payload.displayNames.firstOrNull() ?: "1 个文件"}")
            } else {
                append("文件：共 ${payload.uris.size} 个文件")
            }
        }
        if (payload.text.isNotBlank()) {
            if (isNotEmpty()) append("\n")
            append("内容：${payload.text}")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.bgSurface,
        title = {
            Column {
                Text("保存到电邮聊天", color = palette.textPrimary, fontWeight = FontWeight.Bold)
                Text(
                    text = summary,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            if (chats.isEmpty()) {
                Text("暂无聊天，请先新建一个聊天室", color = palette.textSecondary, fontSize = 14.sp)
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(chats, key = { it.id }) { chat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.bgDeep)
                                .clickable { onSelectChat(chat) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(chat.colorHex)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(chat.emoji, fontSize = 18.sp)
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = chat.name,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (chat.description.isNotBlank()) {
                                    Text(
                                        text = chat.description,
                                        color = palette.textSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = palette.textSecondary)
            }
        }
    )
}
