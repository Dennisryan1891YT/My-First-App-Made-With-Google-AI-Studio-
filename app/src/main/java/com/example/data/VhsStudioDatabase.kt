package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [TapeProjectEntity::class], version = 2, exportSchema = false)
abstract class VhsStudioDatabase : RoomDatabase() {
  abstract fun tapeProjectDao(): TapeProjectDao

  companion object {
    @Volatile private var instance: VhsStudioDatabase? = null

    private val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE tape_projects ADD COLUMN effectsJson TEXT NOT NULL DEFAULT '[]'"
          )
          db.execSQL(
            "ALTER TABLE tape_projects ADD COLUMN stickersJson TEXT NOT NULL DEFAULT '[]'"
          )
        }
      }

    fun getInstance(context: Context): VhsStudioDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                VhsStudioDatabase::class.java,
                "vhs_studio_db",
              )
              .addMigrations(MIGRATION_1_2)
              .build()
              .also { instance = it }
        }
    }
  }
}
