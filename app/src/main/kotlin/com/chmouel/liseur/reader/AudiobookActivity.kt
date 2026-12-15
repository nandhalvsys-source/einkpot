package com.chmouel.liseur.reader

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Forward30
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chmouel.liseur.LiseurApplication
import com.chmouel.liseur.data.settings.AppSettings
import com.chmouel.liseur.ui.theme.LiseurTheme
import com.chmouel.liseur.ui.theme.SystemBarIcons
import com.chmouel.liseur.ui.theme.isDark
import java.io.File
import kotlinx.coroutines.delay

internal object AudioKind {
    private val AUDIO_EXTENSIONS = setOf("mp3", "m4b", "m4a", "ogg", "flac", "aac", "wav")

    fun isAudio(context: Context, url: String): Boolean {
        val lower = url.lowercase().substringBefore('?').substringBefore('#')
        if (AUDIO_EXTENSIONS.any { lower.endsWith(".$it") }) return true
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()?.lowercase()
        if (mime?.startsWith("audio/") == true) return true
        val name = DocumentKind.queryDisplayName(context, uri)?.lowercase() ?: return false
        return AUDIO_EXTENSIONS.any { name.endsWith(".$it") }
    }
}

/**
 * Self-contained audiobook player for MP3/M4B/M4A files using Android's
 * built-in MediaPlayer (zero third-party GPL dependencies).
 */
class AudiobookActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val url = intent.getStringExtra(EXTRA_URL)
        val bookId = intent.getStringExtra(EXTRA_ID) ?: url
        if (url.isNullOrBlank()) {
            finish()
            return
        }

        val container = (application as LiseurApplication).container
        val prefs = getSharedPreferences("audio_progress", MODE_PRIVATE)
        val initialPosMs = prefs.getInt(bookId ?: url, 0)

        setContent {
            val settings by container.appSettings.settings.collectAsState(initial = AppSettings())
            val appIsDark = settings.themeMode.isDark()
            SystemBarIcons(dark = appIsDark)
            LiseurTheme(
                darkTheme = appIsDark,
                dynamicColor = false,
                appThemeStyle = settings.appThemeStyle,
            ) {
                AudiobookScreen(
                    url = url,
                    initialPosMs = initialPosMs,
                    onSavePosition = { posMs ->
                        prefs.edit().putInt(bookId ?: url, posMs).apply()
                    },
                    onBack = { finish() },
                )
            }
        }
    }

    companion object {
        private const val EXTRA_URL = "url"
        private const val EXTRA_ID = "id"

        fun intent(context: Context, url: String, id: String = url): Intent =
            Intent(context, AudiobookActivity::class.java)
                .putExtra(EXTRA_URL, url)
                .putExtra(EXTRA_ID, id)
    }
}

