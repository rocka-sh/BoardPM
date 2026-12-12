package com.boardpm.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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

private val BgColor = Color(0xFF0E0E0E)
private val PanelColor = Color(0xFF141414)
private val DrawerBgColor = Color(0xFF121212)
private val ActivePlayColor = Color(0xFF232323)
private val BorderColor = Color(0xFF333333)
private val TextPrimary = Color(0xFFF2F2F2)
private val TextSecondary = Color(0xFF9E9E9E)
private val BeatAccentOn = Color(0xFFFF5252)
private val BeatRegularOn = Color(0xFFF2F2F2)
private val BeatOff = Color(0xFF1E1E1E)
private val LineaOrange = Color(0xFFE67E22)
private val ScrimColor = Color(0xA6000000)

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

    // Ensure drawer cannot remain open once live setlist mode starts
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
            .background(BgColor)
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
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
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

        // Dimmed backdrop behind the sliding menu drawer
        AnimatedVisibility(
            visible = drawerOpen && !isSetlistMode,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ScrimColor)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { drawerOpen = false }
                    )
            )
        }

        // Sliding menu drawer covering part of the screen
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

@Composable
private fun SlidingMenuDrawer(
    onClose: () -> Unit,
    onAddSongClick: () -> Unit,
    onCreateSetlistClick: () -> Unit,
    onViewSetlistsClick: () -> Unit,
    onPlaySetlistClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth(0.70f)
            .background(DrawerBgColor)
            .border(1.dp, BorderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Menú",
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .semantics { contentDescription = "Cerrar menú" }
                    .clickable(role = Role.Button, onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "X",
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        HorizontalLine()

        DrawerMenuItem(label = "Agregar canción", onClick = onAddSongClick)
        DrawerMenuItem(label = "Crear setlist", onClick = onCreateSetlistClick)
        DrawerMenuItem(label = "Ver setlist", onClick = onViewSetlistsClick)
        DrawerMenuItem(label = "Reproducir setlist", onClick = onPlaySetlistClick)
    }
}

@Composable
private fun DrawerMenuItem(
    label: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 18.dp)
    ) {
        Text(
            text = label,
            color = TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium
        )
    }
    HorizontalLine()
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
            .background(BgColor)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Top bar: Hamburger menu in normal mode, or setlist info + "Salir" button in setlist mode
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSetlistMode) {
                Text(
                    text = "Setlist: ${setlistName.orEmpty()} ($setlistPosition/$setlistTotal)",
                    color = LineaOrange,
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
                        .background(PanelColor)
                        .border(1.dp, BeatAccentOn)
                        .semantics { contentDescription = "Salir del setlist" }
                        .clickable(role = Role.Button, onClick = onExitSetlistClick)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Salir",
                        color = BeatAccentOn,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
                HamburgerButton(onClick = onMenuClick)
            }
        }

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
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(5.dp))

        if (song == null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopStart
            ) {
                Text(
                    text = "Agrega carpetas con song.json en:\n$songsDirPath",
                    color = TextSecondary,
                    fontSize = 14.sp
                )
            }
            return@Column
        }

        // Body: Image right below the title on the left; chords, rhythm-BPM, beat lights, and "Linea" on the right
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(0.46f),
                horizontalAlignment = Alignment.Start
            ) {
                SongCover(
                    coverFile = song.coverFile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isSetlistMode) BgColor else PanelColor)
                        .border(1.dp, if (isSetlistMode) Color(0xFF222222) else BorderColor)
                        .semantics { contentDescription = "Abrir lista de pistas" }
                        .clickable(enabled = !isSetlistMode, role = Role.Button, onClick = onOpenTracksClick)
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Pistas",
                        color = if (isSetlistMode) Color(0xFF4A4A4A) else TextPrimary,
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
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = "tonalidad : ${song.tonalidad.ifBlank { "—" }}",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "${song.rhythm} - ${song.bpm} BPM",
                    color = TextPrimary,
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

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .background(LineaOrange)
                        .semantics { contentDescription = "Abrir notas Linea" }
                        .clickable(role = Role.Button, onClick = onOpenLineaClick)
                        .padding(horizontal = 24.dp, vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Linea",
                        color = BgColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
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
        // Separated BPM strip split 50/50: "+" above PLAY, "-" above track controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(PanelColor)
                .border(1.dp, BorderColor)
        ) {
            FlatControlCell(
                label = "+",
                description = "Subir BPM",
                fontSize = 26,
                enabled = enabled,
                onClick = onIncreaseBpm,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )

            VerticalLine()

            FlatControlCell(
                label = "-",
                description = "Bajar BPM",
                fontSize = 26,
                enabled = enabled,
                onClick = onDecreaseBpm,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Main controls box split 50/50: PLAY on left, single Up (▲) top-right, single Down (▼) bottom-right
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(PanelColor)
                .border(1.dp, BorderColor)
        ) {
            FlatControlCell(
                label = if (isPlaying) "STOP" else "PLAY",
                description = if (isPlaying) "Detener metrónomo" else "Iniciar metrónomo",
                fontSize = 32,
                backgroundColor = if (isPlaying) ActivePlayColor else PanelColor,
                enabled = enabled,
                onClick = onTogglePlay,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )

            VerticalLine()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                FlatControlCell(
                    label = "▲",
                    description = "Canción anterior",
                    fontSize = 24,
                    enabled = canPrev,
                    onClick = onPrevSong,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )

                HorizontalLine()

                FlatControlCell(
                    label = "▼",
                    description = "Siguiente canción",
                    fontSize = 24,
                    enabled = canNext,
                    onClick = onNextSong,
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
private fun HamburgerButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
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
