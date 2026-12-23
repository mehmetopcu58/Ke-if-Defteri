package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProjectEntity::class,
        MediaItemEntity::class,
        MeasurementEntity::class,
        SketchEntity::class,
        NoteEntity::class,
        ExportEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class KesifDatabase : RoomDatabase() {
    abstract fun kesifDao(): KesifDao

    companion object {
        @Volatile
        private var INSTANCE: KesifDatabase? = null

        fun getInstance(context: Context): KesifDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KesifDatabase::class.java,
                    "kesif_defteri.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
