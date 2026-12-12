package com.boardpm.app.ui.songs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardpm.app.model.Song
import com.boardpm.app.model.SongCatalogSorter
import com.boardpm.app.model.TrackListRow
import com.boardpm.app.model.TrackSortMode
import com.boardpm.app.ui.theme.BoardPmColors
import com.boardpm.app.ui.theme.HeaderSquareButton
import com.boardpm.app.ui.theme.HorizontalLine

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TracksListOverlay(
    songs: List<Song>,
    currentSongId: String?,
    sortMode: TrackSortMode,
    onCycleSortMode: () -> Unit,
    onSelectSong: (String) -> Unit,
    onEditSong: (Song) -> Unit,
    onDeleteSong: (Song) -> Result<Unit>,
    onClose: () -> Unit,
    setlistName: String? = null
) {
    BackHandler(onBack = onClose)

    var actionSong by remember { mutableStateOf<Song?>(null) }
    val uniqueSongs = remember(songs) { songs.distinctBy { it.id } }
    val rows = remember(uniqueSongs, sortMode) { SongCatalogSorter.buildRows(uniqueSongs, sortMode) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BoardPmColors.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BoardPmColors.Panel)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeaderSquareButton(label = "X", description = "Cerrar lista de pistas", onClick = onClose)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = if (setlistName != null) "Setlist · ${uniqueSongs.size} pistas" else "Pistas (${uniqueSongs.size})",
                color = BoardPmColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .height(44.dp)
                    .background(BoardPmColors.Bg)
                    .border(1.dp, BoardPmColors.AccentOrange)
                    .semantics { contentDescription = "Cambiar orden de pistas" }
                    .clickable(role = Role.Button, onClick = onCycleSortMode)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = sortMode.label,
                    color = BoardPmColors.AccentOrange,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        HorizontalLine()

        if (rows.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp),
                contentAlignment = Alignment.TopStart
            ) {
                Text(
                    text = if (setlistName != null) "Este setlist no tiene pistas disponibles." else "No hay canciones guardadas.",
                    color = BoardPmColors.TextSecondary,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                items(
                    items = rows,
                    key = { row ->
                        when (row) {
                            is TrackListRow.ArtistHeader -> row.key
                            is TrackListRow.AlbumHeader -> row.key
                            is TrackListRow.SongItem -> "song:${row.song.id}"
                        }
                    }
                ) { row ->
                    when (row) {
                        is TrackListRow.ArtistHeader -> {
                            Column(modifier = Modifier.fillMaxWidth().background(BoardPmColors.Band)) {
                                Text(
                                    text = row.title,
                                    color = BoardPmColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                                HorizontalLine()
                            }
                        }

                        is TrackListRow.AlbumHeader -> {
                            Text(
                                text = row.title,
                                color = BoardPmColors.AccentOrange,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(BoardPmColors.Panel)
                                    .padding(start = 24.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)
                            )
                        }

                        is TrackListRow.SongItem -> {
                            TrackRowItem(
                                song = row.song,
                                isSelected = row.song.id == currentSongId,
                                sortMode = sortMode,
                                onClick = { onSelectSong(row.song.id) },
                                onLongClick = { actionSong = row.song }
                            )
                        }
                    }
                }
            }
        }
    }

    val selectedForAction = actionSong
    if (selectedForAction != null) {
        TrackOptionsDialog(
            song = selectedForAction,
            onDismiss = { actionSong = null },
            onEdit = {
                actionSong = null
                onEditSong(selectedForAction)
            },
            onConfirmDelete = {
                val result = onDeleteSong(selectedForAction)
                if (result.isSuccess) actionSong = null
                result
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrackRowItem(
    song: Song,
    isSelected: Boolean,
    sortMode: TrackSortMode,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val indent = when (sortMode) {
        TrackSortMode.ARTIST_ALBUM_ALPHA -> 32.dp
        TrackSortMode.ARTIST_ALPHA -> 24.dp
        TrackSortMode.ALPHABETICAL -> 16.dp
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isSelected) BoardPmColors.ActiveRow else BoardPmColors.Bg)
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = indent, end = 16.dp, top = 13.dp, bottom = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.name,
                    color = BoardPmColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (sortMode == TrackSortMode.ALPHABETICAL && song.artist.isNotBlank()) {
                    Text(
                        text = if (song.album.isNotBlank()) "${song.artist} · ${song.album}" else song.artist,
                        color = BoardPmColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "${song.rhythm} · ${song.bpm}",
                color = if (isSelected) BoardPmColors.AccentOrange else BoardPmColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
        HorizontalLine(color = BoardPmColors.SubtleDivider)
    }
}