@Composable
private fun AudiobookScreen(
    url: String,
    initialPosMs: Int,
    onSavePosition: (Int) -> Unit,
    onBack: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var title by remember { mutableStateOf("Audiobook") }
    var author by remember { mutableStateOf("Audio") }
    var coverBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var durationMs by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableIntStateOf(initialPosMs.coerceAtLeast(0)) }
    var isPlaying by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1.0f) }
    var sleepMinutesLeft by remember { mutableIntStateOf(0) }
    var loadError by remember { mutableStateOf(false) }

    val player = remember(url) {
        val uri = Uri.parse(url)
        runCatching {
            val mmr = MediaMetadataRetriever()
            if (uri.scheme == "file" && uri.path != null) {
                mmr.setDataSource(uri.path)
            } else {
                mmr.setDataSource(context, uri)
            }
            title = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?: DocumentKind.queryDisplayName(context, uri)?.substringBeforeLast('.')
                ?: "Audiobook"
            author = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?: mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                ?: "Audiobook"
            mmr.embeddedPicture?.let { bytes ->
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()?.let {
                    coverBitmap = it
                }
            }
            mmr.release()
        }

        runCatching {
            MediaPlayer().apply {
                if (uri.scheme == "file" && uri.path != null) {
                    setDataSource(File(uri.path!!).absolutePath)
                } else {
                    setDataSource(context, uri)
                }
                prepare()
                durationMs = duration.coerceAtLeast(0)
                if (initialPosMs in 1 until durationMs) {
                    seekTo(initialPosMs)
                }
            }
        }.onFailure { loadError = true }.getOrNull()
    }

    DisposableEffect(player) {
        onDispose {
            player?.let {
                onSavePosition(runCatching { it.currentPosition }.getOrDefault(positionMs))
                runCatching { it.release() }
            }
        }
    }

    LaunchedEffect(player, isPlaying) {
        while (player != null && isPlaying) {
            positionMs = runCatching { player.currentPosition }.getOrDefault(positionMs)
            onSavePosition(positionMs)
            if (!runCatching { player.isPlaying }.getOrDefault(false)) {
                isPlaying = false
            }
            delay(500)
        }
    }

    LaunchedEffect(sleepMinutesLeft, isPlaying) {
        if (sleepMinutesLeft > 0 && isPlaying) {
            delay(60_000)
            sleepMinutesLeft--
            if (sleepMinutesLeft == 0) {
                runCatching { player?.pause() }
                isPlaying = false
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "AUDIOBOOK",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }

            if (loadError || player == null) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("Could not open audio file", style = MaterialTheme.typography.titleMedium)
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .size(220.dp)
                            .aspectRatio(1f)
                            .border(BorderStroke(2.dp, MaterialTheme.colorScheme.outline), MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium),
                        contentAlignment = Alignment.Center,
                    ) {
                        val bmp = coverBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                Icons.Outlined.Headphones,
                                contentDescription = null,
                                modifier = Modifier.size(72.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = author,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (durationMs > 0) {
                        Slider(
                            value = positionMs.toFloat(),
                            onValueChange = {
                                positionMs = it.toInt()
                                runCatching { player.seekTo(positionMs) }
                            },
                            valueRange = 0f..durationMs.toFloat(),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(formatMs(positionMs), style = MaterialTheme.typography.labelMedium)
                        Text(formatMs(durationMs), style = MaterialTheme.typography.labelMedium)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(onClick = {
                            val target = (positionMs - 10_000).coerceAtLeast(0)
                            positionMs = target
                            runCatching { player.seekTo(target) }
                        }) {
                            Icon(Icons.Outlined.Replay10, contentDescription = "Back 10s")
                        }
                        Spacer(Modifier.width(16.dp))
                        Button(
                            onClick = {
                                if (isPlaying) {
                                    runCatching { player.pause() }
                                    isPlaying = false
                                } else {
                                    runCatching {
                                        player.playbackParams = PlaybackParams().setSpeed(speed)
                                        player.start()
                                    }
                                    isPlaying = true
                                }
                            },
                            modifier = Modifier.height(56.dp),
                        ) {
                            Icon(
                                if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isPlaying) "PAUSE" else "PLAY", fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(16.dp))
                        OutlinedButton(onClick = {
                            val target = (positionMs + 30_000).coerceAtMost(durationMs)
                            positionMs = target
                            runCatching { player.seekTo(target) }
                        }) {
                            Icon(Icons.Outlined.Forward30, contentDescription = "Forward 30s")
                        }
                    }

                    // Speed & Sleep Timer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1.0f, 1.25f, 1.5f, 2.0f).forEach { s ->
                                FilterChip(
                                    selected = speed == s,
                                    onClick = {
                                        speed = s
                                        if (isPlaying) {
                                            runCatching {
                                                player.playbackParams = PlaybackParams().setSpeed(s)
                                            }
                                        }
                                    },
                                    label = { Text("${s}x") },
                                )
                            }
                        }
                        FilterChip(
                            selected = sleepMinutesLeft > 0,
                            onClick = {
                                sleepMinutesLeft = when (sleepMinutesLeft) {
                                    0 -> 15
                                    in 1..15 -> 30
                                    else -> 0
                                }
                            },
                            label = {
                                Text(if (sleepMinutesLeft > 0) "Sleep ${sleepMinutesLeft}m" else "Sleep")
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun formatMs(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
