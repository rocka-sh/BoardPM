package com.boardpm.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardpm.app.model.Setlist
import com.boardpm.app.model.Song

@Composable
fun SetlistEditorOverlay(
    allSongs: List<Song>,
    initialSetlist: Setlist? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, songIds: List<String>) -> Result<Setlist>
) {
    BackHandler(onBack = onDismiss)

    var name by remember(initialSetlist?.id) { mutableStateOf(initialSetlist?.name.orEmpty()) }
    var selectedIds by remember(initialSetlist?.id) {
        val validIds = allSongs.map { it.id }.toSet()
        mutableStateOf(initialSetlist?.songIds?.filter { it in validIds }.orEmpty())
    }
    var errorMessage by remember(initialSetlist?.id) { mutableStateOf<String?>(null) }

    val songsById = remember(allSongs) { allSongs.associateBy { it.id } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BoardPmColors.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BoardPmColors.Panel)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (initialSetlist == null) "Crear setlist" else "Editar setlist",
                color = BoardPmColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            HeaderSquareButton(label = "X", description = "Cerrar editor de setlist", onClick = onDismiss)
        }

        HorizontalLine()

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorMessage = null
                },
                label = { Text(text = "Nombre del setlist *", fontSize = 12.sp) },
                placeholder = { Text(text = "Ej: Show Viernes", color = BoardPmColors.TextSecondary, fontSize = 14.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = BoardPmColors.TextPrimary,
                    unfocusedTextColor = BoardPmColors.TextPrimary,
                    focusedContainerColor = BoardPmColors.Panel,
                    unfocusedContainerColor = BoardPmColors.Panel,
                    focusedBorderColor = BoardPmColors.TextPrimary,
                    unfocusedBorderColor = BoardPmColors.Border,
                    focusedLabelColor = BoardPmColors.TextPrimary,
                    unfocusedLabelColor = BoardPmColors.TextSecondary,
                    cursorColor = BoardPmColors.TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = errorMessage.orEmpty(), color = BoardPmColors.DangerRed, fontSize = 13.sp)
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                item(key = "header_selected") {
                    Text(
                        text = "Orden de reproducción (${selectedIds.size})",
                        color = BoardPmColors.AccentOrange,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }

                if (selectedIds.isEmpty()) {
                    item(key = "empty_selected") {
                        Text(
                            text = "Toca + abajo para agregar pistas en el orden que las vas a tocar.",
                            color = BoardPmColors.TextSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BoardPmColors.Panel)
                                .border(1.dp, BoardPmColors.Border)
                                .padding(12.dp)
                        )
                    }
                } else {
                    itemsIndexed(items = selectedIds, key = { index, id -> "sel_${index}_$id" }) { index, songId ->
                        val song = songsById[songId]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BoardPmColors.Panel)
                                .border(1.dp, BoardPmColors.Border)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${index + 1}.",
                                color = BoardPmColors.AccentOrange,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song?.name ?: songId,
                                    color = BoardPmColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (song != null && song.artist.isNotBlank()) {
                                    Text(
                                        text = "${song.artist} · ${song.rhythm} · ${song.bpm}",
                                        color = BoardPmColors.TextSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            SmallReorderButton(
                                label = "▲",
                                enabled = index > 0,
                                onClick = {
                                    selectedIds = selectedIds.toMutableList().apply { add(index - 1, removeAt(index)) }
                                }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            SmallReorderButton(
                                label = "▼",
                                enabled = index < selectedIds.lastIndex,
                                onClick = {
                                    selectedIds = selectedIds.toMutableList().apply { add(index + 1, removeAt(index)) }
                                }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            SmallReorderButton(
                                label = "X",
                                textColor = BoardPmColors.DangerRed,
                                enabled = true,
                                onClick = {
                                    selectedIds = selectedIds.toMutableList().apply { removeAt(index) }
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }

                item(key = "header_catalog") {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Todas las pistas (${allSongs.size})",
                        color = BoardPmColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }

                if (allSongs.isEmpty()) {
                    item(key = "empty_catalog") {
                        Text(
                            text = "No hay pistas guardadas. Crea canciones primero.",
                            color = BoardPmColors.TextSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                } else {
                    items(items = allSongs.sortedBy { it.name.lowercase() }, key = { "cat_${it.id}" }) { song ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BoardPmColors.Bg)
                                .border(1.dp, Color(0xFF242424))
                                .clickable(role = Role.Button) {
                                    selectedIds = selectedIds + song.id
                                    errorMessage = null
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.name,
                                    color = BoardPmColors.TextPrimary,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sub = listOf(song.artist, "${song.rhythm} · ${song.bpm} BPM")
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                Text(
                                    text = sub,
                                    color = BoardPmColors.TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .background(BoardPmColors.Panel)
                                    .border(1.dp, BoardPmColors.AccentOrange),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = "+", color = BoardPmColors.AccentOrange, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }

        HorizontalLine()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BoardPmColors.Panel)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FlatBarButton(label = "Cancelar", onClick = onDismiss, modifier = Modifier.weight(1f))
            FlatBarButton(
                label = "Guardar",
                highlighted = true,
                onClick = {
                    val trimmed = name.trim()
                    when {
                        trimmed.isBlank() -> errorMessage = "Escribe un nombre para el setlist."
                        selectedIds.isEmpty() -> errorMessage = "Agrega al menos una pista al setlist."
                        else -> {
                            val res = onSave(trimmed, selectedIds)
                            if (res.isSuccess) onDismiss()
                            else errorMessage = res.exceptionOrNull()?.message ?: "No se pudo guardar el setlist."
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SmallReorderButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    textColor: Color = BoardPmColors.TextPrimary
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .background(BoardPmColors.Bg)
            .border(1.dp, if (enabled) BoardPmColors.Border else Color(0xFF222222))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (enabled) textColor else BoardPmColors.TextDisabled,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
