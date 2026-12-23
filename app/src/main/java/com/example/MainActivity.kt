package com.example

import android.app.Application
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.KesifDatabase
import com.example.data.KesifRepository
import com.example.ui.screens.ProjectDetailScreen
import com.example.ui.screens.ProjectListScreen
import com.example.ui.screens.SketchEditorScreen
import com.example.ui.theme.KesifDefteriTheme
import com.example.ui.theme.KesifNavyDeep
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.KesifViewModel
import com.example.ui.viewmodel.UiEvent

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(KesifNavyDeep.toArgb()),
        )

        val db = KesifDatabase.getInstance(applicationContext)
        val repository = KesifRepository(applicationContext, db.kesifDao())
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return KesifViewModel(application as Application, repository) as T
            }
        }

        setContent {
            KesifDefteriTheme {
                val viewModel: KesifViewModel = viewModel(factory = factory)
                val screen by viewModel.screen.collectAsStateWithLifecycle()
                val projects by viewModel.projects.collectAsStateWithLifecycle()
                val totalCount by viewModel.allProjectsCount.collectAsStateWithLifecycle()
                val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
                val watermarkEnabled by viewModel.watermarkEnabled.collectAsStateWithLifecycle()
                val activeData by viewModel.activeProjectData.collectAsStateWithLifecycle()
                val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
                val isExporting by viewModel.isExporting.collectAsStateWithLifecycle()
                val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()
                val recordingSeconds by viewModel.recordingSeconds.collectAsStateWithLifecycle()
                val playingNoteId by viewModel.playingNoteId.collectAsStateWithLifecycle()

                LaunchedEffect(viewModel) {
                    viewModel.events.collect { event ->
                        when (event) {
                            is UiEvent.Message -> {
                                Toast.makeText(this@MainActivity, event.text, Toast.LENGTH_SHORT).show()
                            }
                            is UiEvent.ShareZip -> {
                                val intent = viewModel.createShareIntent(
                                    uri = event.result.shareUri,
                                    mimeType = "application/zip",
                                    title = event.projectName,
                                )
                                runCatching { startActivity(intent) }
                                    .onFailure {
                                        Toast.makeText(
                                            this@MainActivity,
                                            "Paylaşım uygulaması bulunamadı",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                            }
                        }
                    }
                }

                Crossfade(targetState = screen, label = "screen_transition") { current ->
                    when (current) {
                        is AppScreen.ProjectList -> {
                            ProjectListScreen(
                                projects = projects,
                                totalCount = totalCount,
                                searchQuery = searchQuery,
                                onSearchChange = viewModel::updateSearchQuery,
                                onCreateProject = { name, client ->
                                    viewModel.createProject(name, client, openAfterCreate = true)
                                },
                                onOpenProject = viewModel::openProject,
                                onDeleteProject = viewModel::deleteProject,
                            )
                        }

                        is AppScreen.ProjectDetail -> {
                            androidx.compose.runtime.key(current.projectId) {
                                ProjectDetailScreen(
                                    expectedProjectId = current.projectId,
                                    data = activeData,
                                    activeTab = activeTab,
                                    watermarkEnabled = watermarkEnabled,
                                    isExporting = isExporting,
                                    isRecording = isRecording,
                                    recordingSeconds = recordingSeconds,
                                    playingNoteId = playingNoteId,
                                    viewModel = viewModel,
                                    onBack = viewModel::navigateBackFromDetail,
                                )
                            }
                        }

                        is AppScreen.SketchEditor -> {
                            androidx.compose.runtime.key(current.projectId, current.sketch?.id) {
                                SketchEditorScreen(
                                    projectId = current.projectId,
                                    existing = current.sketch,
                                    outputDir = viewModel.getSketchOutputDir(current.projectId),
                                    onSaveSketch = viewModel::saveSketch,
                                    onBack = { viewModel.navigateBackToDetail(current.projectId) },
                                )
                            }
                        }

                        is AppScreen.PhotoAnnotator -> {
                            androidx.compose.runtime.key(current.projectId, current.mediaItem.id) {
                                SketchEditorScreen(
                                    projectId = current.projectId,
                                    backgroundPhoto = current.mediaItem,
                                    outputDir = viewModel.getPhotoOutputDir(current.projectId),
                                    onSaveAnnotatedPhoto = { file, w, h ->
                                        viewModel.saveAnnotatedPhoto(
                                            projectId = current.projectId,
                                            sourceMedia = current.mediaItem,
                                            outputFile = file,
                                            widthPx = w,
                                            heightPx = h,
                                        )
                                    },
                                    onBack = { viewModel.navigateBackToDetail(current.projectId) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
