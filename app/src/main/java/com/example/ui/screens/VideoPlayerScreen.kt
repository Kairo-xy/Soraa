package com.example.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.FormatUtils
import com.example.core.LocalMediaImporter
import com.example.core.SubtitleCue
import com.example.data.db.ChapterEntity
import com.example.data.db.MediaEntity
import com.example.data.prefs.SoraSettings
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun VideoPlayerScreen(
    media: MediaEntity,
    chapter: ChapterEntity,
    importer: LocalMediaImporter,
    settings: SoraSettings,
    onSaveProgress: (posMs: Long, durMs: Long) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var isLocked by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var currentMs by remember { mutableLongStateOf(chapter.lastPositionMs) }
    var durationMs by remember { mutableLongStateOf(chapter.durationMs) }
    var speed by remember { mutableFloatStateOf(settings.videoDefaultSpeed) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var subtitles by remember { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    var retryKey by remember { mutableStateOf(0) }

    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            subtitles = importer.parseSubtitles(uri)
        }
    }

    val saveAndBack = {
        onSaveProgress(currentMs, durationMs)
        onBack()
    }
    BackHandler(onBack = saveAndBack)

    // Poll playback position
    LaunchedEffect(videoViewRef, isPlaying) {
        while (true) {
            val vv = videoViewRef
            if (vv != null && errorMessage == null) {
                runCatching {
                    if (vv.isPlaying) {
                        currentMs = vv.currentPosition.toLong()
                        durationMs = vv.duration.toLong().coerceAtLeast(durationMs)
                    }
                }
            }
            delay(400)
        }
    }

    // Periodic progress persistence
    LaunchedEffect(currentMs / 5000L) {
        if (durationMs > 0L) onSaveProgress(currentMs, durationMs)
    }

    DisposableEffect(chapter.id) {
        onDispose {
            onSaveProgress(currentMs, durationMs)
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    val activeSubtitle = remember(subtitles, currentMs) {
        subtitles.firstOrNull { currentMs in it.startMs..it.endMs }?.text
    }

    val applySpeed: (Float) -> Unit = { s ->
        speed = s
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                mediaPlayerRef?.playbackParams = mediaPlayerRef!!.playbackParams.setSpeed(s)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(isLocked, settings.videoDoubleTapSeekSec) {
                detectTapGestures(
                    onTap = { showControls = !showControls },
                    onDoubleTap = { pos ->
                        if (isLocked) return@detectTapGestures
                        val delta = settings.videoDoubleTapSeekSec * 1000L
                        val target = if (pos.x < size.width / 2f) {
                            (currentMs - delta).coerceAtLeast(0L)
                        } else {
                            (currentMs + delta).coerceAtMost(durationMs.coerceAtLeast(0L))
                        }
                        videoViewRef?.seekTo(target.toInt())
                        currentMs = target
                    },
                )
            },
    ) {
        val videoUri = remember(chapter.sourceUri, retryKey) {
            if (chapter.sourceUri.startsWith("http") || chapter.sourceUri.startsWith("content://")) {
                Uri.parse(chapter.sourceUri)
            } else {
                Uri.fromFile(File(chapter.sourceUri))
            }
        }

        if (errorMessage == null) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        videoViewRef = this
                        setOnPreparedListener { mp ->
                            mediaPlayerRef = mp
                            durationMs = mp.duration.toLong().coerceAtLeast(0L)
                            if (settings.videoAutoResume && chapter.lastPositionMs > 1000L) {
                                seekTo(chapter.lastPositionMs.toInt())
                            }
                            if (isMuted) mp.setVolume(0f, 0f)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && speed != 1f) {
                                runCatching { mp.playbackParams = mp.playbackParams.setSpeed(speed) }
                            }
                            start()
                            isPlaying = true
                        }
                        setOnCompletionListener {
                            isPlaying = false
                            onSaveProgress(durationMs, durationMs)
                        }
                        setOnErrorListener { _, what, extra ->
                            errorMessage = "Playback failed (code $what/$extra). This codec or container may not be supported by Android's native decoder."
                            true
                        }
                        setVideoURI(videoUri)
                    }
                },
                modifier = Modifier.fillMaxSize().align(Alignment.Center),
            )
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Unable to Play Video", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(errorMessage!!, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.78f), textAlign = TextAlign.Center)
                Button(onClick = { errorMessage = null; retryKey++ }) { Text("Retry") }
            }
        }

        // Subtitle Overlay
        if (!activeSubtitle.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = if (showControls) 118.dp else 36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = activeSubtitle,
                    color = Color.White,
                    fontSize = settings.videoSubtitleSizeSp.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Controls Overlay
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = saveAndBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(media.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(chapter.title, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
                    }
                    IconButton(onClick = { isLocked = !isLocked }) {
                        Icon(if (isLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen, contentDescription = "Lock controls", tint = Color.White)
                    }
                    if (!isLocked) {
                        IconButton(onClick = { subtitlePicker.launch(arrayOf("text/*", "application/x-subrip", "*/*")) }) {
                            Icon(Icons.Outlined.Subtitles, contentDescription = "Load subtitles", tint = if (subtitles.isNotEmpty()) MaterialTheme.colorScheme.primary else Color.White)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            IconButton(onClick = {
                                val act = context as? Activity ?: return@IconButton
                                runCatching {
                                    act.enterPictureInPictureMode(
                                        PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build(),
                                    )
                                }
                            }) {
                                Icon(Icons.Outlined.PictureInPictureAlt, contentDescription = "Picture in picture", tint = Color.White)
                            }
                        }
                    }
                }

                // Center Play/Seek Controls
                if (!isLocked) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                val target = (currentMs - settings.videoDoubleTapSeekSec * 1000L).coerceAtLeast(0L)
                                videoViewRef?.seekTo(target.toInt())
                                currentMs = target
                            },
                            modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                        ) {
                            Icon(Icons.Outlined.Replay10, contentDescription = "Rewind", tint = Color.White)
                        }
                        IconButton(
                            onClick = {
                                val vv = videoViewRef ?: return@IconButton
                                if (vv.isPlaying) { vv.pause(); isPlaying = false }
                                else { vv.start(); isPlaying = true }
                            },
                            modifier = Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                        ) {
                            Icon(
                                if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                val target = (currentMs + settings.videoDoubleTapSeekSec * 1000L).coerceAtMost(durationMs.coerceAtLeast(0L))
                                videoViewRef?.seekTo(target.toInt())
                                currentMs = target
                            },
                            modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                        ) {
                            Icon(Icons.Outlined.Forward10, contentDescription = "Forward", tint = Color.White)
                        }
                    }

                    // Bottom Scrubber & Speed
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Slider(
                                value = currentMs.toFloat().coerceIn(0f, durationMs.coerceAtLeast(1L).toFloat()),
                                onValueChange = {
                                    currentMs = it.toLong()
                                    videoViewRef?.seekTo(it.toInt())
                                },
                                valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    "${FormatUtils.formatDuration(currentMs)} / ${FormatUtils.formatDuration(durationMs)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = {
                                        val next = when (speed) {
                                            0.5f -> 0.75f; 0.75f -> 1f; 1f -> 1.25f; 1.25f -> 1.5f; 1.5f -> 2f; else -> 0.5f
                                        }
                                        applySpeed(next)
                                    }) {
                                        Text("${speed}x", color = MaterialTheme.colorScheme.primary)
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    IconButton(onClick = {
                                        isMuted = !isMuted
                                        val v = if (isMuted) 0f else 1f
                                        mediaPlayerRef?.setVolume(v, v)
                                    }) {
                                        Icon(
                                            if (isMuted) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
                                            contentDescription = "Mute toggle",
                                            tint = Color.White,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
