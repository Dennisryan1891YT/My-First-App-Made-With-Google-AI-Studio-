package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.TapeProject
import com.example.model.VhsFormatPreset
import com.example.ui.theme.AnalogAmber
import com.example.ui.theme.CrtDeckCharcoal
import com.example.ui.theme.CrtElevatedSurface
import com.example.ui.theme.CrtObsidian
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.ShareTechMonoFamily
import com.example.ui.theme.TapeLabelCream
import com.example.ui.theme.TapeMutedText
import com.example.ui.theme.TapeSubtleBorder
import com.example.ui.theme.VhsCrimson
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CassetteShelfScreen(
  projects: List<TapeProject>,
  onCreateTemplate: (VhsFormatPreset) -> Unit,
  onOpenCameraRecorder: () -> Unit,
  onOpenProject: (String) -> Unit,
  onDeleteProject: (String) -> Unit,
) {
  Scaffold(
    containerColor = CrtObsidian,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors = listOf(Color(0xFF0D1119), CrtObsidian, Color(0xFF07090D))
            )
          )
          .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier =
          Modifier.fillMaxSize()
            .widthIn(max = 760.dp)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        item {
          ShelfHeaderBanner(onOpenCameraRecorder = onOpenCameraRecorder)
        }

        item {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
              text = stringResource(R.string.templates_header),
              style = MaterialTheme.typography.titleSmall,
              color = PhosphorCyan,
            )
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              contentPadding = PaddingValues(end = 8.dp),
            ) {
              item {
                CameraTemplateCard(onClick = onOpenCameraRecorder)
              }
              items(VhsFormatPreset.entries, key = { it.name }) { preset ->
                FormatTemplateCard(
                  preset = preset,
                  onClick = { onCreateTemplate(preset) },
                )
              }
            }
          }
        }

        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.saved_cassettes_header),
              style = MaterialTheme.typography.titleSmall,
              color = AnalogAmber,
            )
            Text(
              text = "${projects.size} TAPES",
              style = MaterialTheme.typography.labelSmall,
              color = TapeMutedText,
            )
          }
        }

        if (projects.isEmpty()) {
          item {
            EmptyShelfCard(
              onNewStandardVhs = { onCreateTemplate(VhsFormatPreset.STANDARD_VHS) },
              onOpenCameraRecorder = onOpenCameraRecorder,
            )
          }
        } else {
          items(projects, key = { it.id }) { project ->
            SavedCassetteCard(
              project = project,
              onOpen = { onOpenProject(project.id) },
              onDelete = { onDeleteProject(project.id) },
            )
          }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
      }
    }
  }
}

