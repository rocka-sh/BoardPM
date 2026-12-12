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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardpm.app.model.Setlist
import com.boardpm.app.model.Song

private val SetlistBg = Color(0xFF0E0E0E)
private val SetlistPanel = Color(0xFF141414)
private val SetlistBand = Color(0xFF1B1B1B)
private val SetlistBorder = Color(0xFF333333)
private val SetlistText = Color(0xFFF2F2F2)
private val SetlistMuted = Color(0xFF9E9E9E)
private val SetlistAccent = Color(0xFFE67E22)
private val SetlistDanger = Color(0xFFFF5252)

enum class SetlistListMode {
    VIEW,
    PLAY
}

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
            .background(SetlistBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SetlistPanel)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (initialSetlist == null) "Crear setlist" else "Editar setlist",
                color = SetlistText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            SquareHeaderButton(
                label = "X",
                description = "Cerrar editor de setlist",
                onClick = onDismiss
            )
        }

        DividerLine()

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
                placeholder = { Text(text = "Ej: Show Viernes", color = SetlistMuted, fontSize = 14.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = SetlistText,
                    unfocusedTextColor = SetlistText,
                    focusedContainerColor = SetlistPanel,
                    unfocusedContainerColor = SetlistPanel,
                    focusedBorderColor = SetlistText,
                    unfocusedBorderColor = SetlistBorder,
                    focusedLabelColor = SetlistText,
                    unfocusedLabelColor = SetlistMuted,
                    cursorColor = SetlistText
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorMessage.orEmpty(),
                    color = SetlistDanger,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                item(key = "header_selected") {
                    Text(
                        text = "Orden de reproducción (${selectedIds.size})",
                        color = SetlistAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }

                if (selectedIds.isEmpty()) {
                    item(key = "empty_selected") {
                        Text(
                            text = "Toca + abajo para agregar pistas en el orden que las vas a tocar.",
                            color = SetlistMuted,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SetlistPanel)
                                .border(1.dp, SetlistBorder)
                                .padding(12.dp)
                        )
                    }
                } else {
                    itemsIndexed(
                        items = selectedIds,
                        key = { index, id -> "sel_${index}_$id" }
                    ) { index, songId ->
                        val song = songsById[songId]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SetlistPanel)
                                .border(1.dp, SetlistBorder)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${index + 1}.",
                                color = SetlistAccent,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(28.dp)
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song?.name ?: songId,
                                    color = SetlistText,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (song != null && song.artist.isNotBlank()) {
                                    Text(
                                        text = "${song.artist} · ${song.rhythm} · ${song.bpm}",
                                        color = SetlistMuted,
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
                                    selectedIds = selectedIds.toMutableList().apply {
                                        val moved = removeAt(index)
                                        add(index - 1, moved)
                                    }
                                }
                            )

                            Spacer(modifier = Modifier.width(6.dp))

                            SmallReorderButton(
                                label = "▼",
                                enabled = index < selectedIds.lastIndex,
                                onClick = {
                                    selectedIds = selectedIds.toMutableList().apply {
                                        val moved = removeAt(index)
                                        add(index + 1, moved)
                                    }
                                }
                            )

                            Spacer(modifier = Modifier.width(6.dp))

                            SmallReorderButton(
                                label = "X",
                                textColor = SetlistDanger,
                                enabled = true,
                                onClick = {
                                    selectedIds = selectedIds.toMutableList().apply {
                                        removeAt(index)
                                    }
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
                        color = SetlistText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }

                if (allSongs.isEmpty()) {
                    item(key = "empty_catalog") {
                        Text(
                            text = "No hay pistas guardadas. Crea canciones primero.",
                            color = SetlistMuted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                } else {
                    items(
                        items = allSongs.sortedBy { it.name.lowercase() },
                        key = { "cat_${it.id}" }
                    ) { song ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SetlistBg)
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
                                    color = SetlistText,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sub = listOf(song.artist, "${song.rhythm} · ${song.bpm} BPM")
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                Text(
                                    text = sub,
                                    color = SetlistMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .background(SetlistPanel)
                                    .border(1.dp, SetlistAccent),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+",
                                    color = SetlistAccent,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }

        DividerLine()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SetlistPanel)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SetlistBarButton(
                label = "Cancelar",
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )

            SetlistBarButton(
                label = "Guardar",
                highlighted = true,
                onClick = {
                    val trimmed = name.trim()
                    when {
                        trimmed.isBlank() -> {
                            errorMessage = "Escribe un nombre para el setlist."
                        }
                        selectedIds.isEmpty() -> {
                            errorMessage = "Agrega al menos una pista al setlist."
                        }
                        else -> {
                            val res = onSave(trimmed, selectedIds)
                            if (res.isSuccess) {
                                onDismiss()
                            } else {
                                errorMessage = res.exceptionOrNull()?.message
                                    ?: "No se pudo guardar el setlist."
                            }
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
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
            .background(SetlistBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SetlistPanel)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SquareHeaderButton(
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
                color = SetlistText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        DividerLine()

        if (actionError != null) {
            Text(
                text = actionError.orEmpty(),
                color = SetlistDanger,
                fontSize = 13.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SetlistPanel)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        if (inspectedSetlist != null) {
            // Detail view of a single setlist (ordered tracks + Play / Edit / Delete)
            val resolvedSongs = remember(inspectedSetlist, allSongs) {
                inspectedSetlist.resolveSongs(allSongs)
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (resolvedSongs.isEmpty()) {
                    item(key = "no_tracks_in_setlist") {
                        Text(
                            text = "Este setlist no tiene pistas disponibles.",
                            color = SetlistMuted,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    itemsIndexed(
                        items = resolvedSongs,
                        key = { idx, song -> "detail_${idx}_${song.id}" }
                    ) { idx, song ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SetlistBg)
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${idx + 1}.",
                                color = SetlistAccent,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(30.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.name,
                                    color = SetlistText,
                                    fontSize = 16.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (song.artist.isNotBlank()) {
                                    Text(
                                        text = song.artist,
                                        color = SetlistMuted,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = "${song.rhythm} · ${song.bpm}",
                                color = SetlistMuted,
                                fontSize = 13.sp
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

            DividerLine()

            if (!confirmingDelete) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SetlistPanel)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SetlistBarButton(
                        label = "Reproducir",
                        highlighted = true,
                        onClick = {
                            val res = onStartSetlist(inspectedSetlist.id)
                            if (res.isFailure) {
                                actionError = res.exceptionOrNull()?.message
                                    ?: "No se pudo iniciar el setlist."
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )

                    SetlistBarButton(
                        label = "Editar",
                        onClick = { onEditSetlist(inspectedSetlist) },
                        modifier = Modifier.weight(1f)
                    )

                    SetlistBarButton(
                        label = "Borrar",
                        danger = true,
                        onClick = { confirmingDelete = true },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SetlistPanel)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "¿Seguro que quieres borrar \"${inspectedSetlist.name}\"?",
                        color = SetlistMuted,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SetlistBarButton(
                            label = "Cancelar",
                            onClick = { confirmingDelete = false },
                            modifier = Modifier.weight(1f)
                        )
                        SetlistBarButton(
                            label = "Borrar",
                            danger = true,
                            onClick = {
                                val res = onDeleteSetlist(inspectedSetlist.id)
                                if (res.isSuccess) {
                                    inspectedSetlistId = null
                                    confirmingDelete = false
                                    actionError = null
                                } else {
                                    actionError = res.exceptionOrNull()?.message
                                        ?: "No se pudo borrar."
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        } else if (setlists.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.TopStart
            ) {
                Text(
                    text = "No hay setlists creados. Usa \"Crear setlist\" en el menú.",
                    color = SetlistMuted,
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
                    items = setlists,
                    key = { it.id }
                ) { setlist ->
                    val resolvedCount = remember(setlist, allSongs) {
                        setlist.resolveSongs(allSongs).size
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SetlistBg)
                            .clickable(role = Role.Button) {
                                actionError = null
                                if (mode == SetlistListMode.PLAY) {
                                    val res = onStartSetlist(setlist.id)
                                    if (res.isFailure) {
                                        actionError = res.exceptionOrNull()?.message
                                            ?: "No se pudo reproducir el setlist."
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
                                color = SetlistText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$resolvedCount pista${if (resolvedCount == 1) "" else "s"}",
                                color = SetlistMuted,
                                fontSize = 13.sp
                            )
                        }

                        Text(
                            text = if (mode == SetlistListMode.PLAY) "REPRODUCIR" else "VER >",
                            color = if (mode == SetlistListMode.PLAY) SetlistAccent else SetlistMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(SetlistBand)
                    )
                }
            }
        }
    }
}

@Composable
private fun SquareHeaderButton(
    label: String,
    description: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .background(SetlistBg)
            .border(1.dp, SetlistBorder)
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = SetlistText,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SmallReorderButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    textColor: Color = SetlistText
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .background(SetlistBg)
            .border(1.dp, if (enabled) SetlistBorder else Color(0xFF222222))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (enabled) textColor else Color(0xFF4A4A4A),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SetlistBarButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    danger: Boolean = false
) {
    val borderColor = when {
        danger -> SetlistDanger
        highlighted -> SetlistAccent
        else -> SetlistBorder
    }
    val textColor = when {
        danger -> SetlistDanger
        highlighted -> SetlistAccent
        else -> SetlistText
    }
    Box(
        modifier = modifier
            .background(if (highlighted) Color(0xFF1F1610) else SetlistBg)
            .border(1.dp, borderColor)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun DividerLine() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(SetlistBorder)
    )
}
