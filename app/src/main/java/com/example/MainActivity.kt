package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.model.VhsFormatPreset
import com.example.ui.CameraVhsScreen
import com.example.ui.CassetteShelfScreen
import com.example.ui.VhsEditorScreen
import com.example.ui.VhsStudioViewModel
import com.example.ui.theme.AnalogAmber
import com.example.ui.theme.VhsStudioTheme
import kotlinx.serialization.Serializable

@Serializable data object ShelfRoute

@Serializable data class EditorRoute(val projectId: String)

@Serializable data class CameraRoute(val presetName: String, val targetProjectId: String? = null)

@UnstableApi
class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      VhsStudioTheme {
        val navController = rememberNavController()
        val viewModel: VhsStudioViewModel = viewModel()

        val allProjects by viewModel.allProjects.collectAsStateWithLifecycle()
        val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
        val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
        val playheadMs by viewModel.playheadMs.collectAsStateWithLifecycle()
        val seekNonce by viewModel.seekNonce.collectAsStateWithLifecycle()
        val defaultPhotoDurationMs by viewModel.defaultPhotoDurationMs.collectAsStateWithLifecycle()
        val deviceAudioTracks by viewModel.deviceAudioTracks.collectAsStateWithLifecycle()
        val customFonts by viewModel.customFonts.collectAsStateWithLifecycle()
        val exportState by viewModel.exportState.collectAsStateWithLifecycle()
        val processedTapes by viewModel.processedTapes.collectAsStateWithLifecycle()
        val isImportingMedia by viewModel.isImportingMedia.collectAsStateWithLifecycle()

        NavHost(navController = navController, startDestination = ShelfRoute) {
          composable<ShelfRoute> {
            CassetteShelfScreen(
              projects = allProjects,
              processedTapes = processedTapes,
              onRefreshProcessedTapes = viewModel::refreshProcessedTapes,
              onCreateTemplate = { preset ->
                viewModel.createProject(preset) { createdId ->
                  navController.navigate(EditorRoute(createdId))
                }
              },
              onOpenCameraRecorder = {
                navController.navigate(
                  CameraRoute(presetName = VhsFormatPreset.STANDARD_VHS.name, targetProjectId = null)
                )
              },
              onOpenProject = { projectId ->
                viewModel.openProject(projectId)
                navController.navigate(EditorRoute(projectId))
              },
              onDeleteProject = { projectId -> viewModel.deleteProject(projectId) },
            )
          }

          composable<EditorRoute> { backStackEntry ->
            val route: EditorRoute = backStackEntry.toRoute()
            LaunchedEffect(route.projectId) {
              if (activeProject?.id != route.projectId) {
                viewModel.openProject(route.projectId)
              }
            }

            val project = activeProject
            if (project == null || project.id != route.projectId) {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AnalogAmber)
              }
            } else {
              VhsEditorScreen(
                project = project,
                playheadMs = playheadMs,
                seekNonce = seekNonce,
                isPlaying = isPlaying,
                defaultPhotoDurationMs = defaultPhotoDurationMs,
                deviceAudioTracks = deviceAudioTracks,
                customFonts = customFonts,
                exportState = exportState,
                isImportingMedia = isImportingMedia,
                onBack = {
                  viewModel.pausePreview()
                  navController.popBackStack()
                },
                onRenameProject = viewModel::renameActiveProject,
                onTogglePlayPause = viewModel::togglePlayPause,
                onRewind = { viewModel.rewind() },
                onFastForward = { viewModel.fastForward() },
                onSeekTo = viewModel::seekTo,
                onAddUris = viewModel::addMediaUris,
                onOpenCameraRecorder = {
                  viewModel.pausePreview()
                  navController.navigate(
                    CameraRoute(
                      presetName = project.formatPreset.name,
                      targetProjectId = project.id,
                    )
                  )
                },
                onRemoveClip = viewModel::removeClip,
                onUpdateClipDuration = viewModel::updateClipDuration,
                onToggleClipStaticCut = viewModel::toggleClipStaticCut,
                onUpdateIntro = viewModel::setTapeIntro,
                onUpdateDefaultPhotoDuration = viewModel::setDefaultPhotoDurationMs,
                onLoadDeviceAudio = viewModel::loadDeviceAudio,
                onSelectAudioTrack = viewModel::setAudioTrack,
                onClearAudioTrack = viewModel::clearAudioTrack,
                onUpdateVhsAudio = viewModel::updateVhsAudioEffect,
                onUpsertText = viewModel::upsertTextOverlay,
                onRemoveText = viewModel::removeTextOverlay,
                onImportCustomFont = viewModel::importCustomFont,
                onUpsertEffect = viewModel::upsertEffect,
                onRemoveEffect = viewModel::removeEffect,
                onUpsertSticker = viewModel::upsertSticker,
                onRemoveSticker = viewModel::removeSticker,
                onUpdateAnalogSignal = viewModel::updateAnalogSignal,
                onUpdateGenLoss = viewModel::updateGenerationLoss,
                onUpdateExportSettings = viewModel::updateExportSettings,
                onUpdateAspectRatio = viewModel::updateAspectRatio,
                onStartExport = viewModel::startExport,
                onCancelExport = viewModel::cancelExport,
                onResetExportState = viewModel::resetExportState,
              )
            }
          }

          composable<CameraRoute> { backStackEntry ->
            val route: CameraRoute = backStackEntry.toRoute()
            val preset =
              VhsFormatPreset.entries.firstOrNull { it.name == route.presetName }
                ?: VhsFormatPreset.STANDARD_VHS
            CameraVhsScreen(
              initialPreset = preset,
              onVideoRecorded = { uri, chosenPreset ->
                viewModel.addRecordedVideoClip(uri, chosenPreset, route.targetProjectId) { projectId ->
                  if (route.targetProjectId != null) {
                    navController.popBackStack()
                  } else {
                    navController.navigate(EditorRoute(projectId)) {
                      popUpTo<CameraRoute> { inclusive = true }
                    }
                  }
                }
              },
              onBack = { navController.popBackStack() },
            )
          }
        }
      }
    }
  }
}
