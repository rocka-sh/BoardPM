package com.boardpm.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

private val ListBg = Color(0xFF0E0E0E)
private val ListHeaderBg = Color(0xFF141414)
private val ArtistBandBg = Color(0xFF1B1B1B)
private val AlbumBandBg = Color(0xFF131313)
private val ActiveRowBg = Color(0xFF222222)
private val ListBorder = Color(0xFF333333)
private val ListText = Color(0xFFF2F2F2)
private val ListMuted = Color(0xFF9E9E9E)
private val AccentOrange = Color(0xFFE67E22)

@Composable
fun TracksListOverlay(
    songs: List<Song>,
    currentSongId: String?,
    sortMode: TrackSortMode,
    onCycleSortMode: () -> Unit,
    onSelectSong: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val rows = remember(songs, sortMode) {
        SongCatalogSorter.buildRows(songs, sortMode)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ListBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Header: Close (X), "Pistas", and top-right single-tap 3-mode carousel sort button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ListHeaderBg)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(ListBg)
                    .border(1.dp, ListBorder)
                    .semantics { contentDescription = "Cerrar lista de pistas" }
                    .clickable(role = Role.Button, onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "X",
                    color = ListText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = "Pistas (${songs.size})",
                color = ListText,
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
                    .background(ListBg)
                    .border(1.dp, AccentOrange)
                    .semantics { contentDescription = "Cambiar orden de pistas" }
                    .clickable(role = Role.Button, onClick = onCycleSortMode)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = sortMode.label,
                    color = AccentOrange,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(ListBorder)
        )

        if (rows.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.TopStart
            ) {
                Text(
                    text = "No hay canciones guardadas.",
                    color = ListMuted,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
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
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ArtistBandBg)
                            ) {
                                Text(
                                    text = row.title,
                                    color = ListText,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(ListBorder)
                                )
                            }
                        }

                        is TrackListRow.AlbumHeader -> {
                            Text(
                                text = row.title,
                                color = AccentOrange,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(AlbumBandBg)
                                    .padding(start = 24.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)
                            )
                        }

                        is TrackListRow.SongItem -> {
                            val song = row.song
                            val isSelected = song.id == currentSongId
                            val indent = when (sortMode) {
                                TrackSortMode.ARTIST_ALBUM_ALPHA -> 32.dp
                                TrackSortMode.ARTIST_ALPHA -> 24.dp
                                TrackSortMode.ALPHABETICAL -> 16.dp
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isSelected) ActiveRowBg else ListBg)
                                    .clickable(role = Role.Button) { onSelectSong(song.id) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = indent,
                                            end = 16.dp,
                                            top = 13.dp,
                                            bottom = 13.dp
                                        ),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.name,
                                            color = ListText,
                                            fontSize = 16.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (sortMode == TrackSortMode.ALPHABETICAL && song.artist.isNotBlank()) {
                                            Text(
                                                text = if (song.album.isNotBlank()) {
                                                    "${song.artist} · ${song.album}"
                                                } else {
                                                    song.artist
                                                },
                                                color = ListMuted,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Text(
                                        text = "${song.rhythm} · ${song.bpm}",
                                        color = if (isSelected) AccentOrange else ListMuted,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(Color(0xFF1F1F1F))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
