package com.boardpm.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardpm.app.model.Song
import com.boardpm.app.tnb.parser.TnbInterpreter
import java.io.File

private val OverlayBg = Color(0xFF0E0E0E)
private val OverlayHeaderBg = Color(0xFF141414)
private val OverlayEditorBg = Color(0xFF121212)
private val OverlayBorder = Color(0xFF333333)
private val OverlayText = Color(0xFFF2F2F2)
private val OverlayMuted = Color(0xFF9E9E9E)
private val OverlayError = Color(0xFFFF5252)

@Composable
fun LineaViewerOverlay(
    song: Song,
    onSaveNotes: (String) -> Result<Unit>,
    onClose: () -> Unit
) {
    // Re-check song directory if notesFile was null so newly copied .tnb files work immediately.
    val tnbFile = remember(song.id, song.notesFile?.absolutePath) {
        song.notesFile?.takeIf { it.isFile } ?: findFirstTnbInDirectory(song.directory)
    }

    var savedContent by remember(song.id, tnbFile?.absolutePath, tnbFile?.lastModified()) {
        mutableStateOf(
            if (tnbFile != null) {
                runCatching { tnbFile.readText(Charsets.UTF_8) }.getOrNull()
            } else {
                null
            }
        )
    }
    var isEditing by remember(song.id) { mutableStateOf(false) }
    var draftText by remember(song.id) { mutableStateOf("") }
    var errorMessage by remember(song.id) { mutableStateOf<String?>(null) }

    val parsedDocument = remember(savedContent, song.instrument, song.stringCount, song.rhythm) {
        savedContent?.let { source ->
            TnbInterpreter.parse(
                source = source,
                songInstrument = song.instrument,
                songRhythm = song.rhythm,
                songStringCount = song.stringCount
            )
        }
    }

    BackHandler {
        if (isEditing) {
            isEditing = false
            errorMessage = null
        } else {
            onClose()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OverlayBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(OverlayHeaderBg)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${song.name}  •  ${song.rhythm} - ${song.bpm} BPM",
                    color = OverlayText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        isEditing -> "Editando ${tnbFile?.name ?: "linea.tnb"}"
                        tnbFile != null -> tnbFile.name
                        else -> "Sin archivo .tnb"
                    },
                    color = OverlayMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (isEditing) {
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .background(Color(0xFF232323))
                        .border(1.dp, OverlayText)
                        .semantics { contentDescription = "Guardar archivo Linea" }
                        .clickable(role = Role.Button) {
                            val result = onSaveNotes(draftText)
                            if (result.isSuccess) {
                                savedContent = draftText
                                isEditing = false
                                errorMessage = null
                            } else {
                                errorMessage = result.exceptionOrNull()?.message
                                    ?: "No se pudo guardar el archivo."
                            }
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Guardar",
                        color = OverlayText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(OverlayBg)
                        .border(1.dp, OverlayBorder)
                        .semantics { contentDescription = "Cancelar edición" }
                        .clickable(role = Role.Button) {
                            isEditing = false
                            errorMessage = null
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "X",
                        color = OverlayText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(OverlayBg)
                        .border(1.dp, OverlayBorder)
                        .semantics { contentDescription = "Editar notas Linea" }
                        .clickable(role = Role.Button) {
                            draftText = savedContent.orEmpty()
                            errorMessage = null
                            isEditing = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "✎",
                        color = OverlayText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(OverlayBg)
                        .border(1.dp, OverlayBorder)
                        .semantics { contentDescription = "Cerrar vista Linea" }
                        .clickable(role = Role.Button, onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "X",
                        color = OverlayText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(OverlayBorder)
        )

        if (errorMessage != null) {
            Text(
                text = errorMessage.orEmpty(),
                color = OverlayError,
                fontSize = 13.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(OverlayHeaderBg)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        if (isEditing) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(OverlayEditorBg)
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                if (draftText.isEmpty()) {
                    Text(
                        text = "Escribe aquí tu cuaderno .tnb...",
                        color = OverlayMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp
                    )
                }
                BasicTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    textStyle = TextStyle(
                        color = OverlayText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    ),
                    cursorBrush = SolidColor(OverlayText),
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else if (parsedDocument != null && parsedDocument.blocks.isNotEmpty()) {
            TnbNotebookView(
                document = parsedDocument,
                songDirectory = song.directory,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.TopStart
            ) {
                val emptyMessage = if (tnbFile != null && savedContent.isNullOrBlank()) {
                    "El archivo ${tnbFile.name} está vacío.\n\nToca el ícono ✎ arriba para agregar texto, tablaturas o partituras."
                } else {
                    "No se encontró ningún archivo .tnb en esta canción.\n\nToca el ícono ✎ arriba para crear linea.tnb ahora, o coloca un .tnb en:\n${song.directory.absolutePath}"
                }
                Text(
                    text = emptyMessage,
                    color = OverlayMuted,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

private fun findFirstTnbInDirectory(dir: File): File? {
    val files = dir.listFiles { file ->
        file.isFile && file.extension.equals("tnb", ignoreCase = true)
    }.orEmpty()
    if (files.isEmpty()) return null
    return files.firstOrNull { it.nameWithoutExtension.equals("linea", ignoreCase = true) }
        ?: files.sortedBy { it.name.lowercase() }.first()
}
