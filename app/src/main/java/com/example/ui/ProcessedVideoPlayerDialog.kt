package com.example.ui

import android.content.Context
import android.content.Intent
import android.graphics.Matrix
import android.net.Uri
import android.view.TextureView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.R
import com.example.model.ProcessedTapeEntry
import com.example.ui.theme.AnalogAmber
import com.example.ui.theme.CrtDeckCharcoal
import com.example.ui.theme.CrtElevatedSurface
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.ShareTechMonoFamily
import com.example.ui.theme.TapeLabelCream
import com.example.ui.theme.TapeMutedText
import com.example.ui.theme.TapeSubtleBorder
import kotlinx.coroutines.delay

@UnstableApi
@Composable
fun ProcessedVideoPlayerDialog(
  entry: ProcessedTapeEntry,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val player =
    remember(entry.uriString) {
      ExoPlayer.Builder(context).build().apply {
        setMediaItem(MediaItem.fromUri(Uri.parse(entry.uriString)))
        repeatMode = Player.REPEAT_MODE_ONE
        playWhenReady = true
        prepare()
      }
    }

  var isPlaying by remember(player) { mutableStateOf(true) }
  var positionMs by remember(player) { mutableLongStateOf(0L) }
  var durationMs by remember(player) { mutableLongStateOf(entry.durationMs.coerceAtLeast(1000L)) }
  var videoSize by remember(player) { mutableStateOf(VideoSize.UNKNOWN) }

  DisposableEffect(player) {
    val listener =
      object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
          isPlaying = playing
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          val dur = player.duration
          if (dur > 0L && dur != C.TIME_UNSET) durationMs = dur
        }

        override fun onVideoSizeChanged(size: VideoSize) {
          videoSize = size
        }
      }
    player.addListener(listener)
    onDispose {
      player.removeListener(listener)
      player.release()
    }
  }

  LaunchedEffect(player) {
    while (true) {
      positionMs = player.currentPosition.coerceAtLeast(0L)
      val dur = player.duration
      if (dur > 0L && dur != C.TIME_UNSET) durationMs = dur
      delay(60L)
    }
  }

  val aspect =
    remember(videoSize, entry.width, entry.height) {
      when {
        videoSize.width > 0 && videoSize.height > 0 ->
          (videoSize.width.toFloat() / videoSize.height.toFloat()).coerceIn(0.45f, 2.5f)
        entry.width > 0 && entry.height > 0 ->
          (entry.width.toFloat() / entry.height.toFloat()).coerceIn(0.45f, 2.5f)
        else -> 16f / 9f
      }
    }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = CrtDeckCharcoal,
      border = BorderStroke(1.5.dp, TapeSubtleBorder),
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 24.dp)
          .widthIn(max = 680.dp)
          .testTag("processed_video_player_dialog"),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = entry.title,
              style = MaterialTheme.typography.titleMedium,
              color = TapeLabelCream,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                buildString {
                  append("Processed MP4")
                  if (entry.width > 0 && entry.height > 0) append(" • ${entry.width}×${entry.height}")
                  append(" • ${entry.savedLocationLabel}")
                },
              fontFamily = ShareTechMonoFamily,
              style = MaterialTheme.typography.labelSmall,
              color = PhosphorCyan,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Row {
            IconButton(
              onClick = { shareProcessedTape(context, entry) },
              modifier = Modifier.testTag("processed_player_share_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Share,
                contentDescription = stringResource(R.string.cd_share_processed_tape),
                tint = AnalogAmber,
              )
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("processed_player_close_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Close player",
                tint = TapeLabelCream,
              )
            }
          }
        }

        Box(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(Color.Black),
          contentAlignment = Alignment.Center,
        ) {
          AndroidView(
            factory = { ctx ->
              TextureView(ctx).also { tv ->
                player.setVideoTextureView(tv)
                tv.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                  applyFitCenterMatrix(tv, videoSize)
                }
              }
            },
            update = { tv ->
              player.setVideoTextureView(tv)
              applyFitCenterMatrix(tv, videoSize)
            },
            modifier =
              Modifier.fillMaxWidth()
                .aspectRatio(aspect)
                .clip(RoundedCornerShape(14.dp)),
          )
        }

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = CrtElevatedSurface,
          border = BorderStroke(1.dp, TapeSubtleBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Slider(
              value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
              onValueChange = { target ->
                positionMs = target.toLong()
                player.seekTo(target.toLong())
              },
              valueRange = 0f..durationMs.toFloat().coerceAtLeast(1000f),
              colors = SliderDefaults.colors(thumbColor = PhosphorCyan, activeTrackColor = PhosphorCyan),
              modifier = Modifier.fillMaxWidth().testTag("processed_player_scrubber"),
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                  onClick = {
                    val target = (player.currentPosition - 2000L).coerceAtLeast(0L)
                    positionMs = target
                    player.seekTo(target)
                  },
                  modifier = Modifier.testTag("processed_player_rewind_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.FastRewind,
                    contentDescription = "Rewind 2 seconds",
                    tint = AnalogAmber,
                  )
                }
                IconButton(
                  onClick = {
                    if (player.isPlaying) player.pause() else player.play()
                  },
                  modifier = Modifier.testTag("processed_player_play_pause_button"),
                ) {
                  Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play_pause),
                    tint = PhosphorCyan,
                    modifier = Modifier.size(30.dp),
                  )
                }
                IconButton(
                  onClick = {
                    val target = (player.currentPosition + 2000L).coerceAtMost(durationMs)
                    positionMs = target
                    player.seekTo(target)
                  },
                  modifier = Modifier.testTag("processed_player_ff_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.FastForward,
                    contentDescription = "Fast forward 2 seconds",
                    tint = AnalogAmber,
                  )
                }
              }
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "${formatProcessedTime(positionMs)} / ${formatProcessedTime(durationMs)}",
                fontFamily = ShareTechMonoFamily,
                style = MaterialTheme.typography.labelSmall,
                color = TapeMutedText,
              )
            }
          }
        }
      }
    }
  }
}

fun shareProcessedTape(context: Context, entry: ProcessedTapeEntry) {
  runCatching {
    val shareIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, Uri.parse(entry.uriString))
        putExtra(Intent.EXTRA_TITLE, entry.title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    context.startActivity(Intent.createChooser(shareIntent, entry.title))
  }
}

private fun applyFitCenterMatrix(textureView: TextureView, videoSize: VideoSize) {
  val viewW = textureView.width.toFloat()
  val viewH = textureView.height.toFloat()
  val vidW = videoSize.width.toFloat()
  val vidH = videoSize.height.toFloat()
  if (viewW <= 0f || viewH <= 0f || vidW <= 0f || vidH <= 0f) return

  val scaleX = vidW / viewW
  val scaleY = vidH / viewH
  val maxScale = maxOf(scaleX, scaleY)
  val matrix = Matrix()
  matrix.setScale(scaleX / maxScale, scaleY / maxScale, viewW / 2f, viewH / 2f)
  textureView.setTransform(matrix)
}

fun formatProcessedTime(ms: Long): String {
  val totalSec = (ms.coerceAtLeast(0L) / 1000L)
  val mins = totalSec / 60L
  val secs = totalSec % 60L
  return String.format("%02d:%02d", mins, secs)
}
