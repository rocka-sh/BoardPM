package com.boardpm.app.ui.notebook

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.boardpm.app.ui.theme.BoardPmColors
import com.boardpm.app.ui.theme.HeaderSquareButton
import com.boardpm.app.ui.theme.HorizontalLine
import java.io.File

@Composable
fun LineaViewerOverlay(
    song: Song,
    onSaveNotes: (String) -> Result<Unit>,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val tnbFile = remember(song.id, song.notesFile?.absolutePath) {
        song.notesFile?.takeIf { it.isFile && it.extension.equals("tnb", ignoreCase = true) }
            ?: findFirstTnbInDirectory(song.directory)
    }

    var savedContent by remember(song.id, tnbFile?.absolutePath) { mutableStateOf<String?>(null) }
    var draftText by remember(song.id) { mutableStateOf("") }
    var isEditing by remember(song.id) { mutableStateOf(false) }
    var errorMessage by remember(song.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(song.id, tnbFile?.absolutePath) {
        savedContent = if (tnbFile != null && tnbFile.isFile) {
            runCatching { tnbFile.readText(Charsets.UTF_8) }.getOrNull()
        } else {
            null
        }
    }

    val parsedDocument = remember(savedContent, song.instrument, song.rhythm, song.stringCount) {
        savedContent?.let { source ->
            TnbInterpreter.parse(
                source = source,
                songInstrument = song.instrument,
                songRhythm = song.rhythm,
                songStringCount = song.stringCount
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BoardPmColors.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        LineaOverlayHeader(
            songName = song.name,
            fileLabel = tnbFile?.name ?: "linea.tnb",
            isEditing = isEditing,
            onSave = {
                val result = onSaveNotes(draftText)
                if (result.isSuccess) {
                    savedContent = draftText
                    isEditing = false
                    errorMessage = null
                } else {
                    errorMessage = result.exceptionOrNull()?.message ?: "No se pudo guardar el archivo."
                }
            },
            onCancelEdit = {
                isEditing = false
                errorMessage = null
            },
            onStartEdit = {
                draftText = savedContent.orEmpty()
                errorMessage = null
                isEditing = true
            },
            onClose = onClose
        )

        HorizontalLine()

        if (errorMessage != null) {
            Text(
                text = errorMessage.orEmpty(),
                color = BoardPmColors.DangerRed,
                fontSize = 13.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BoardPmColors.Panel)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        when {
            isEditing -> TnbSourceEditor(
                draftText = draftText,
                onDraftChange = { draftText = it },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
            parsedDocument != null && parsedDocument.blocks.isNotEmpty() -> TnbNotebookView(
                document = parsedDocument,
                songDirectory = song.directory,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
            else -> EmptyTnbNotice(
                tnbFile = tnbFile,
                isBlankFile = savedContent.isNullOrBlank(),
                songDirPath = song.directory.absolutePath,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        }
    }
}

@Composable
private fun LineaOverlayHeader(
    songName: String,
    fileLabel: String,
    isEditing: Boolean,
    onSave: () -> Unit,
    onCancelEdit: () -> Unit,
    onStartEdit: () -> Unit,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BoardPmColors.Panel)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Linea - $songName",
                color = BoardPmColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isEditing) "Editando $fileLabel" else fileLabel,
                color = BoardPmColors.TextSecondary,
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
                    .background(BoardPmColors.Bg)
                    .border(1.dp, BoardPmColors.AccentOrange)
                    .semantics { contentDescription = "Guardar notas Linea" }
                    .clickable(role = Role.Button, onClick = onSave)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "Guardar", color = BoardPmColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(8.dp))
            HeaderSquareButton(label = "X", description = "Cancelar edición", onClick = onCancelEdit)
        } else {
            HeaderSquareButton(label = "✎", description = "Editar notas Linea", onClick = onStartEdit)
            Spacer(modifier = Modifier.width(8.dp))
            HeaderSquareButton(label = "X", description = "Cerrar vista Linea", onClick = onClose)
        }
    }
}

@Composable
private fun TnbSourceEditor(
    draftText: String,
    onDraftChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(BoardPmColors.DrawerBg)
            .verticalScroll(rememberScrollState())
            .horizontalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        if (draftText.isEmpty()) {
            Text(
                text = "Escribe aquí tu cuaderno .tnb...",
                color = BoardPmColors.TextSecondary,
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp
            )
        }
        BasicTextField(
            value = draftText,
            onValueChange = onDraftChange,
            textStyle = TextStyle(
                color = BoardPmColors.TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                lineHeight = 20.sp
            ),
            cursorBrush = SolidColor(BoardPmColors.TextPrimary),
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun EmptyTnbNotice(
    tnbFile: File?,
    isBlankFile: Boolean,
    songDirPath: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.padding(16.dp),
        contentAlignment = Alignment.TopStart
    ) {
        val emptyMessage = if (tnbFile != null && isBlankFile) {
            "El archivo ${tnbFile.name} está vacío.\n\nToca el ícono ✎ arriba para agregar texto, tablaturas o partituras."
        } else {
            "No se encontró ningún archivo .tnb en esta canción.\n\nToca el ícono ✎ arriba para crear linea.tnb ahora, o coloca un .tnb en:\n$songDirPath"
        }
        Text(
            text = emptyMessage,
            color = BoardPmColors.TextSecondary,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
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
