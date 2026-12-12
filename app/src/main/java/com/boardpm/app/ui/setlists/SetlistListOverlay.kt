package com.boardpm.app.ui.setlists

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardpm.app.model.Setlist
import com.boardpm.app.model.Song
import com.boardpm.app.ui.theme.BoardPmColors
import com.boardpm.app.ui.theme.HeaderSquareButton
import com.boardpm.app.ui.theme.HorizontalLine

enum class SetlistListMode {
    VIEW,
    PLAY
}

@Composable
fun SetlistListOverlay(
    mode: SetlistListMode,
    setlists: List<Setlist>,
    allSongs: List<Song>,
    onStartSetlist: (String) -> Result<Unit>,
    onEditSetlist: (Setlist) -> Unit,
    onDeleteSetlist: (String) -> Result<Unit>,
    onClose: () -> Unit
) {
    var inspectedSetlistId by remember { mutableStateOf<String?>(null) }
    var confirmingDelete by remember(inspectedSetlistId) { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<String?>(null) }

    val inspectedSetlist = remember(setlists, inspectedSetlistId) {
        inspectedSetlistId?.let { id -> setlists.firstOrNull { it.id == id } }
    }

    BackHandler {
        if (inspectedSetlist != null) {
            inspectedSetlistId = null
            confirmingDelete = false
            actionError = null
        } else {
            onClose()
        }
    }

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
            HeaderSquareButton(
                label = if (inspectedSetlist != null) "←" else "X",
                description = if (inspectedSetlist != null) "Volver a setlists" else "Cerrar setlists",
                onClick = {
                    if (inspectedSetlist != null) {
                        inspectedSetlistId = null
                        confirmingDelete = false
                        actionError = null
                    } else {
                        onClose()
                    }
                }
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = when {
                    inspectedSetlist != null -> inspectedSetlist.name
                    mode == SetlistListMode.PLAY -> "Reproducir setlist"
                    else -> "Setlists (${setlists.size})"
                },
                color = BoardPmColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        HorizontalLine()

        if (actionError != null) {
            Text(
                text = actionError.orEmpty(),
                color = BoardPmColors.DangerRed,
                fontSize = 13.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BoardPmColors.Panel)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        if (inspectedSetlist != null) {
            SetlistDetailContent(
                setlist = inspectedSetlist,
                allSongs = allSongs,
                confirmingDelete = confirmingDelete,
                onRequestDelete = { confirmingDelete = true },
                onCancelDelete = { confirmingDelete = false },
                onPlay = {
                    val res = onStartSetlist(inspectedSetlist.id)
                    if (res.isFailure) {
                        actionError = res.exceptionOrNull()?.message ?: "No se pudo iniciar el setlist."
                    }
                },
                onEdit = { onEditSetlist(inspectedSetlist) },
                onConfirmDelete = {
                    val res = onDeleteSetlist(inspectedSetlist.id)
                    if (res.isSuccess) {
                        inspectedSetlistId = null
                        confirmingDelete = false
                        actionError = null
                    } else {
                        actionError = res.exceptionOrNull()?.message ?: "No se pudo borrar."
                    }
                },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        } else if (setlists.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp),
                contentAlignment = Alignment.TopStart
            ) {
                Text(
                    text = "No hay setlists creados. Usa \"Crear setlist\" en el menú.",
                    color = BoardPmColors.TextSecondary,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                items(items = setlists, key = { it.id }) { setlist ->
                    val resolvedCount = remember(setlist, allSongs) { setlist.resolveSongs(allSongs).size }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BoardPmColors.Bg)
                            .clickable(role = Role.Button) {
                                actionError = null
                                if (mode == SetlistListMode.PLAY) {
                                    val res = onStartSetlist(setlist.id)
                                    if (res.isFailure) {
                                        actionError = res.exceptionOrNull()?.message ?: "No se pudo reproducir el setlist."
                                    }
                                } else {
                                    inspectedSetlistId = setlist.id
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = setlist.name,
                                color = BoardPmColors.TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$resolvedCount pista${if (resolvedCount == 1) "" else "s"}",
                                color = BoardPmColors.TextSecondary,
                                fontSize = 13.sp
                            )
                        }
                        Text(
                            text = if (mode == SetlistListMode.PLAY) "REPRODUCIR" else "VER >",
                            color = if (mode == SetlistListMode.PLAY) BoardPmColors.AccentOrange else BoardPmColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    HorizontalLine(color = BoardPmColors.Band)
                }
            }
        }
    }
}