@Composable
private fun ShelfHeaderBanner(onOpenCameraRecorder: () -> Unit) {
  Surface(
    shape = RoundedCornerShape(22.dp),
    color = CrtDeckCharcoal,
    border = BorderStroke(1.dp, TapeSubtleBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .background(
            Brush.linearGradient(
              colors = listOf(Color(0xFF171E2B), Color(0xFF10141D), Color(0xFF1C1520))
            )
          )
          .padding(20.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(
              modifier =
                Modifier.size(10.dp).clip(CircleShape).background(VhsCrimson)
            )
            Text(
              text = "SP • NTSC / PAL / HD",
              style = MaterialTheme.typography.labelSmall,
              color = PhosphorCyan,
            )
          }
          Text(
            text = stringResource(R.string.shelf_title),
            style = MaterialTheme.typography.displaySmall,
            color = TapeLabelCream,
          )
          Text(
            text = stringResource(R.string.shelf_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = TapeMutedText,
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Button(
          onClick = onOpenCameraRecorder,
          colors = ButtonDefaults.buttonColors(containerColor = VhsCrimson, contentColor = TapeLabelCream),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.height(48.dp).testTag("hero_record_camera_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Videocam,
            contentDescription = stringResource(R.string.cd_record_camera),
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("REC", style = MaterialTheme.typography.labelLarge)
        }
      }
    }
  }
}

@Composable
private fun CameraTemplateCard(onClick: () -> Unit) {
  Card(
    modifier =
      Modifier.width(188.dp)
        .height(152.dp)
        .testTag("template_camera_vhs")
        .clickable(onClick = onClick),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = Color(0xFF23131A)),
    border = BorderStroke(1.dp, VhsCrimson.copy(alpha = 0.65f)),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(14.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = VhsCrimson.copy(alpha = 0.25f),
        ) {
          Text(
            text = "LIVE REC",
            style = MaterialTheme.typography.labelSmall,
            color = VhsCrimson,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
          )
        }
        Icon(
          imageVector = Icons.Filled.Videocam,
          contentDescription = null,
          tint = VhsCrimson,
          modifier = Modifier.size(22.dp),
        )
      }
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "Record Camera as VHS",
          style = MaterialTheme.typography.titleMedium,
          color = TapeLabelCream,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "Shoot straight into a VHS tape project",
          style = MaterialTheme.typography.bodyMedium,
          color = TapeMutedText,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun FormatTemplateCard(
  preset: VhsFormatPreset,
  onClick: () -> Unit,
) {
  val accent =
    when (preset) {
      VhsFormatPreset.STANDARD_VHS -> AnalogAmber
      VhsFormatPreset.S_VHS -> PhosphorCyan
      VhsFormatPreset.W_VHS -> Color(0xFF7B9BFF)
      VhsFormatPreset.D_VHS -> Color(0xFF4ADE80)
      VhsFormatPreset.CUSTOM_VHS -> AnalogAmber
      VhsFormatPreset.HOLLYWOOD_MOVIE -> VhsCrimson
    }
  Card(
    modifier =
      Modifier.width(188.dp)
        .height(152.dp)
        .testTag("template_${preset.name.lowercase()}")
        .clickable(onClick = onClick),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = CrtElevatedSurface),
    border = BorderStroke(1.dp, TapeSubtleBorder),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(14.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = accent.copy(alpha = 0.16f),
        ) {
          Text(
            text = preset.badge,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
          )
        }
        Icon(
          imageVector =
            if (preset == VhsFormatPreset.HOLLYWOOD_MOVIE) Icons.Filled.Movie
            else if (preset.isWidescreen) Icons.Filled.Hd
            else Icons.Filled.Add,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(20.dp),
        )
      }
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = preset.title,
          style = MaterialTheme.typography.titleMedium,
          color = TapeLabelCream,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = preset.subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = TapeMutedText,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun SavedCassetteCard(
  project: TapeProject,
  onOpen: () -> Unit,
  onDelete: () -> Unit,
) {
  val formattedDate =
    SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()).format(Date(project.updatedAtMs))

  Card(
    modifier =
      Modifier.fillMaxWidth()
        .testTag("cassette_card_${project.id}")
        .clickable(onClick = onOpen),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = CrtDeckCharcoal),
    border = BorderStroke(1.dp, TapeSubtleBorder),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      CassetteSpineGraphic(
        accentColor =
          if (project.formatPreset == VhsFormatPreset.S_VHS) PhosphorCyan else AnalogAmber,
        modifier = Modifier.size(width = 74.dp, height = 50.dp),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = project.name,
          style = MaterialTheme.typography.titleMedium,
          color = TapeLabelCream,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "${project.formatPreset.badge} • ${project.exportResolution.label} • ${project.exportFps}fps",
            fontFamily = ShareTechMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = PhosphorCyan,
          )
        }
        Text(
          text = "${project.clips.size} clips • Updated $formattedDate",
          style = MaterialTheme.typography.bodyMedium,
          color = TapeMutedText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      IconButton(
        onClick = onDelete,
        modifier = Modifier.testTag("delete_project_${project.id}"),
      ) {
        Icon(
          imageVector = Icons.Filled.DeleteOutline,
          contentDescription = stringResource(R.string.cd_delete_project),
          tint = TapeMutedText,
          modifier = Modifier.size(22.dp),
        )
      }
    }
  }
}

@Composable
private fun CassetteSpineGraphic(accentColor: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    drawRoundRect(
      color = Color(0xFF0A0D12),
      cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
    )
    drawRoundRect(
      color = Color(0xFF2B3445),
      cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
      style = Stroke(width = 1.5.dp.toPx()),
    )
    // Label strip
    drawRoundRect(
      color = TapeLabelCream,
      topLeft = Offset(size.width * 0.1f, size.height * 0.14f),
      size = Size(size.width * 0.8f, size.height * 0.28f),
      cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
    )
    // Accent stripe on label
    drawRect(
      color = accentColor,
      topLeft = Offset(size.width * 0.1f, size.height * 0.34f),
      size = Size(size.width * 0.8f, size.height * 0.08f),
    )
    // Left & right tape spools
    val spoolY = size.height * 0.70f
    val r = size.height * 0.15f
    drawCircle(color = Color(0xFF2E384A), radius = r, center = Offset(size.width * 0.28f, spoolY))
    drawCircle(color = AnalogAmber, radius = r * 0.45f, center = Offset(size.width * 0.28f, spoolY))
    drawCircle(color = Color(0xFF2E384A), radius = r, center = Offset(size.width * 0.72f, spoolY))
    drawCircle(color = AnalogAmber, radius = r * 0.45f, center = Offset(size.width * 0.72f, spoolY))
  }
}

@Composable
private fun EmptyShelfCard(
  onNewStandardVhs: () -> Unit,
  onOpenCameraRecorder: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = CrtDeckCharcoal,
    border = BorderStroke(1.dp, TapeSubtleBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.VideoLibrary,
        contentDescription = null,
        tint = AnalogAmber,
        modifier = Modifier.size(44.dp),
      )
      Text(
        text = stringResource(R.string.empty_shelf_title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = TapeLabelCream,
      )
      Text(
        text = stringResource(R.string.empty_shelf_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = TapeMutedText,
      )
      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(top = 4.dp),
      ) {
        Button(
          onClick = onNewStandardVhs,
          colors = ButtonDefaults.buttonColors(containerColor = AnalogAmber, contentColor = CrtObsidian),
          modifier = Modifier.height(48.dp).testTag("empty_new_vhs_button"),
        ) {
          Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Blank VHS")
        }
        Button(
          onClick = onOpenCameraRecorder,
          colors = ButtonDefaults.buttonColors(containerColor = CrtElevatedSurface, contentColor = TapeLabelCream),
          modifier = Modifier.height(48.dp).testTag("empty_camera_button"),
        ) {
          Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Camera")
        }
      }
    }
  }
}
