package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.MeasurementEntity
import com.example.data.MediaItemEntity
import com.example.data.NoteEntity
import com.example.data.ProjectEntity
import com.example.data.SketchEntity
import com.example.ui.theme.KesifNavy
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.ActiveProjectData
import com.example.ui.viewmodel.KesifViewModel

@Composable
fun ProjectDetailScreen(
    expectedProjectId: String,
    data: ActiveProjectData,
    activeTab: Int,
    watermarkEnabled: Boolean,
    isExporting: Boolean,
    isRecording: Boolean,
    recordingSeconds: Int,
    playingNoteId: String?,
    viewModel: KesifViewModel,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val project = data.project?.takeIf { it.id == expectedProjectId }
    if (project == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    var showEditProject by remember(project.id) { mutableStateOf(false) }
    var editedStatus by remember(project.id, project.status) { mutableStateOf(project.status) }
    var showDeleteProject by remember(project.id) { mutableStateOf(false) }
    var showSummaryDialog by remember(project.id) { mutableStateOf(false) }
    var showMoreMenu by remember(project.id) { mutableStateOf(false) }

    var showAddMeasureDialog by remember(project.id) { mutableStateOf(false) }
    var measurePresetLabel by remember(project.id) { mutableStateOf("") }
    var editingMeasure by remember(project.id) { mutableStateOf<MeasurementEntity?>(null) }

    var showAddNoteDialog by remember(project.id) { mutableStateOf(false) }
    var editingNote by remember(project.id) { mutableStateOf<NoteEntity?>(null) }

    var previewPhoto by remember(project.id) { mutableStateOf<MediaItemEntity?>(null) }

    // Camera capture launcher
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        viewModel.onCameraPhotoCaptured(success, project.id)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val uri = viewModel.prepareCameraOutputUri()
            takePictureLauncher.launch(uri)
        } else {
            Toast.makeText(context, context.getString(R.string.perm_camera_required), Toast.LENGTH_SHORT).show()
        }
    }

    val launchCamera: () -> Unit = {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            val uri = viewModel.prepareCameraOutputUri()
            takePictureLauncher.launch(uri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 15),
    ) { uris ->
        viewModel.onGalleryPhotosPicked(uris, project.id)
    }

    val launchGallery: () -> Unit = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    // Audio record runtime permission
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.toggleAudioRecording(project.id)
        } else {
            Toast.makeText(context, context.getString(R.string.perm_audio_required), Toast.LENGTH_SHORT).show()
        }
    }

    val toggleAudio: () -> Unit = {
        if (isRecording) {
            viewModel.toggleAudioRecording(project.id)
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                viewModel.toggleAudioRecording(project.id)
            } else {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val copyToClipboard: (String) -> Unit = { text ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Keşif Defteri", text))
        Toast.makeText(context, context.getString(R.string.msg_copied_clipboard), Toast.LENGTH_SHORT).show()
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KesifNavy),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Geri",
                            tint = Color.White,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = project.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (project.clientName.isNotBlank()) {
                            Text(
                                text = project.clientName,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = { viewModel.exportProjectZip() },
                        enabled = !isExporting,
                        modifier = Modifier.testTag("top_export_button"),
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Archive,
                                contentDescription = stringResource(R.string.action_export_zip),
                                tint = Color.White,
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Seçenekler",
                                tint = Color.White,
                            )
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Özet Raporu Gör") },
                                leadingIcon = { Icon(Icons.Default.Description, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    showSummaryDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Proje Bilgilerini Düzenle") },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    editedStatus = project.status
                                    showEditProject = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Projeyi Sil", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    showDeleteProject = true
                                },
                            )
                        }
                    }
                }

                // 4-tab bar faithfully mirroring the original Dart app
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        DetailTabItem(
                            label = stringResource(R.string.tab_photos),
                            count = data.media.size,
                            icon = Icons.Default.PhotoLibrary,
                            selected = activeTab == 0,
                            onClick = { viewModel.selectTab(0) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_photos"),
                        )
                        DetailTabItem(
                            label = stringResource(R.string.tab_measurements),
                            count = data.measurements.size,
                            icon = Icons.Default.Straighten,
                            selected = activeTab == 1,
                            onClick = { viewModel.selectTab(1) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_measurements"),
                        )
                        DetailTabItem(
                            label = stringResource(R.string.tab_sketches),
                            count = data.sketches.size,
                            icon = Icons.Default.Draw,
                            selected = activeTab == 2,
                            onClick = { viewModel.selectTab(2) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_sketches"),
                        )
                        DetailTabItem(
                            label = stringResource(R.string.tab_notes),
                            count = data.notes.size,
                            icon = Icons.Default.Notes,
                            selected = activeTab == 3,
                            onClick = { viewModel.selectTab(3) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_notes"),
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
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = {
                                when (activeTab) {
                                    0 -> launchCamera()
                                    1 -> {
                                        measurePresetLabel = ""
                                        editingMeasure = null
                                        showAddMeasureDialog = true
                                    }
                                    2 -> viewModel.openSketchEditor(project.id)
                                    else -> {
                                        editingNote = null
                                        showAddNoteDialog = true
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("bottom_primary_action"),
                        ) {
                            Icon(
                                imageVector = if (activeTab == 0) Icons.Default.CameraAlt else Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when (activeTab) {
                                    0 -> "Fotoğraf Ekle"
                                    1 -> "Yeni Ölçü"
                                    2 -> "Kroki Çiz"
                                    else -> "Not Ekle"
                                },
                                maxLines = 1,
                            )
                        }

                        OutlinedButton(
                            onClick = { viewModel.exportProjectZip() },
                            enabled = !isExporting,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("bottom_export_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Archive,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isExporting) "Hazırlanıyor" else stringResource(R.string.action_export_zip))
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (activeTab) {
                0 -> PhotosTabContent(
                    media = data.media,
                    watermarkEnabled = watermarkEnabled,
                    onToggleWatermark = viewModel::toggleWatermarkEnabled,
                    onCameraClick = launchCamera,
                    onGalleryClick = launchGallery,
                    onPhotoClick = { previewPhoto = it },
                    onAnnotatePhoto = { photo -> viewModel.openPhotoAnnotator(project.id, photo) },
                )
                1 -> MeasurementsTabContent(
                    measurements = data.measurements,
                    onPresetClick = { preset ->
                        measurePresetLabel = preset
                        editingMeasure = null
                        showAddMeasureDialog = true
                    },
                    onEditClick = { m ->
                        editingMeasure = m
                        showAddMeasureDialog = true
                    },
                    onDuplicateClick = { m -> viewModel.duplicateMeasurement(m) },
                    onDeleteClick = { m -> viewModel.deleteMeasurement(m) },
                    onCopyCsv = { copyToClipboard(viewModel.buildCsvForClipboard(includeNote = false)) },
                )
                2 -> SketchesTabContent(
                    sketches = data.sketches,
                    onNewSketch = { viewModel.openSketchEditor(project.id) },
                    onOpenSketch = { sketch -> viewModel.openSketchEditor(project.id, sketch) },
                    onDeleteSketch = { sketch -> viewModel.deleteSketch(sketch) },
                )
                else -> NotesTabContent(
                    notes = data.notes,
                    isRecording = isRecording,
                    recordingSeconds = recordingSeconds,
                    playingNoteId = playingNoteId,
                    onAddTextNote = {
                        editingNote = null
                        showAddNoteDialog = true
                    },
                    onEditTextNote = { n ->
                        editingNote = n
                        showAddNoteDialog = true
                    },
                    onToggleRecord = toggleAudio,
                    onTogglePlay = { n -> viewModel.togglePlayAudio(n) },
                    onDeleteNote = { n -> viewModel.deleteNote(n) },
                )
            }
        }
    }

    // Dialogs & modals
    if (showAddMeasureDialog) {
        MeasurementDialog(
            initialLabel = editingMeasure?.label ?: measurePresetLabel,
            initialValue = editingMeasure?.valueNum?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: "",
            initialUnit = editingMeasure?.unit ?: "mm",
            initialNote = editingMeasure?.note ?: "",
            isEditing = editingMeasure != null,
            onDismiss = {
                showAddMeasureDialog = false
                editingMeasure = null
                measurePresetLabel = ""
            },
            onSave = { label, value, unit, note ->
                val target = editingMeasure
                if (target != null) {
                    viewModel.updateMeasurement(target, label, value, unit, note)
                } else {
                    viewModel.addMeasurement(project.id, label, value, unit, note)
                }
                showAddMeasureDialog = false
                editingMeasure = null
                measurePresetLabel = ""
            },
        )
    }

    if (showAddNoteDialog) {
        TextNoteDialog(
            initialText = editingNote?.bodyText ?: "",
            isEditing = editingNote != null,
            onDismiss = {
                showAddNoteDialog = false
                editingNote = null
            },
            onSave = { text ->
                val target = editingNote
                if (target != null) {
                    viewModel.updateTextNote(target, text)
                } else {
                    viewModel.addTextNote(project.id, text)
                }
                showAddNoteDialog = false
                editingNote = null
            },
        )
    }

    previewPhoto?.let { photo ->
        PhotoPreviewDialog(
            item = photo,
            onDismiss = { previewPhoto = null },
            onAnnotate = {
                previewPhoto = null
                viewModel.openPhotoAnnotator(project.id, photo)
            },
            onDelete = {
                viewModel.deleteMedia(photo)
                previewPhoto = null
            },
        )
    }

    if (showEditProject) {
        ProjectFormDialog(
            title = "Projeyi düzenle",
            confirmLabel = stringResource(R.string.action_save),
            initialName = project.name,
            initialClient = project.clientName,
            initialStatus = editedStatus,
            onStatusChange = { editedStatus = it },
            onDismiss = { showEditProject = false },
            onConfirm = { name, client ->
                viewModel.updateProject(project, name, client, editedStatus)
                showEditProject = false
            },
        )
    }

    if (showDeleteProject) {
        AlertDialog(
            onDismissRequest = { showDeleteProject = false },
            title = { Text("Projeyi sil") },
            text = { Text("\"${project.name}\" projesi ve tüm ekli dosyaları kalıcı olarak silinecek.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteProject = false
                        viewModel.deleteProject(project.id)
                    },
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteProject = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showSummaryDialog) {
        val summaryText = remember(data) { viewModel.buildSummaryText() }
        AlertDialog(
            onDismissRequest = { showSummaryDialog = false },
            title = { Text("Keşif Özeti") },
            text = {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        copyToClipboard(summaryText)
                        showSummaryDialog = false
                    },
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Kopyala")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSummaryDialog = false }) {
                    Text("Kapat")
                }
            },
        )
    }
}

@Composable
private fun DetailTabItem(
    label: String,
    count: Int,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(top = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) activeColor else inactiveColor,
                modifier = Modifier.size(19.dp),
            )
            if (count > 0) {
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) activeColor else inactiveColor,
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) activeColor else inactiveColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(if (selected) activeColor else Color.Transparent),
        )
    }
}
