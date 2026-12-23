package com.example.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class KesifRepository(
    private val context: Context,
    private val dao: KesifDao,
) {
    fun observeProjectSummaries(): Flow<List<ProjectSummary>> = dao.observeProjectSummaries()

    fun observeProject(projectId: String): Flow<ProjectEntity?> = dao.observeProject(projectId)

    fun observeMedia(projectId: String): Flow<List<MediaItemEntity>> =
        dao.observeMediaForProject(projectId)

    fun observeMeasurements(projectId: String): Flow<List<MeasurementEntity>> =
        dao.observeMeasurementsForProject(projectId)

    fun observeSketches(projectId: String): Flow<List<SketchEntity>> =
        dao.observeSketchesForProject(projectId)

    fun observeNotes(projectId: String): Flow<List<NoteEntity>> =
        dao.observeNotesForProject(projectId)

    fun observeExports(projectId: String): Flow<List<ExportEntity>> =
        dao.observeExportsForProject(projectId)

    fun projectDir(projectId: String): File {
        return File(context.filesDir, "projects/$projectId").apply { mkdirs() }
    }

    fun subDir(projectId: String, name: String): File {
        return File(projectDir(projectId), name).apply { mkdirs() }
    }

    fun createCameraTempFile(): File {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        return File(dir, "capture_${System.currentTimeMillis()}.jpg")
    }

    suspend fun createProject(name: String, clientName: String): ProjectEntity {
        val now = System.currentTimeMillis()
        val project = ProjectEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            clientName = clientName.trim(),
            status = "open",
            createdAt = now,
            updatedAt = now,
        )
        dao.insertProject(project)
        projectDir(project.id)
        return project
    }

    suspend fun updateProject(project: ProjectEntity) {
        dao.updateProject(project.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteProject(projectId: String) {
        dao.deleteProjectById(projectId)
        withContext(Dispatchers.IO) {
            File(context.filesDir, "projects/$projectId").deleteRecursively()
        }
    }

    suspend fun importPhotoFromFile(
        projectId: String,
        sourceFile: File,
        currentCount: Int,
        watermarkEnabled: Boolean = true,
        projectName: String = "",
        clientName: String = "",
    ): MediaItemEntity {
        return withContext(Dispatchers.IO) {
            val timestamp = System.currentTimeMillis()
            val destDir = subDir(projectId, "photos")
            val destFile = File(destDir, "$timestamp.jpg")

            val upright = PhotoProcessingHelper.decodeUprightBitmap(sourceFile, maxDimensionPx = 1920)
            val dims: Pair<Int, Int> = if (upright != null) {
                val finalBmp = if (watermarkEnabled) {
                    val stampedBmp = PhotoProcessingHelper.applyWatermark(
                        source = upright,
                        projectName = projectName,
                        clientName = clientName,
                        timestampMs = timestamp,
                    )
                    upright.recycle()
                    stampedBmp
                } else {
                    upright
                }
                val saved = PhotoProcessingHelper.saveJpeg(finalBmp, destFile, quality = 88)
                finalBmp.recycle()
                saved
            } else {
                sourceFile.copyTo(destFile, overwrite = true)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(destFile.absolutePath, bounds)
                bounds.outWidth to bounds.outHeight
            }
            sourceFile.delete()

            val entity = MediaItemEntity(
                projectId = projectId,
                kind = "photo",
                filePath = destFile.absolutePath,
                capturedAt = timestamp,
                sortOrder = currentCount,
                stamped = watermarkEnabled,
                widthPx = dims.first.takeIf { it > 0 },
                heightPx = dims.second.takeIf { it > 0 },
            )
            dao.insertMedia(entity)
            dao.touchProject(projectId)
            entity
        }
    }

    suspend fun importPhotoFromUri(
        projectId: String,
        uri: Uri,
        currentCount: Int,
        watermarkEnabled: Boolean = true,
        projectName: String = "",
        clientName: String = "",
    ): MediaItemEntity? {
        return withContext(Dispatchers.IO) {
            val input = context.contentResolver.openInputStream(uri) ?: return@withContext null
            val tempFile = createCameraTempFile()
            input.use { stream ->
                FileOutputStream(tempFile).use { out ->
                    stream.copyTo(out)
                }
            }
            importPhotoFromFile(
                projectId = projectId,
                sourceFile = tempFile,
                currentCount = currentCount,
                watermarkEnabled = watermarkEnabled,
                projectName = projectName,
                clientName = clientName,
            )
        }
    }

    suspend fun saveAnnotatedPhoto(
        projectId: String,
        sourceMedia: MediaItemEntity,
        outputFile: File,
        widthPx: Int,
        heightPx: Int,
        currentCount: Int,
    ): MediaItemEntity {
        val entity = MediaItemEntity(
            projectId = projectId,
            kind = "photo",
            sourceMediaId = sourceMedia.id,
            filePath = outputFile.absolutePath,
            capturedAt = System.currentTimeMillis(),
            sortOrder = currentCount,
            stamped = sourceMedia.stamped,
            widthPx = widthPx.takeIf { it > 0 },
            heightPx = heightPx.takeIf { it > 0 },
        )
        dao.insertMedia(entity)
        dao.touchProject(projectId)
        return entity
    }

    suspend fun deleteMedia(item: MediaItemEntity) {
        dao.deleteMedia(item)
        dao.touchProject(item.projectId)
        withContext(Dispatchers.IO) {
            runCatching { File(item.filePath).delete() }
            item.thumbPath?.let { runCatching { File(it).delete() } }
        }
    }

    suspend fun addMeasurement(
        projectId: String,
        label: String,
        valueNum: Double,
        unit: String,
        note: String,
        currentCount: Int,
    ) {
        val entity = MeasurementEntity(
            projectId = projectId,
            label = label.trim(),
            valueNum = valueNum,
            unit = unit,
            note = note.trim(),
            sortOrder = currentCount,
            createdAt = System.currentTimeMillis(),
        )
        dao.insertMeasurement(entity)
        dao.touchProject(projectId)
    }

    suspend fun updateMeasurement(item: MeasurementEntity) {
        dao.updateMeasurement(item)
        dao.touchProject(item.projectId)
    }

    suspend fun duplicateMeasurement(item: MeasurementEntity, currentCount: Int) {
        val copy = item.copy(
            id = UUID.randomUUID().toString(),
            sortOrder = currentCount,
            createdAt = System.currentTimeMillis(),
        )
        dao.insertMeasurement(copy)
        dao.touchProject(item.projectId)
    }

    suspend fun deleteMeasurement(item: MeasurementEntity) {
        dao.deleteMeasurement(item)
        dao.touchProject(item.projectId)
    }

    suspend fun saveSketch(sketch: SketchEntity) {
        dao.insertSketch(sketch)
        dao.touchProject(sketch.projectId)
    }

    suspend fun deleteSketch(sketch: SketchEntity) {
        dao.deleteSketch(sketch)
        dao.touchProject(sketch.projectId)
        withContext(Dispatchers.IO) {
            runCatching { File(sketch.previewPath).delete() }
        }
    }

    suspend fun addTextNote(projectId: String, body: String) {
        val entity = NoteEntity(
            projectId = projectId,
            kind = "text",
            bodyText = body.trim(),
            createdAt = System.currentTimeMillis(),
        )
        dao.insertNote(entity)
        dao.touchProject(projectId)
    }

    suspend fun updateTextNote(note: NoteEntity, newBody: String) {
        dao.updateNote(note.copy(bodyText = newBody.trim()))
        dao.touchProject(note.projectId)
    }

    suspend fun addAudioNote(projectId: String, audioPath: String, durationSec: Int) {
        val entity = NoteEntity(
            projectId = projectId,
            kind = "audio",
            audioPath = audioPath,
            durationSec = durationSec,
            createdAt = System.currentTimeMillis(),
        )
        dao.insertNote(entity)
        dao.touchProject(projectId)
    }

    suspend fun deleteNote(note: NoteEntity) {
        dao.deleteNote(note)
        dao.touchProject(note.projectId)
        if (note.kind == "audio" && !note.audioPath.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching { File(note.audioPath).delete() }
            }
        }
    }

    suspend fun recordExport(projectId: String, filePath: String, type: String = "zip"): ExportEntity {
        val export = ExportEntity(
            projectId = projectId,
            exportType = type,
            filePath = filePath,
            createdAt = System.currentTimeMillis(),
        )
        dao.insertExport(export)
        dao.touchProject(projectId)
        return export
    }
}
