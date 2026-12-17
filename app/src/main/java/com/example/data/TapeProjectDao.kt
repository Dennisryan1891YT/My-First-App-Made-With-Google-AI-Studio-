package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TapeProjectDao {
  @Query("SELECT * FROM tape_projects ORDER BY updatedAtMs DESC")
  fun observeAllProjects(): Flow<List<TapeProjectEntity>>

  @Query("SELECT * FROM tape_projects WHERE id = :projectId LIMIT 1")
  fun observeProject(projectId: String): Flow<TapeProjectEntity?>

  @Query("SELECT * FROM tape_projects WHERE id = :projectId LIMIT 1")
  suspend fun getProjectById(projectId: String): TapeProjectEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertProject(entity: TapeProjectEntity)

  @Query("DELETE FROM tape_projects WHERE id = :projectId")
  suspend fun deleteProjectById(projectId: String)
}
