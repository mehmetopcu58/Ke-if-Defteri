package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.MeasurementEntity
import com.example.data.MediaItemEntity
import com.example.data.NoteEntity
import com.example.data.SketchEntity
import com.example.ui.components.EmptyBlueprintState
import com.example.ui.components.formatDateTimeTr
import com.example.ui.components.formatDurationSec
import com.example.ui.components.formatMeasurementValue
import com.example.ui.theme.KesifAmber
import com.example.ui.theme.KesifRed
import com.example.ui.theme.MonoFontFamily
import java.io.File

private val MEASUREMENT_PRESETS = listOf("En", "Boy", "Yükseklik", "Açıklık", "Adet", "Yük")
private val MEASUREMENT_UNITS = listOf("mm", "cm", "m", "kg", "adet")

@Composable
fun PhotosTabContent(
    media: List<MediaItemEntity>,
    watermarkEnabled: Boolean,
    onToggleWatermark: () -> Unit,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onPhotoClick: (MediaItemEntity) -> Unit,
    onAnnotatePhoto: (MediaItemEntity) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 152.dp),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onCameraClick,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("photo_camera_button"),
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_add_photo))
                        }
                        OutlinedButton(
                            onClick = onGalleryClick,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("photo_gallery_button"),
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_pick_photo))
                        }
                    }

                    // Compact watermark toggle strip
                    Surface(
                        onClick = onToggleWatermark,
                        shape = RoundedCornerShape(10.dp),
                        color = if (watermarkEnabled) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        border = BorderStroke(
                            1.dp,
                            if (watermarkEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("watermark_toggle_bar"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Draw,
                                    contentDescription = null,
                                    tint = if (watermarkEnabled) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Tarih ve proje adı filigranı",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = if (watermarkEnabled) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = if (watermarkEnabled) "Açık" else "Kapalı",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (watermarkEnabled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (media.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyBlueprintState(
                        icon = Icons.Default.PhotoLibrary,
                        title = stringResource(R.string.empty_photos_title),
                        subtitle = stringResource(R.string.empty_photos_subtitle),
                    )
                }
            } else {
                items(media, key = { it.id }) { item ->
                    val context = LocalContext.current
                    Card(
                        onClick = { onPhotoClick(item) },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f),
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(File(item.filePath))
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Saha fotoğrafı",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )

                            if (item.sourceMediaId != null) {
                                Surface(
                                    color = KesifAmber,
                                    shape = RoundedCornerShape(bottomEnd = 8.dp),
                                    modifier = Modifier.align(Alignment.TopStart),
                                ) {
                                    Text(
                                        text = "İşaretli",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    )
                                }
                            }

                            // Quick annotate icon button in top-right (true 48dp touch target)
                            IconButton(
                                onClick = { onAnnotatePhoto(item) },
                                modifier = Modifier.align(Alignment.TopEnd),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.60f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Üzerinde çiz ve ölçü işaretle",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }

                            Surface(
                                color = Color.Black.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(topStart = 8.dp),
                                modifier = Modifier.align(Alignment.BottomEnd),
                            ) {
                                Text(
                                    text = formatDateTimeTr(item.capturedAt).takeLast(5),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PhotoPreviewDialog(
    item: MediaItemEntity,
    onDismiss: () -> Unit,
    onAnnotate: () -> Unit,
    onDelete: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f)),
        ) {
            AsyncImage(
                model = File(item.filePath),
                contentDescription = "Fotoğraf önizleme",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 68.dp, bottom = 84.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 8.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Kapat", tint = Color.White)
                }
                Text(
                    text = formatDateTimeTr(item.capturedAt),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Fotoğrafı sil", tint = Color(0xFFFF8A80))
                }
            }

            Button(
                onClick = onAnnotate,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = 26.dp)
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("photo_annotate_button"),
            ) {
                Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Üzerinde Çiz / Ölçü İşaretle")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MeasurementsTabContent(
    measurements: List<MeasurementEntity>,
    onPresetClick: (String) -> Unit,
    onEditClick: (MeasurementEntity) -> Unit,
    onDuplicateClick: (MeasurementEntity) -> Unit,
    onDeleteClick: (MeasurementEntity) -> Unit,
    onCopyCsv: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Text(
                text = "Hızlı etiketler",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                MEASUREMENT_PRESETS.forEach { preset ->
                    AssistChip(
                        onClick = { onPresetClick(preset) },
                        label = { Text(preset) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        modifier = Modifier.testTag("preset_chip_$preset"),
                    )
                }
            }
        }

        if (measurements.isEmpty()) {
            item {
                EmptyBlueprintState(
                    icon = Icons.Default.Straighten,
                    title = stringResource(R.string.empty_measures_title),
                    subtitle = stringResource(R.string.empty_measures_subtitle),
                )
            }
        } else {
            items(measurements, key = { it.id }) { m ->
                Card(
                    onClick = { onEditClick(m) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Straighten,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = m.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${formatMeasurementValue(m.valueNum)} ${m.unit}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (m.note.isNotBlank()) {
                                Text(
                                    text = m.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(onClick = { onDuplicateClick(m) }) {
                            Icon(
                                Icons.Default.ContentCopy,
                                contentDescription = "Kopyala",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = { onDeleteClick(m) }) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Sil",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onCopyCsv,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("copy_csv_button"),
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_copy_csv))
                }
            }
        }
    }
}

@Composable
fun SketchesTabContent(
    sketches: List<SketchEntity>,
    onNewSketch: () -> Unit,
    onOpenSketch: (SketchEntity) -> Unit,
    onDeleteSketch: (SketchEntity) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            FilledTonalButton(
                onClick = onNewSketch,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("new_sketch_button"),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Yeni Kroki Çiz")
            }
        }

        if (sketches.isEmpty()) {
            item {
                EmptyBlueprintState(
                    icon = Icons.Default.Draw,
                    title = stringResource(R.string.empty_sketches_title),
                    subtitle = stringResource(R.string.empty_sketches_subtitle),
                )
            }
        } else {
            items(sketches, key = { it.id }) { sketch ->
                Card(
                    onClick = { onOpenSketch(sketch) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            color = Color.White,
                            modifier = Modifier.size(72.dp),
                        ) {
                            AsyncImage(
                                model = File(sketch.previewPath),
                                contentDescription = sketch.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sketch.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Son güncelleme: ${formatDateTimeTr(sketch.updatedAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onDeleteSketch(sketch) }) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Krokiyi sil",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NotesTabContent(
    notes: List<NoteEntity>,
    isRecording: Boolean,
    recordingSeconds: Int,
    playingNoteId: String?,
    onAddTextNote: () -> Unit,
    onEditTextNote: (NoteEntity) -> Unit,
    onToggleRecord: () -> Unit,
    onTogglePlay: (NoteEntity) -> Unit,
    onDeleteNote: (NoteEntity) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onAddTextNote,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("add_text_note_button"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_add_note))
                }
                Button(
                    onClick = onToggleRecord,
                    shape = RoundedCornerShape(12.dp),
                    colors = if (isRecording) {
                        ButtonDefaults.buttonColors(containerColor = KesifRed, contentColor = Color.White)
                    } else {
                        ButtonDefaults.buttonColors(
                            containerColor = KesifAmber,
                            contentColor = Color.White,
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("record_audio_button"),
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isRecording) formatDurationSec(recordingSeconds) else "Ses Kaydı",
                        maxLines = 1,
                    )
                }
            }
            if (isRecording) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(KesifRed),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Kayıt alınıyor… ${formatDurationSec(recordingSeconds)} (durdurmak için butona dokunun)",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }

        if (notes.isEmpty()) {
            item {
                EmptyBlueprintState(
                    icon = Icons.Default.Notes,
                    title = stringResource(R.string.empty_notes_title),
                    subtitle = stringResource(R.string.empty_notes_subtitle),
                )
            }
        } else {
            items(notes, key = { it.id }) { note ->
                val isAudio = note.kind == "audio"
                val isPlaying = playingNoteId == note.id
                Card(
                    onClick = { if (isAudio) onTogglePlay(note) else onEditTextNote(note) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    if (isAudio) MaterialTheme.colorScheme.tertiaryContainer
                                    else MaterialTheme.colorScheme.primaryContainer
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = when {
                                    isAudio && isPlaying -> Icons.Default.Stop
                                    isAudio -> Icons.Default.PlayArrow
                                    else -> Icons.Default.Notes
                                },
                                contentDescription = if (isAudio) "Ses kaydı" else "Yazılı not",
                                tint = if (isAudio) MaterialTheme.colorScheme.onTertiaryContainer
                                else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isAudio) "Ses kaydı" else "Saha notu",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            if (isAudio) {
                                Text(
                                    text = "Süre: ${formatDurationSec(note.durationSec ?: 0)} • ${if (isPlaying) "Oynatılıyor…" else "Dinlemek için dokunun"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isPlaying) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                Text(
                                    text = note.bodyText.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatDateTimeTr(note.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!isAudio) {
                            IconButton(onClick = { onEditTextNote(note) }) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Düzenle",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        IconButton(onClick = { onDeleteNote(note) }) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Notu sil",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeasurementDialog(
    initialLabel: String,
    initialValue: String,
    initialUnit: String,
    initialNote: String,
    isEditing: Boolean,
    onDismiss: () -> Unit,
    onSave: (label: String, value: Double, unit: String, note: String) -> Unit,
) {
    var label by remember(initialLabel, isEditing) { mutableStateOf(initialLabel) }
    var valueText by remember(initialValue, isEditing) { mutableStateOf(initialValue) }
    var unit by remember(initialUnit, isEditing) { mutableStateOf(initialUnit) }
    var note by remember(initialNote, isEditing) { mutableStateOf(initialNote) }
    var unitExpanded by remember { mutableStateOf(false) }
    var errorMsg by remember(initialLabel, initialValue, isEditing) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "Ölçüyü düzenle" else "Yeni ölçü") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = {
                        label = it
                        errorMsg = null
                    },
                    label = { Text("Etiket") },
                    placeholder = { Text("Örn. Konveyör En") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("measure_label_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = valueText,
                        onValueChange = {
                            valueText = it
                            errorMsg = null
                        },
                        label = { Text("Değer") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("measure_value_input"),
                    )
                    ExposedDropdownMenuBox(
                        expanded = unitExpanded,
                        onExpandedChange = { unitExpanded = !unitExpanded },
                        modifier = Modifier.weight(1f),
                    ) {
                        OutlinedTextField(
                            value = unit,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Birim") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitExpanded) },
                            modifier = Modifier.menuAnchor(),
                        )
                        ExposedDropdownMenu(
                            expanded = unitExpanded,
                            onDismissRequest = { unitExpanded = false },
                        ) {
                            MEASUREMENT_UNITS.forEach { u ->
                                DropdownMenuItem(
                                    text = { Text(u) },
                                    onClick = {
                                        unit = u
                                        unitExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Not (opsiyonel)") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = valueText.trim().replace(',', '.').toDoubleOrNull()
                    when {
                        label.isBlank() -> errorMsg = "Lütfen bir etiket girin."
                        parsed == null -> errorMsg = "Lütfen geçerli bir sayısal değer girin."
                        else -> onSave(label.trim(), parsed, unit, note.trim())
                    }
                },
                modifier = Modifier.testTag("measure_save_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
fun TextNoteDialog(
    initialText: String,
    isEditing: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember(initialText, isEditing) { mutableStateOf(initialText) }
    var showError by remember(initialText, isEditing) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "Notu düzenle" else "Saha notu") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it
                    if (showError && it.isNotBlank()) showError = false
                },
                placeholder = { Text("Notunuzu yazın...") },
                minLines = 4,
                maxLines = 8,
                isError = showError,
                supportingText = if (showError) {
                    { Text("Not boş bırakılamaz") }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_body_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (text.isBlank()) showError = true else onSave(text.trim())
                },
                modifier = Modifier.testTag("note_save_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
