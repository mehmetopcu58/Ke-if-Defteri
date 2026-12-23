package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface KesifDao {
    // Projects
    @Query(
        """
        SELECT p.id, p.name, p.client_name, p.status, p.created_at, p.updated_at,
               (SELECT COUNT(*) FROM media_items m WHERE m.project_id = p.id AND m.is_hidden = 0) AS photoCount,
               (SELECT COUNT(*) FROM measurements ms WHERE ms.project_id = p.id) AS measureCount,
               (SELECT COUNT(*) FROM sketches s WHERE s.project_id = p.id) AS sketchCount,
               (SELECT COUNT(*) FROM notes n WHERE n.project_id = p.id) AS noteCount
        FROM projects p
        ORDER BY p.updated_at DESC
        """
    )
    fun observeProjectSummaries(): Flow<List<ProjectSummary>>

    @Query("SELECT * FROM projects WHERE id = :projectId LIMIT 1")
    fun observeProject(projectId: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :projectId LIMIT 1")
    suspend fun getProject(projectId: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity)

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("UPDATE projects SET updated_at = :timestamp WHERE id = :projectId")
    suspend fun touchProject(projectId: String, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: String)

    // Media items
    @Query(
        """
        SELECT * FROM media_items
        WHERE project_id = :projectId AND is_hidden = 0
        ORDER BY sort_order ASC, captured_at DESC
        """
    )
    fun observeMediaForProject(projectId: String): Flow<List<MediaItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedia(item: MediaItemEntity)

    @Delete
    suspend fun deleteMedia(item: MediaItemEntity)

    // Measurements
    @Query(
        """
        SELECT * FROM measurements
        WHERE project_id = :projectId
        ORDER BY sort_order ASC, created_at ASC
        """
    )
    fun observeMeasurementsForProject(projectId: String): Flow<List<MeasurementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeasurement(item: MeasurementEntity)

    @Update
    suspend fun updateMeasurement(item: MeasurementEntity)

    @Delete
    suspend fun deleteMeasurement(item: MeasurementEntity)

    // Sketches
    @Query(
        """
        SELECT * FROM sketches
        WHERE project_id = :projectId
        ORDER BY sort_order ASC, updated_at DESC
        """
    )
    fun observeSketchesForProject(projectId: String): Flow<List<SketchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSketch(item: SketchEntity)

    @Delete
    suspend fun deleteSketch(item: SketchEntity)

    // Notes
    @Query(
        """
        SELECT * FROM notes
        WHERE project_id = :projectId
        ORDER BY created_at DESC
        """
    )
    fun observeNotesForProject(projectId: String): Flow<List<NoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(item: NoteEntity)

    @Update
    suspend fun updateNote(item: NoteEntity)

    @Delete
    suspend fun deleteNote(item: NoteEntity)

    // Exports
    @Query(
        """
        SELECT * FROM exports
        WHERE project_id = :projectId
        ORDER BY created_at DESC
        """
    )
    fun observeExportsForProject(projectId: String): Flow<List<ExportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExport(item: ExportEntity)
}
