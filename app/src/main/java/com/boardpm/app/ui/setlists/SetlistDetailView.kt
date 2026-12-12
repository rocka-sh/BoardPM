package com.boardpm.app.ui.setlists

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardpm.app.model.Setlist
import com.boardpm.app.model.Song
import com.boardpm.app.ui.theme.BoardPmColors
import com.boardpm.app.ui.theme.FlatBarButton
import com.boardpm.app.ui.theme.HorizontalLine

@Composable
internal fun SetlistDetailContent(
    setlist: Setlist,
    allSongs: List<Song>,
    confirmingDelete: Boolean,
    onRequestDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
    onConfirmDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val resolvedSongs = remember(setlist, allSongs) { setlist.resolveSongs(allSongs) }

    Column(modifier = modifier) {
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (resolvedSongs.isEmpty()) {
                item(key = "no_tracks_in_setlist") {
                    Text(
                        text = "Este setlist no tiene pistas disponibles.",
                        color = BoardPmColors.TextSecondary,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                itemsIndexed(items = resolvedSongs, key = { idx, song -> "detail_${idx}_${song.id}" }) { idx, song ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BoardPmColors.Bg)
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${idx + 1}.",
                            color = BoardPmColors.AccentOrange,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(30.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.name,
                                color = BoardPmColors.TextPrimary,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (song.artist.isNotBlank()) {
                                Text(
                                    text = song.artist,
                                    color = BoardPmColors.TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(text = "${song.rhythm} · ${song.bpm}", color = BoardPmColors.TextSecondary, fontSize = 13.sp)
                    }
                    HorizontalLine(color = BoardPmColors.SubtleDivider)
                }
            }
        }

        HorizontalLine()

        if (!confirmingDelete) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BoardPmColors.Panel)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlatBarButton(label = "Reproducir", highlighted = true, onClick = onPlay, modifier = Modifier.weight(1f))
                FlatBarButton(label = "Editar", onClick = onEdit, modifier = Modifier.weight(1f))
                FlatBarButton(label = "Borrar", danger = true, onClick = onRequestDelete, modifier = Modifier.weight(1f))
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BoardPmColors.Panel)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(text = "¿Seguro que quieres borrar \"${setlist.name}\"?", color = BoardPmColors.TextSecondary, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlatBarButton(label = "Cancelar", onClick = onCancelDelete, modifier = Modifier.weight(1f))
                    FlatBarButton(label = "Borrar", danger = true, onClick = onConfirmDelete, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
