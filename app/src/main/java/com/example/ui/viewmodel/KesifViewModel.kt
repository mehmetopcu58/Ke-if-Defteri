package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ExportEntity
import com.example.data.ExportResult
import com.example.data.ExportService
import com.example.data.FieldAudioPlayer
import com.example.data.FieldAudioRecorder
import com.example.data.KesifRepository
import com.example.data.MeasurementEntity
import com.example.data.MediaItemEntity
import com.example.data.NoteEntity
import com.example.data.ProjectEntity
import com.example.data.ProjectSummary
import com.example.data.SketchEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed interface AppScreen {
    data object ProjectList : AppScreen
    data class ProjectDetail(val projectId: String) : AppScreen
    data class SketchEditor(val projectId: String, val sketch: SketchEntity? = null) : AppScreen
    data class PhotoAnnotator(val projectId: String, val mediaItem: MediaItemEntity) : AppScreen
}

sealed interface UiEvent {
    data class Message(val text: String) : UiEvent
    data class ShareZip(val result: ExportResult, val projectName: String) : UiEvent
}

data class ActiveProjectData(
    val project: ProjectEntity? = null,
    val media: List<MediaItemEntity> = emptyList(),
    val measurements: List<MeasurementEntity> = emptyList(),
    val sketches: List<SketchEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val exports: List<ExportEntity> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class KesifViewModel(
    application: Application,
    private val repository: KesifRepository,
) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("kesif_prefs", Context.MODE_PRIVATE)
    private val audioRecorder = FieldAudioRecorder(application)
    private val audioPlayer = FieldAudioPlayer()
    private var recordTimerJob: Job? = null
    private var pendingCameraFile: File? = null

    private val _screen = MutableStateFlow<AppScreen>(AppScreen.ProjectList)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _selectedProjectId = MutableStateFlow<String?>(null)

    private val _activeTab = MutableStateFlow(0)
    val activeTab: StateFlow<Int> = _activeTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _watermarkEnabled = MutableStateFlow(prefs.getBoolean(KEY_WATERMARK_ENABLED, true))
    val watermarkEnabled: StateFlow<Boolean> = _watermarkEnabled.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _recordingSeconds = MutableStateFlow(0)
    val recordingSeconds: StateFlow<Int> = _recordingSeconds.asStateFlow()

    private val _playingNoteId = MutableStateFlow<String?>(null)
    val playingNoteId: StateFlow<String?> = _playingNoteId.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    val projects: StateFlow<List<ProjectSummary>> = combine(
        repository.observeProjectSummaries(),
        _searchQuery,
    ) { list, query ->
        val q = query.trim()
        if (q.isEmpty()) list
        else list.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.clientName.contains(q, ignoreCase = true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allProjectsCount: StateFlow<Int> = repository.observeProjectSummaries()
        .let { flow ->
            combine(flow, _searchQuery) { list, _ -> list.size }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _activeProjectData = MutableStateFlow(ActiveProjectData())
    val activeProjectData: StateFlow<ActiveProjectData> = _activeProjectData.asStateFlow()

    private var projectObserveJob: Job? = null

    private fun observeProjectData(pid: String?) {
        projectObserveJob?.cancel()
        projectObserveJob = null
        // Synchronously clear previous project state so stale photos, measurements,
        // sketches, or notes can never flash or leak into another project.
        _activeProjectData.value = ActiveProjectData()
        if (pid == null) return
        projectObserveJob = viewModelScope.launch {
            val base = combine(
                repository.observeProject(pid),
                repository.observeMedia(pid),
                repository.observeMeasurements(pid),
                repository.observeSketches(pid),
                repository.observeNotes(pid),
            ) { project, media, measures, sketches, notes ->
                ActiveProjectData(
                    project = project,
                    media = media,
                    measurements = measures,
                    sketches = sketches,
                    notes = notes,
                )
            }
            combine(base, repository.observeExports(pid)) { data, exports ->
                data.copy(exports = exports)
            }.collect { data ->
                if (_selectedProjectId.value == pid) {
                    _activeProjectData.value = data
                }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleWatermarkEnabled() {
        val next = !_watermarkEnabled.value
        _watermarkEnabled.value = next
        prefs.edit().putBoolean(KEY_WATERMARK_ENABLED, next).apply()
        _events.tryEmit(
            UiEvent.Message(
                if (next) "Tarih ve proje adı filigranı açıldı" else "Filigran kapatıldı"
            )
        )
    }

    fun selectTab(index: Int) {
        if (_isRecording.value) stopAudioRecording()
        stopPlayback()
        _activeTab.value = index
    }

    fun openProject(projectId: String) {
        if (_isRecording.value) stopAudioRecording()
        stopPlayback()
        _selectedProjectId.value = projectId
        observeProjectData(projectId)
        _activeTab.value = 0
        _screen.value = AppScreen.ProjectDetail(projectId)
    }

    fun navigateBackFromDetail() {
        if (_isRecording.value) stopAudioRecording()
        stopPlayback()
        _selectedProjectId.value = null
        observeProjectData(null)
        _activeTab.value = 0
        _screen.value = AppScreen.ProjectList
    }

    fun openSketchEditor(projectId: String, existing: SketchEntity? = null) {
        if (_isRecording.value) stopAudioRecording()
        stopPlayback()
        _screen.value = AppScreen.SketchEditor(projectId, existing)
    }

    fun openPhotoAnnotator(projectId: String, mediaItem: MediaItemEntity) {
        if (_isRecording.value) stopAudioRecording()
        stopPlayback()
        _screen.value = AppScreen.PhotoAnnotator(projectId, mediaItem)
    }

    fun navigateBackToDetail(projectId: String) {
        _screen.value = AppScreen.ProjectDetail(projectId)
    }

    fun createProject(name: String, clientName: String, openAfterCreate: Boolean = true) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val created = repository.createProject(name, clientName)
            if (openAfterCreate) {
                openProject(created.id)
            } else {
                _events.tryEmit(UiEvent.Message("Proje oluşturuldu"))
            }
        }
    }

    fun updateProject(project: ProjectEntity, name: String, clientName: String, status: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.updateProject(
                project.copy(
                    name = name.trim(),
                    clientName = clientName.trim(),
                    status = status,
                )
            )
            _events.tryEmit(UiEvent.Message("Proje güncellendi"))
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
            if (_selectedProjectId.value == projectId) {
                navigateBackFromDetail()
            }
            _events.tryEmit(UiEvent.Message("Proje silindi"))
        }
    }

    // Photos
    fun prepareCameraOutputUri(): Uri {
        val file = repository.createCameraTempFile()
        pendingCameraFile = file
        return FileProvider.getUriForFile(
            getApplication(),
            "${getApplication<Application>().packageName}.fileprovider",
            file,
        )
    }

    fun onCameraPhotoCaptured(success: Boolean, projectId: String) {
        val file = pendingCameraFile
        pendingCameraFile = null
        if (!success || file == null || !file.exists()) {
            file?.delete()
            return
        }
        viewModelScope.launch {
            val data = activeProjectData.value
            val project = data.project
            repository.importPhotoFromFile(
                projectId = projectId,
                sourceFile = file,
                currentCount = data.media.size,
                watermarkEnabled = _watermarkEnabled.value,
                projectName = project?.name.orEmpty(),
                clientName = project?.clientName.orEmpty(),
            )
            _events.tryEmit(
                UiEvent.Message(
                    if (_watermarkEnabled.value) "Fotoğraf filigranlı olarak eklendi" else "Fotoğraf eklendi"
                )
            )
        }
    }

    fun onGalleryPhotosPicked(uris: List<Uri>, projectId: String) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val data = activeProjectData.value
            val project = data.project
            var count = data.media.size
            var added = 0
            for (uri in uris) {
                val res = repository.importPhotoFromUri(
                    projectId = projectId,
                    uri = uri,
                    currentCount = count,
                    watermarkEnabled = _watermarkEnabled.value,
                    projectName = project?.name.orEmpty(),
                    clientName = project?.clientName.orEmpty(),
                )
                if (res != null) {
                    count++
                    added++
                }
            }
            if (added > 0) {
                _events.tryEmit(UiEvent.Message("$added fotoğraf eklendi"))
            }
        }
    }

    fun saveAnnotatedPhoto(
        projectId: String,
        sourceMedia: MediaItemEntity,
        outputFile: File,
        widthPx: Int,
        heightPx: Int,
    ) {
        viewModelScope.launch {
            val count = activeProjectData.value.media.size
            repository.saveAnnotatedPhoto(
                projectId = projectId,
                sourceMedia = sourceMedia,
                outputFile = outputFile,
                widthPx = widthPx,
                heightPx = heightPx,
                currentCount = count,
            )
            _events.tryEmit(UiEvent.Message("İşaretli fotoğraf kaydedildi"))
            navigateBackToDetail(projectId)
        }
    }

    fun deleteMedia(item: MediaItemEntity) {
        viewModelScope.launch {
            repository.deleteMedia(item)
            _events.tryEmit(UiEvent.Message("Fotoğraf silindi"))
        }
    }

    // Measurements
    fun addMeasurement(projectId: String, label: String, valueNum: Double, unit: String, note: String) {
        viewModelScope.launch {
            val count = activeProjectData.value.measurements.size
            repository.addMeasurement(projectId, label, valueNum, unit, note, count)
        }
    }

    fun updateMeasurement(item: MeasurementEntity, label: String, valueNum: Double, unit: String, note: String) {
        viewModelScope.launch {
            repository.updateMeasurement(item.copy(label = label.trim(), valueNum = valueNum, unit = unit, note = note.trim()))
        }
    }

    fun duplicateMeasurement(item: MeasurementEntity) {
        viewModelScope.launch {
            val count = activeProjectData.value.measurements.size
            repository.duplicateMeasurement(item, count)
            _events.tryEmit(UiEvent.Message("Ölçü kopyalandı"))
        }
    }

    fun deleteMeasurement(item: MeasurementEntity) {
        viewModelScope.launch {
            repository.deleteMeasurement(item)
            _events.tryEmit(UiEvent.Message("Ölçü silindi"))
        }
    }

    fun buildCsvForClipboard(includeNote: Boolean = false): String {
        return ExportService.buildCsv(activeProjectData.value.measurements, includeNote = includeNote)
    }

    fun buildSummaryText(): String {
        val d = activeProjectData.value
        val project = d.project ?: return ""
        return ExportService.buildSummary(project, d.media, d.measurements, d.notes, d.sketches)
    }

    // Sketches
    fun saveSketch(sketch: SketchEntity) {
        viewModelScope.launch {
            repository.saveSketch(sketch)
            _events.tryEmit(UiEvent.Message("Kroki kaydedildi"))
            navigateBackToDetail(sketch.projectId)
        }
    }

    fun deleteSketch(sketch: SketchEntity) {
        viewModelScope.launch {
            repository.deleteSketch(sketch)
            _events.tryEmit(UiEvent.Message("Kroki silindi"))
        }
    }

    fun getSketchOutputDir(projectId: String): File = repository.subDir(projectId, "sketches")

    fun getPhotoOutputDir(projectId: String): File = repository.subDir(projectId, "photos")

    // Notes
    fun addTextNote(projectId: String, body: String) {
        if (body.isBlank()) return
        viewModelScope.launch {
            repository.addTextNote(projectId, body)
        }
    }

    fun updateTextNote(note: NoteEntity, body: String) {
        if (body.isBlank()) return
        viewModelScope.launch {
            repository.updateTextNote(note, body)
        }
    }

    fun deleteNote(note: NoteEntity) {
        if (_playingNoteId.value == note.id) stopPlayback()
        viewModelScope.launch {
            repository.deleteNote(note)
            _events.tryEmit(UiEvent.Message("Not silindi"))
        }
    }

    // Audio
    fun toggleAudioRecording(projectId: String) {
        if (_isRecording.value) {
            stopAudioRecording(projectId)
        } else {
            stopPlayback()
            val dir = repository.subDir(projectId, "audio")
            val result = audioRecorder.start(dir)
            result.onSuccess {
                _isRecording.value = true
                _recordingSeconds.value = 0
                recordTimerJob?.cancel()
                recordTimerJob = viewModelScope.launch {
                    while (_isRecording.value) {
                        delay(1000L)
                        _recordingSeconds.value += 1
                    }
                }
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message("Kayıt başlatılamadı: ${err.localizedMessage ?: "hata"}"))
            }
        }
    }

    private fun stopAudioRecording(projectId: String? = _selectedProjectId.value) {
        recordTimerJob?.cancel()
        recordTimerJob = null
        val saved = audioRecorder.stop()
        _isRecording.value = false
        _recordingSeconds.value = 0
        if (saved != null && projectId != null) {
            val (path, sec) = saved
            viewModelScope.launch {
                repository.addAudioNote(projectId, path, sec)
                _events.tryEmit(UiEvent.Message("Ses kaydı kaydedildi (${sec} sn)"))
            }
        }
    }

    fun togglePlayAudio(note: NoteEntity) {
        val path = note.audioPath ?: return
        if (_playingNoteId.value == note.id) {
            stopPlayback()
            return
        }
        if (_isRecording.value) stopAudioRecording()
        audioPlayer.play(
            noteId = note.id,
            path = path,
            onComplete = { _playingNoteId.value = null },
            onError = { msg ->
                _playingNoteId.value = null
                _events.tryEmit(UiEvent.Message(msg))
            },
        )
        _playingNoteId.value = note.id
    }

    private fun stopPlayback() {
        audioPlayer.stop()
        _playingNoteId.value = null
    }

    // Export ZIP
    fun exportProjectZip() {
        val data = activeProjectData.value
        val project = data.project ?: return
        if (_isExporting.value) return
        viewModelScope.launch {
            _isExporting.value = true
            runCatching {
                val result = ExportService.exportProjectZip(
                    context = getApplication(),
                    project = project,
                    media = data.media,
                    measures = data.measurements,
                    notes = data.notes,
                    sketches = data.sketches,
                )
                repository.recordExport(project.id, result.zipFile.absolutePath, "zip")
                result
            }.onSuccess { result ->
                _events.tryEmit(UiEvent.ShareZip(result, project.name))
            }.onFailure { err ->
                _events.tryEmit(UiEvent.Message("Dışa aktarma hatası: ${err.localizedMessage ?: "bilinmeyen hata"}"))
            }
            _isExporting.value = false
        }
    }

    fun createShareIntent(uri: Uri, mimeType: String, title: String): Intent {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, "Keşif paketi: $title")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, "Paketi Paylaş")
    }

    override fun onCleared() {
        projectObserveJob?.cancel()
        recordTimerJob?.cancel()
        audioRecorder.stopSilently()
        audioPlayer.stop()
        super.onCleared()
    }

    companion object {
        private const val KEY_WATERMARK_ENABLED = "watermark_enabled"
    }
}
