package com.boardpm.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardpm.app.model.MetronomeUiState
import com.boardpm.app.model.Song
import java.io.File

private val BgColor = Color(0xFF0E0E0E)
private val PanelColor = Color(0xFF141414)
private val ActivePlayColor = Color(0xFF232323)
private val BorderColor = Color(0xFF333333)
private val TextPrimary = Color(0xFFF2F2F2)
private val TextSecondary = Color(0xFF9E9E9E)
private val BeatAccentOn = Color(0xFFFF5252)
private val BeatRegularOn = Color(0xFFF2F2F2)
private val BeatOff = Color(0xFF1E1E1E)

private const val GOLDEN_RATIO = 1.618f

@Composable
fun MetronomeScreen(
    state: MetronomeUiState,
    onTogglePlay: () -> Unit,
    onPrevSong: () -> Unit,
    onNextSong: () -> Unit,
    onIncreaseBpm: () -> Unit,
    onDecreaseBpm: () -> Unit,
    onMenuClick: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgColor)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        TopSongSection(
            song = state.currentSong,
            isPlaying = state.isPlaying,
            currentBeat = state.currentBeat,
            songsDirPath = state.songsDirPath,
            onMenuClick = onMenuClick,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )

        HorizontalLine()

        BottomControlsSection(
            isPlaying = state.isPlaying,
            enabled = state.currentSong != null,
            onTogglePlay = onTogglePlay,
            onPrevSong = onPrevSong,
            onNextSong = onNextSong,
            onIncreaseBpm = onIncreaseBpm,
            onDecreaseBpm = onDecreaseBpm,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopSongSection(
    song: Song?,
    isPlaying: Boolean,
    currentBeat: Int,
    songsDirPath: String,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(BgColor)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Header: "Título - Artista" left-justified, hamburger menu top-right
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val headerText = if (song == null) {
                "Sin canciones"
            } else if (song.artist.isNotBlank()) {
                "${song.name} - ${song.artist}"
            } else {
                song.name
            }

            Text(
                text = headerText,
                color = TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Start,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            HamburgerButton(onClick = onMenuClick)
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (song == null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = "Agrega carpetas con song.json en:\n$songsDirPath",
                    color = TextSecondary,
                    fontSize = 14.sp
                )
            }
            return@Column
        }

        // Body: Image on the left, large song info + beat lights on the right
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.CenterStart
            ) {
                SongCover(
                    coverFile = song.coverFile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = song.chords.ifBlank { "—" },
                    color = TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "${song.rhythm} - ${song.bpm} BPM",
                    color = TextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1
                )

                Spacer(modifier = Modifier.height(16.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    repeat(song.beatsPerBar) { index ->
                        val lit = isPlaying && index == currentBeat
                        val fillColor = when {
                            lit && index == 0 -> BeatAccentOn
                            lit -> BeatRegularOn
                            else -> BeatOff
                        }
                        val ringColor = if (lit) fillColor else BorderColor

                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(fillColor)
                                .border(1.5.dp, ringColor, CircleShape)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomControlsSection(
    isPlaying: Boolean,
    enabled: Boolean,
    onTogglePlay: () -> Unit,
    onPrevSong: () -> Unit,
    onNextSong: () -> Unit,
    onIncreaseBpm: () -> Unit,
    onDecreaseBpm: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Golden ratio split: PLAY on left (1.618), Track + BPM controls on right (1.0)
    Row(modifier = modifier.background(PanelColor)) {
        FlatControlCell(
            label = if (isPlaying) "STOP" else "PLAY",
            description = if (isPlaying) "Detener metrónomo" else "Iniciar metrónomo",
            fontSize = 32,
            backgroundColor = if (isPlaying) ActivePlayColor else PanelColor,
            enabled = enabled,
            onClick = onTogglePlay,
            modifier = Modifier
                .weight(GOLDEN_RATIO)
                .fillMaxHeight()
        )

        VerticalLine()

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            // Top-right: divided vertically (< | >) for song navigation
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                FlatControlCell(
                    label = "<",
                    description = "Canción anterior",
                    fontSize = 28,
                    enabled = enabled,
                    onClick = onPrevSong,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )

                VerticalLine()

                FlatControlCell(
                    label = ">",
                    description = "Siguiente canción",
                    fontSize = 28,
                    enabled = enabled,
                    onClick = onNextSong,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }

            HorizontalLine()

            // Bottom-right: divided horizontally (+ / -) for BPM adjustment
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                FlatControlCell(
                    label = "+",
                    description = "Subir BPM",
                    fontSize = 28,
                    enabled = enabled,
                    onClick = onIncreaseBpm,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )

                HorizontalLine()

                FlatControlCell(
                    label = "-",
                    description = "Bajar BPM",
                    fontSize = 28,
                    enabled = enabled,
                    onClick = onDecreaseBpm,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun FlatControlCell(
    label: String,
    description: String,
    fontSize: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = PanelColor,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .background(backgroundColor)
            .semantics { contentDescription = description }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (enabled) TextPrimary else TextSecondary,
            fontSize = fontSize.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun HamburgerButton(onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = "Menú" }
            .clickable(role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        repeat(3) {
            Box(
                modifier = Modifier
                    .width(22.dp)
                    .height(2.dp)
                    .background(TextPrimary)
            )
        }
    }
}

@Composable
private fun SongCover(
    coverFile: File?,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(coverFile?.absolutePath, coverFile?.lastModified()) {
        coverFile?.let { decodeSampledBitmap(it, reqSizePx = 512) }
    }

    Box(
        modifier = modifier
            .background(PanelColor)
            .border(1.dp, BorderColor),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Portada de canción",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = "IMG",
                color = TextSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun HorizontalLine() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(BorderColor)
    )
}

@Composable
private fun VerticalLine() {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(1.dp)
            .background(BorderColor)
    )
}

private fun decodeSampledBitmap(file: File, reqSizePx: Int): Bitmap? {
    if (!file.isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var inSampleSize = 1
    while (bounds.outWidth / inSampleSize > reqSizePx * 2 &&
        bounds.outHeight / inSampleSize > reqSizePx * 2
    ) {
        inSampleSize *= 2
    }

    val options = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
    return BitmapFactory.decodeFile(file.absolutePath, options)
}
