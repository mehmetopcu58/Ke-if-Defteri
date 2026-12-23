package com.example.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    @ColumnInfo(name = "client_name") val clientName: String = "",
    val status: String = "open",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "media_items",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = MediaItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["source_media_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["project_id", "is_hidden", "sort_order"], name = "idx_media_project_order"),
        Index(value = ["source_media_id"]),
    ],
)
data class MediaItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "project_id") val projectId: String,
    val kind: String = "photo",
    @ColumnInfo(name = "source_media_id") val sourceMediaId: String? = null,
    @ColumnInfo(name = "file_path") val filePath: String,
    @ColumnInfo(name = "thumb_path") val thumbPath: String? = null,
    @ColumnInfo(name = "captured_at") val capturedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    @ColumnInfo(name = "is_hidden") val isHidden: Boolean = false,
    val stamped: Boolean = true,
    @ColumnInfo(name = "width_px") val widthPx: Int? = null,
    @ColumnInfo(name = "height_px") val heightPx: Int? = null,
)

@Entity(
    tableName = "measurements",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = MediaItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["media_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["project_id", "sort_order"], name = "idx_measurements_project"),
        Index(value = ["media_id"]),
    ],
)
data class MeasurementEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "project_id") val projectId: String,
    @ColumnInfo(name = "media_id") val mediaId: String? = null,
    val label: String,
    @ColumnInfo(name = "value_num") val valueNum: Double,
    val unit: String = "mm",
    val note: String = "",
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "sketches",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["project_id", "sort_order"])],
)
data class SketchEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "project_id") val projectId: String,
    val title: String,
    @ColumnInfo(name = "grid_enabled") val gridEnabled: Boolean = true,
    @ColumnInfo(name = "vector_json") val vectorJson: String = "[]",
    @ColumnInfo(name = "preview_path") val previewPath: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "notes",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["project_id", "created_at"], name = "idx_notes_project")],
)
data class NoteEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "project_id") val projectId: String,
    val kind: String, // "text" | "audio"
    @ColumnInfo(name = "body_text") val bodyText: String? = null,
    @ColumnInfo(name = "audio_path") val audioPath: String? = null,
    @ColumnInfo(name = "duration_sec") val durationSec: Int? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "exports",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["project_id"])],
)
data class ExportEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "project_id") val projectId: String,
    @ColumnInfo(name = "export_type") val exportType: String,
    @ColumnInfo(name = "file_path") val filePath: String,
    @ColumnInfo(name = "include_hidden") val includeHidden: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
)

data class ProjectSummary(
    val id: String,
    val name: String,
    @ColumnInfo(name = "client_name") val clientName: String,
    val status: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    val photoCount: Int,
    val measureCount: Int,
    val sketchCount: Int,
    val noteCount: Int,
)
