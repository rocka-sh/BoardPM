package com.boardpm.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

@Composable
fun MetronomeScreen(
    state: MetronomeUiState,
    onTogglePlay: () -> Unit,
    onPrevSong: () -> Unit,
    onNextSong: () -> Unit,
    onIncreaseBpm: () -> Unit,
    onDecreaseBpm: () -> Unit,
    onAddSongClick: () -> Unit = {},
    onCreateSetlistClick: () -> Unit = {},
    onViewSetlistsClick: () -> Unit = {},
    onPlaySetlistClick: () -> Unit = {},
    onExitSetlistClick: () -> Unit = {},
    onOpenLineaClick: () -> Unit = {},
    onOpenTracksClick: () -> Unit = {}
) {
    var drawerOpen by remember { mutableStateOf(false) }

    val isSetlistMode = state.isSetlistMode
    if (isSetlistMode && drawerOpen) {
        drawerOpen = false
    }

    BackHandler(enabled = drawerOpen) {
        drawerOpen = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BoardPmColors.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopSongSection(
                song = state.currentSong,
                isPlaying = state.isPlaying,
                currentBeat = state.currentBeat,
                songsDirPath = state.songsDirPath,
                isSetlistMode = isSetlistMode,
                setlistName = state.activeSetlist?.name,
                setlistPosition = if (isSetlistMode) state.activeSetlistIndex + 1 else 0,
                setlistTotal = state.activeSetlistSongs.size,
                onMenuClick = { if (!isSetlistMode) drawerOpen = true },
                onExitSetlistClick = onExitSetlistClick,
                onOpenLineaClick = onOpenLineaClick,
                onOpenTracksClick = onOpenTracksClick,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )

            BottomControlsSection(
                isPlaying = state.isPlaying,
                enabled = state.currentSong != null,
                canPrev = state.currentSong != null && state.canGoPrevious,
                canNext = state.currentSong != null && state.canGoNext,
                onTogglePlay = onTogglePlay,
                onPrevSong = onPrevSong,
                onNextSong = onNextSong,
                onIncreaseBpm = onIncreaseBpm,
                onDecreaseBpm = onDecreaseBpm,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(start = 5.dp, end = 5.dp, top = 20.dp, bottom = 15.dp)
            )
        }

        AnimatedVisibility(visible = drawerOpen && !isSetlistMode, enter = fadeIn(), exit = fadeOut()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BoardPmColors.Scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { drawerOpen = false }
                    )
            )
        }

        AnimatedVisibility(
            visible = drawerOpen && !isSetlistMode,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            SlidingMenuDrawer(
                onClose = { drawerOpen = false },
                onAddSongClick = {
                    drawerOpen = false
                    onAddSongClick()
                },
                onCreateSetlistClick = {
                    drawerOpen = false
                    onCreateSetlistClick()
                },
                onViewSetlistsClick = {
                    drawerOpen = false
                    onViewSetlistsClick()
                },
                onPlaySetlistClick = {
                    drawerOpen = false
                    onPlaySetlistClick()
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopSongSection(
    song: Song?,
    isPlaying: Boolean,
    currentBeat: Int,
    songsDirPath: String,
    isSetlistMode: Boolean,
    setlistName: String?,
    setlistPosition: Int,
    setlistTotal: Int,
    onMenuClick: () -> Unit,
    onExitSetlistClick: () -> Unit,
    onOpenLineaClick: () -> Unit,
    onOpenTracksClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(BoardPmColors.Bg)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (isSetlistMode) {
                Text(
                    text = "Setlist: ${setlistName.orEmpty()} ($setlistPosition/$setlistTotal)",
                    color = BoardPmColors.AccentOrange,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .background(BoardPmColors.Panel)
                        .border(1.dp, BoardPmColors.DangerRed)
                        .semantics { contentDescription = "Salir del setlist" }
                        .clickable(role = Role.Button, onClick = onExitSetlistClick)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "Salir", color = BoardPmColors.DangerRed, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
                HamburgerButton(onClick = onMenuClick)
            }
        }

        val headerText = when {
            song == null -> "Sin canciones"
            song.artist.isNotBlank() -> "${song.name} - ${song.artist}"
            else -> song.name
        }

        Text(
            text = headerText,
            color = BoardPmColors.TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Start,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(5.dp))

        if (song == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopStart) {
                Text(
                    text = "Agrega carpetas con song.json en:\n$songsDirPath",
                    color = BoardPmColors.TextSecondary,
                    fontSize = 14.sp
                )
            }
            return@Column
        }

        Row(modifier = Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(0.46f), horizontalAlignment = Alignment.Start) {
                SongCover(
                    coverFile = song.coverFile,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isSetlistMode) BoardPmColors.Bg else BoardPmColors.Panel)
                        .border(1.dp, if (isSetlistMode) Color(0xFF222222) else BoardPmColors.Border)
                        .semantics { contentDescription = "Abrir lista de pistas" }
                        .clickable(enabled = !isSetlistMode, role = Role.Button, onClick = onOpenTracksClick)
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Pistas",
                        color = if (isSetlistMode) BoardPmColors.TextDisabled else BoardPmColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(0.54f),
                verticalArrangement = Arrangement.Top,
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = song.chords.ifBlank { "—" },
                    color = BoardPmColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = "tonalidad : ${song.key.ifBlank { "—" }}",
                    color = BoardPmColors.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "${song.rhythm} - ${song.bpm} BPM",
                    color = BoardPmColors.TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1
                )

                Spacer(modifier = Modifier.height(10.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    repeat(song.beatsPerBar) { index ->
                        val lit = isPlaying && index == currentBeat
                        val fillColor = when {
                            lit && index == 0 -> BoardPmColors.DangerRed
                            lit -> BoardPmColors.TextPrimary
                            else -> BoardPmColors.BeatOff
                        }
                        val ringColor = if (lit) fillColor else BoardPmColors.Border

                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(fillColor)
                                .border(1.5.dp, ringColor, CircleShape)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .background(BoardPmColors.AccentOrange)
                        .semantics { contentDescription = "Abrir notas Linea" }
                        .clickable(role = Role.Button, onClick = onOpenLineaClick)
                        .padding(horizontal = 24.dp, vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "Linea", color = BoardPmColors.Bg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun BottomControlsSection(
    isPlaying: Boolean,
    enabled: Boolean,
    canPrev: Boolean,
    canNext: Boolean,
    onTogglePlay: () -> Unit,
    onPrevSong: () -> Unit,
    onNextSong: () -> Unit,
    onIncreaseBpm: () -> Unit,
    onDecreaseBpm: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(BoardPmColors.Panel)
                .border(1.dp, BoardPmColors.Border)
        ) {
            FlatControlCell(
                label = "+",
                description = "Subir BPM",
                fontSize = 26,
                enabled = enabled,
                onClick = onIncreaseBpm,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            VerticalLine()
            FlatControlCell(
                label = "-",
                description = "Bajar BPM",
                fontSize = 26,
                enabled = enabled,
                onClick = onDecreaseBpm,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(BoardPmColors.Panel)
                .border(1.dp, BoardPmColors.Border)
        ) {
            FlatControlCell(
                label = if (isPlaying) "STOP" else "PLAY",
                description = if (isPlaying) "Detener metrónomo" else "Iniciar metrónomo",
                fontSize = 32,
                backgroundColor = if (isPlaying) BoardPmColors.ActiveRow else BoardPmColors.Panel,
                enabled = enabled,
                onClick = onTogglePlay,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            VerticalLine()
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                FlatControlCell(
                    label = "▲",
                    description = "Canción anterior",
                    fontSize = 24,
                    enabled = canPrev,
                    onClick = onPrevSong,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                HorizontalLine()
                FlatControlCell(
                    label = "▼",
                    description = "Siguiente canción",
                    fontSize = 24,
                    enabled = canNext,
                    onClick = onNextSong,
                    modifier = Modifier.weight(1f).fillMaxWidth()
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
    backgroundColor: Color = BoardPmColors.Panel,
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
            color = if (enabled) BoardPmColors.TextPrimary else BoardPmColors.TextSecondary,
            fontSize = fontSize.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun HamburgerButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .size(48.dp)
            .semantics { contentDescription = "Menú" }
            .clickable(role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        repeat(3) {
            Box(modifier = Modifier.width(22.dp).height(2.dp).background(BoardPmColors.TextPrimary))
        }
    }
}

@Composable
private fun SongCover(coverFile: File?, modifier: Modifier = Modifier) {
    val bitmap = remember(coverFile?.absolutePath, coverFile?.lastModified()) {
        coverFile?.let { decodeSampledFileBitmap(it, reqMaxSidePx = 512) }
    }

    Box(
        modifier = modifier.background(BoardPmColors.Panel).border(1.dp, BoardPmColors.Border),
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
            Text(text = "IMG", color = BoardPmColors.TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}
