package com.boardpm.app.ui.songs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.boardpm.app.model.Song
import com.boardpm.app.ui.theme.BoardPmColors
import com.boardpm.app.ui.theme.FlatBarButton

@Composable
internal fun TrackOptionsDialog(
    song: Song,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onConfirmDelete: () -> Result<Unit>
) {
    var confirmingDelete by remember(song.id) { mutableStateOf(false) }
    var deleteError by remember(song.id) { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BoardPmColors.Bg)
                .border(1.dp, BoardPmColors.Border)
                .padding(16.dp)
        ) {
            Text(
                text = song.name,
                color = BoardPmColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (song.artist.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = song.artist,
                    color = BoardPmColors.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (!confirmingDelete) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BoardPmColors.Panel)
                        .border(1.dp, BoardPmColors.Border)
                        .clickable(role = Role.Button, onClick = onEdit)
                        .padding(vertical = 14.dp, horizontal = 14.dp)
                ) {
                    Text(
                        text = "Editar información",
                        color = BoardPmColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BoardPmColors.Panel)
                        .border(1.dp, BoardPmColors.DangerRed)
                        .clickable(role = Role.Button) { confirmingDelete = true }
                        .padding(vertical = 14.dp, horizontal = 14.dp)
                ) {
                    Text(
                        text = "Borrar",
                        color = BoardPmColors.DangerRed,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else {
                Text(
                    text = "¿Seguro que quieres borrar esta canción? Se eliminará su carpeta y archivos.",
                    color = BoardPmColors.TextSecondary,
                    fontSize = 14.sp
                )

                if (deleteError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = deleteError.orEmpty(), color = BoardPmColors.DangerRed, fontSize = 13.sp)
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlatBarButton(
                        label = "Cancelar",
                        onClick = {
                            confirmingDelete = false
                            deleteError = null
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FlatBarButton(
                        label = "Borrar",
                        danger = true,
                        onClick = {
                            val res = onConfirmDelete()
                            if (res.isFailure) {
                                deleteError = res.exceptionOrNull()?.message ?: "No se pudo borrar la canción."
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
