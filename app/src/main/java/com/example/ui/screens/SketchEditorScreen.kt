package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.RectF as AndroidRectF
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DrawStroke
import com.example.data.MediaItemEntity
import com.example.data.PhotoProcessingHelper
import com.example.data.SketchEntity
import com.example.data.SketchSerializer
import com.example.data.SketchTool
import com.example.ui.theme.KesifNavy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val SKETCH_COLORS = listOf(
    Color(0xFFD32F2F), // Red
    Color(0xFF1769E0), // Cobalt Blue
    Color(0xFF17365D), // Navy
    Color(0xFF111827), // Black
    Color(0xFF15803D), // Green
    Color(0xFFE8871E), // Amber
)

private val QUICK_UNITS = listOf("mm", "cm", "m", "kg", "adet")

private enum class LabelSizePreset(val label: String, val sizePx: Float) {
    SMALL("Küçük", 30f),
    MEDIUM("Orta", 42f),
    LARGE("Büyük", 58f),
}

/**
 * Unified editor used for both:
 * 1) Standalone grid sketches (`backgroundPhoto == null`)
 * 2) Photo annotation & measurement marking (`backgroundPhoto != null`)
 */
@Composable
fun SketchEditorScreen(
    projectId: String,
    existing: SketchEntity? = null,
    backgroundPhoto: MediaItemEntity? = null,
    outputDir: File,
    onSaveSketch: (SketchEntity) -> Unit = {},
    onSaveAnnotatedPhoto: (outputFile: File, widthPx: Int, heightPx: Int) -> Unit = { _, _, _ -> },
    onBack: () -> Unit,
) {
    val isPhotoMode = backgroundPhoto != null
    val scope = rememberCoroutineScope()

    val strokes = remember {
        mutableStateListOf<DrawStroke>().apply {
            if (existing != null) addAll(SketchSerializer.decode(existing.vectorJson))
        }
    }
    val undone = remember { mutableStateListOf<DrawStroke>() }
    var currentStroke by remember { mutableStateOf<DrawStroke?>(null) }
    var activeTool by remember { mutableStateOf(if (isPhotoMode) SketchTool.ARROW else SketchTool.PEN) }
    var activeColor by remember { mutableStateOf(SKETCH_COLORS.first()) }
    var gridEnabled by remember { mutableStateOf(if (isPhotoMode) false else (existing?.gridEnabled ?: true)) }
    var title by remember { mutableStateOf(if (isPhotoMode) "Fotoğraf İşaretle" else (existing?.title ?: "Kroki")) }
    var canvasSize by remember { mutableStateOf(IntSize(1080, 1440)) }
    var showTitleDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var pendingTextPosition by remember { mutableStateOf<Offset?>(null) }
    var hasChanges by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    // Background photo bitmap (decoded upright on IO dispatcher)
    var photoBitmap by remember(backgroundPhoto?.filePath) { mutableStateOf<Bitmap?>(null) }
    var isLoadingPhoto by remember(backgroundPhoto?.filePath) { mutableStateOf(isPhotoMode) }

    LaunchedEffect(backgroundPhoto?.filePath) {
        if (backgroundPhoto != null) {
            isLoadingPhoto = true
            val decoded = withContext(Dispatchers.IO) {
                PhotoProcessingHelper.decodeUprightBitmap(File(backgroundPhoto.filePath), maxDimensionPx = 1800)
            }
            photoBitmap = decoded
            isLoadingPhoto = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            photoBitmap?.recycle()
            photoBitmap = null
        }
    }

    val availableTools = remember(isPhotoMode) {
        if (isPhotoMode) {
            listOf(SketchTool.ARROW, SketchTool.LINE, SketchTool.RECT, SketchTool.PEN, SketchTool.TEXT)
        } else {
            SketchTool.entries.toList()
        }
    }

    val handleBack: () -> Unit = {
        if (hasChanges && strokes.isNotEmpty()) showDiscardDialog = true else onBack()
    }
    BackHandler(onBack = handleBack)

    val saveResult: () -> Unit = {
        if (!isSaving) {
            isSaving = true
            val snapshot = strokes.toList()
            val cW = canvasSize.width.coerceAtLeast(1)
            val cH = canvasSize.height.coerceAtLeast(1)
            val grid = gridEnabled

            if (isPhotoMode) {
                val baseBmp = photoBitmap
                scope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        outputDir.mkdirs()
                        val file = File(outputDir, "${System.currentTimeMillis()}_annotated.jpg")
                        val outW = baseBmp?.width ?: cW.coerceAtLeast(800)
                        val outH = baseBmp?.height ?: cH.coerceAtLeast(800)
                        val scaleX = outW.toFloat() / cW.toFloat()
                        val scaleY = outH.toFloat() / cH.toFloat()
                        val scaledBitmap = renderCompositeBitmap(
                            strokes = snapshot,
                            width = outW,
                            height = outH,
                            gridEnabled = grid,
                            background = baseBmp,
                            scaleX = scaleX,
                            scaleY = scaleY,
                        )
                        val dims = PhotoProcessingHelper.saveJpeg(scaledBitmap, file, quality = 90)
                        scaledBitmap.recycle()
                        Triple(file, dims.first, dims.second)
                    }
                    isSaving = false
                    onSaveAnnotatedPhoto(saved.first, saved.second, saved.third)
                }
            } else {
                val sketchTitle = title.trim().ifBlank { "Kroki" }
                scope.launch {
                    val pngFile = withContext(Dispatchers.IO) {
                        outputDir.mkdirs()
                        val file = File(outputDir, "${System.currentTimeMillis()}.png")
                        val bitmap = renderCompositeBitmap(
                            strokes = snapshot,
                            width = cW.coerceAtLeast(600),
                            height = cH.coerceAtLeast(600),
                            gridEnabled = grid,
                            background = null,
                            scaleX = 1f,
                            scaleY = 1f,
                        )
                        FileOutputStream(file).use { out ->
                            bitmap.compress(Bitmap.CompressFormat.PNG, 92, out)
                        }
                        bitmap.recycle()
                        file
                    }
                    val json = SketchSerializer.encode(snapshot)
                    val entity = SketchEntity(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        projectId = projectId,
                        title = sketchTitle,
                        gridEnabled = grid,
                        vectorJson = json,
                        previewPath = pngFile.absolutePath,
                        sortOrder = existing?.sortOrder ?: 0,
                        updatedAt = System.currentTimeMillis(),
                    )
                    isSaving = false
                    onSaveSketch(entity)
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = if (isPhotoMode) Color(0xFF0E1724) else MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KesifNavy)
                    .statusBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = handleBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Geri",
                        tint = Color.White,
                    )
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .then(if (!isPhotoMode) Modifier.clickable { showTitleDialog = true } else Modifier)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!isPhotoMode) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Başlığı düzenle",
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                IconButton(
                    onClick = {
                        if (strokes.isNotEmpty()) {
                            undone.add(strokes.removeAt(strokes.lastIndex))
                            hasChanges = true
                        }
                    },
                    enabled = strokes.isNotEmpty(),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Geri al",
                        tint = if (strokes.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.35f),
                    )
                }
                IconButton(
                    onClick = {
                        if (undone.isNotEmpty()) {
                            strokes.add(undone.removeAt(undone.lastIndex))
                            hasChanges = true
                        }
                    },
                    enabled = undone.isNotEmpty(),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Yinele",
                        tint = if (undone.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.35f),
                    )
                }
                IconButton(onClick = { gridEnabled = !gridEnabled }) {
                    Icon(
                        if (gridEnabled) Icons.Default.GridOn else Icons.Default.GridOff,
                        contentDescription = "Izgara",
                        tint = Color.White,
                    )
                }
                IconButton(
                    onClick = saveResult,
                    enabled = !isSaving && (!isPhotoMode || photoBitmap != null),
                    modifier = Modifier.testTag("save_sketch_button"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Icon(
                            Icons.Default.Save,
                            contentDescription = stringResource(R.string.action_save),
                            tint = Color.White,
                        )
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Contextual tip for Text tool
                    if (activeTool == SketchTool.TEXT) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        ) {
                            Icon(
                                Icons.Default.TextFields,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Etiket veya ölçü yazmak istediğiniz noktaya dokunun",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    // Tool selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        availableTools.forEach { tool ->
                            FilterChip(
                                selected = activeTool == tool,
                                onClick = { activeTool = tool },
                                label = { Text(tool.label) },
                                modifier = Modifier.testTag("sketch_tool_${tool.name.lowercase()}"),
                            )
                        }
                    }

                    // Color palette + clear action
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SKETCH_COLORS.forEach { color ->
                                val selected = activeColor == color && activeTool != SketchTool.ERASER
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape,
                                        )
                                        .clickable {
                                            activeColor = color
                                            if (activeTool == SketchTool.ERASER) {
                                                activeTool = SketchTool.PEN
                                            }
                                        }
                                        .padding(4.dp)
                                        .clip(CircleShape)
                                        .background(color),
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                if (strokes.isNotEmpty()) {
                                    strokes.clear()
                                    undone.clear()
                                    hasChanges = true
                                }
                            },
                            enabled = strokes.isNotEmpty(),
                        ) {
                            Icon(
                                Icons.Default.DeleteSweep,
                                contentDescription = "Temizle",
                                tint = if (strokes.isNotEmpty()) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(10.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isPhotoMode && isLoadingPhoto) {
                CircularProgressIndicator(color = Color.White)
            } else {
                // Keep canvas aspect ratio locked to photo aspect ratio in photo mode
                // so drawings and text labels map 1:1 to saved JPEG pixels.
                val canvasModifier = if (isPhotoMode && photoBitmap != null) {
                    val bmp = photoBitmap!!
                    val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val maxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                    val bmpRatio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                    val boxRatio = maxW / maxH
                    val (fitW, fitH) = if (bmpRatio > boxRatio) {
                        maxW to (maxW / bmpRatio)
                    } else {
                        (maxH * bmpRatio) to maxH
                    }
                    Modifier.size(
                        width = with(androidx.compose.ui.platform.LocalDensity.current) { fitW.toDp() },
                        height = with(androidx.compose.ui.platform.LocalDensity.current) { fitH.toDp() },
                    )
                } else {
                    Modifier.fillMaxSize()
                }

                val bgImageBitmap = remember(photoBitmap) { photoBitmap?.asImageBitmap() }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isPhotoMode) Color.White.copy(alpha = 0.25f) else MaterialTheme.colorScheme.outline),
                    color = if (isPhotoMode) Color.Black else Color.White,
                    shadowElevation = 2.dp,
                    modifier = canvasModifier,
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { canvasSize = it }
                            .pointerInput(activeTool, activeColor) {
                                if (activeTool == SketchTool.TEXT) {
                                    detectTapGestures { tapOffset ->
                                        pendingTextPosition = tapOffset
                                    }
                                } else {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            val color = if (activeTool == SketchTool.ERASER) Color.White else activeColor
                                            val width = if (activeTool == SketchTool.ERASER) 32f else 6f
                                            currentStroke = DrawStroke(
                                                points = listOf(start),
                                                colorArgb = color.toArgb(),
                                                tool = activeTool,
                                                strokeWidth = width,
                                            )
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val cur = currentStroke ?: return@detectDragGestures
                                            currentStroke = when (cur.tool) {
                                                SketchTool.PEN, SketchTool.ERASER ->
                                                    cur.copy(points = cur.points + change.position)
                                                SketchTool.LINE, SketchTool.ARROW, SketchTool.RECT ->
                                                    cur.copy(points = listOf(cur.points.first(), change.position))
                                                SketchTool.TEXT -> cur
                                            }
                                        },
                                        onDragEnd = {
                                            currentStroke?.let { finished ->
                                                if (finished.points.isNotEmpty()) {
                                                    strokes.add(finished)
                                                    undone.clear()
                                                    hasChanges = true
                                                }
                                            }
                                            currentStroke = null
                                        },
                                        onDragCancel = {
                                            currentStroke = null
                                        },
                                    )
                                }
                            },
                    ) {
                        // Background image for photo annotation mode
                        if (bgImageBitmap != null) {
                            drawImage(
                                image = bgImageBitmap,
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                            )
                        }

                        // Optional blueprint grid
                        if (gridEnabled) {
                            val step = 24.dp.toPx()
                            val gridColor = if (isPhotoMode) {
                                Color.White.copy(alpha = 0.22f)
                            } else {
                                Color(0xFF607D8B).copy(alpha = 0.16f)
                            }
                            var x = step
                            while (x < size.width) {
                                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                                x += step
                            }
                            var y = step
                            while (y < size.height) {
                                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                                y += step
                            }
                        }

                        // Use native AndroidCanvas for strokes & text badges so live preview
                        // matches the exported PNG/JPEG bitmap identically (including Turkish chars).
                        drawIntoCanvas { composeCanvas ->
                            val nc = composeCanvas.nativeCanvas
                            strokes.forEach { drawNativeStroke(nc, it, 1f, 1f) }
                            currentStroke?.let { drawNativeStroke(nc, it, 1f, 1f) }
                        }
                    }
                }
            }
        }
    }

    pendingTextPosition?.let { pos ->
        TextLabelInputDialog(
            onDismiss = { pendingTextPosition = null },
            onAdd = { labelText, sizePx ->
                strokes.add(
                    DrawStroke(
                        points = listOf(pos),
                        colorArgb = activeColor.toArgb(),
                        tool = SketchTool.TEXT,
                        strokeWidth = 3f,
                        text = labelText,
                        textSizePx = sizePx,
                    )
                )
                undone.clear()
                hasChanges = true
                pendingTextPosition = null
            },
        )
    }

    if (showTitleDialog) {
        var tempTitle by remember { mutableStateOf(title) }
        AlertDialog(
            onDismissRequest = { showTitleDialog = false },
            title = { Text("Kroki başlığı") },
            text = {
                OutlinedTextField(
                    value = tempTitle,
                    onValueChange = { tempTitle = it },
                    label = { Text("Başlık") },
                    placeholder = { Text("Örn. Üst Görünüm Yerleşim") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        title = tempTitle.trim().ifBlank { "Kroki" }
                        hasChanges = true
                        showTitleDialog = false
                    },
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTitleDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Kaydedilmemiş değişiklikler") },
            text = {
                Text(
                    if (isPhotoMode) "Fotoğraf üzerindeki işaretlemeleri kaydetmeden çıkmak istiyor musunuz?"
                    else "Krokiyi kaydetmeden çıkmak istiyor musunuz?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    showDiscardDialog = false
                    saveResult()
                }) {
                    Text("Kaydet ve Çık")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    onBack()
                }) {
                    Text("Kaydetmeden Çık", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextLabelInputDialog(
    onDismiss: () -> Unit,
    onAdd: (text: String, sizePx: Float) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var selectedSize by remember { mutableStateOf(LabelSizePreset.MEDIUM) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Metin / Ölçü etiketi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        if (showError && it.isNotBlank()) showError = false
                    },
                    label = { Text("Etiket") },
                    placeholder = { Text("Örn. 1250 mm veya Motor Yeri") },
                    singleLine = true,
                    isError = showError,
                    supportingText = if (showError) {
                        { Text("Lütfen bir metin veya ölçü girin") }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sketch_label_text_input"),
                )
                Text(
                    text = "Hızlı birim ekle",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    QUICK_UNITS.forEach { u ->
                        AssistChip(
                            onClick = {
                                val trimmed = text.trimEnd()
                                text = if (trimmed.isEmpty()) u else "$trimmed $u"
                            },
                            label = { Text(u) },
                        )
                    }
                }
                Text(
                    text = "Yazı boyutu",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LabelSizePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = selectedSize == preset,
                            onClick = { selectedSize = preset },
                            label = { Text(preset.label) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = text.trim()
                    if (clean.isEmpty()) {
                        showError = true
                    } else {
                        onAdd(clean, selectedSize.sizePx)
                    }
                },
                modifier = Modifier.testTag("sketch_label_confirm_button"),
            ) {
                Text("Ekle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

private fun renderCompositeBitmap(
    strokes: List<DrawStroke>,
    width: Int,
    height: Int,
    gridEnabled: Boolean,
    background: Bitmap?,
    scaleX: Float,
    scaleY: Float,
): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    if (background != null) {
        canvas.drawBitmap(background, null, AndroidRectF(0f, 0f, width.toFloat(), height.toFloat()), null)
    } else {
        canvas.drawColor(AndroidColor.WHITE)
    }

    if (gridEnabled) {
        val gridPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = if (background != null) {
                AndroidColor.argb(56, 255, 255, 255)
            } else {
                AndroidColor.argb(42, 96, 125, 139)
            }
            strokeWidth = (1.5f * ((scaleX + scaleY) / 2f)).coerceAtLeast(1f)
        }
        val step = 64f * ((scaleX + scaleY) / 2f).coerceAtLeast(0.5f)
        var x = step
        while (x < width) {
            canvas.drawLine(x, 0f, x, height.toFloat(), gridPaint)
            x += step
        }
        var y = step
        while (y < height) {
            canvas.drawLine(0f, y, width.toFloat(), y, gridPaint)
            y += step
        }
    }

    for (stroke in strokes) {
        drawNativeStroke(canvas, stroke, scaleX, scaleY)
    }
    return bitmap
}

private fun drawNativeStroke(
    canvas: AndroidCanvas,
    stroke: DrawStroke,
    scaleX: Float,
    scaleY: Float,
) {
    if (stroke.points.isEmpty()) return
    val strokeScale = ((scaleX + scaleY) / 2f).coerceAtLeast(0.5f)
    val sw = stroke.strokeWidth * strokeScale

    if (stroke.tool == SketchTool.TEXT) {
        val label = stroke.text?.trim().orEmpty()
        if (label.isEmpty()) return
        val pt = stroke.points.first()
        val cx = pt.x * scaleX
        val cy = pt.y * scaleY
        val fontSize = stroke.textSizePx * strokeScale

        val textPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = stroke.colorArgb
            textSize = fontSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = AndroidPaint.Align.CENTER
        }
        val fm = textPaint.fontMetrics
        val textW = textPaint.measureText(label)
        val textH = fm.descent - fm.ascent
        val padH = fontSize * 0.48f
        val padV = fontSize * 0.28f

        val rect = AndroidRectF(
            cx - textW / 2f - padH,
            cy - textH / 2f - padV,
            cx + textW / 2f + padH,
            cy + textH / 2f + padV,
        )
        val corner = fontSize * 0.34f
        val bgPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.argb(232, 255, 255, 255)
            style = AndroidPaint.Style.FILL
        }
        val borderPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = stroke.colorArgb
            strokeWidth = (fontSize * 0.08f).coerceAtLeast(2.2f)
            style = AndroidPaint.Style.STROKE
        }
        canvas.drawRoundRect(rect, corner, corner, bgPaint)
        canvas.drawRoundRect(rect, corner, corner, borderPaint)
        val baseline = rect.centerY() - (fm.ascent + fm.descent) / 2f
        canvas.drawText(label, cx, baseline, textPaint)
        return
    }

    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = stroke.colorArgb
        strokeWidth = sw
        style = AndroidPaint.Style.STROKE
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
    }

    when (stroke.tool) {
        SketchTool.PEN, SketchTool.ERASER -> {
            if (stroke.points.size == 1) {
                paint.style = AndroidPaint.Style.FILL
                val p = stroke.points.first()
                canvas.drawCircle(p.x * scaleX, p.y * scaleY, sw / 2f, paint)
            } else {
                val path = AndroidPath().apply {
                    moveTo(stroke.points.first().x * scaleX, stroke.points.first().y * scaleY)
                    for (i in 1 until stroke.points.size) {
                        lineTo(stroke.points[i].x * scaleX, stroke.points[i].y * scaleY)
                    }
                }
                canvas.drawPath(path, paint)
            }
        }
        SketchTool.LINE -> {
            val s = stroke.points.first()
            val e = stroke.points.last()
            canvas.drawLine(s.x * scaleX, s.y * scaleY, e.x * scaleX, e.y * scaleY, paint)
        }
        SketchTool.ARROW -> {
            val sx = stroke.points.first().x * scaleX
            val sy = stroke.points.first().y * scaleY
            val ex = stroke.points.last().x * scaleX
            val ey = stroke.points.last().y * scaleY
            canvas.drawLine(sx, sy, ex, ey, paint)
            val angle = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
            val headLen = sw * 4.4f
            canvas.drawLine(
                ex,
                ey,
                (ex - headLen * cos(angle - PI / 6)).toFloat(),
                (ey - headLen * sin(angle - PI / 6)).toFloat(),
                paint,
            )
            canvas.drawLine(
                ex,
                ey,
                (ex - headLen * cos(angle + PI / 6)).toFloat(),
                (ey - headLen * sin(angle + PI / 6)).toFloat(),
                paint,
            )
        }
        SketchTool.RECT -> {
            val p1 = stroke.points.first()
            val p2 = stroke.points.last()
            canvas.drawRect(
                min(p1.x, p2.x) * scaleX,
                min(p1.y, p2.y) * scaleY,
                max(p1.x, p2.x) * scaleX,
                max(p1.y, p2.y) * scaleY,
                paint,
            )
        }
        SketchTool.TEXT -> Unit
    }
}
