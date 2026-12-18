package com.example.data

import com.example.model.TapeProject
import com.example.model.VhsAspectRatio
import com.example.model.VhsFormatPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class TapeProjectRepository(private val dao: TapeProjectDao) {
  val allProjects: Flow<List<TapeProject>> =
    dao.observeAllProjects().map { entities -> entities.map { it.toDomain() } }

  fun observeProject(projectId: String): Flow<TapeProject?> =
    dao.observeProject(projectId).map { it?.toDomain() }

  suspend fun getProject(projectId: String): TapeProject? =
    dao.getProjectById(projectId)?.toDomain()

  suspend fun createProject(
    preset: VhsFormatPreset,
    customName: String? = null,
  ): TapeProject {
    val now = System.currentTimeMillis()
    val project =
      TapeProject(
        id = UUID.randomUUID().toString(),
        name = customName ?: "${preset.title} ${((now / 1000L) % 1000L)}",
        formatPreset = preset,
        createdAtMs = now,
        updatedAtMs = now,
        chromaticAberration = preset.defaultChromaticAberration,
        horizontalMotion = preset.defaultHorizontalMotion,
        scanlineIntensity = preset.defaultScanlines,
        horizontalSharpness = preset.defaultSharpness,
        exportResolution = preset.defaultResolution,
        exportFps = preset.defaultFps,
        deinterlaceForYouTube = false,
        aspectRatio =
          if (preset.isWidescreen) VhsAspectRatio.RATIO_16_9 else VhsAspectRatio.RATIO_4_3,
      )
    dao.upsertProject(project.toEntity())
    return project
  }

  suspend fun saveProject(project: TapeProject) {
    dao.upsertProject(project.copy(updatedAtMs = System.currentTimeMillis()).toEntity())
  }

  suspend fun deleteProject(projectId: String) {
    dao.deleteProjectById(projectId)
  }
}
