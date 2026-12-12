package com.boardpm.app.ui

import android.media.MediaPlayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardpm.app.tnb.model.TnbBlock
import com.boardpm.app.tnb.model.TnbDocument
import java.io.File

@Composable
fun TnbNotebookView(
    document: TnbDocument,
    songDirectory: File,
    modifier: Modifier = Modifier
) {
    var activeAudioPath by remember { mutableStateOf<String?>(null) }
    var audioError by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(songDirectory.absolutePath) {
        onDispose {
            val player = mediaPlayer
            if (player != null) {
                runCatching { if (player.isPlaying) player.stop() }
                runCatching { player.release() }
                mediaPlayer = null
            }
        }
    }

    fun toggleAudio(relativePath: String) {
        val file = resolveSafeSongAsset(songDirectory, relativePath)
        if (file == null || !file.isFile) {
            audioError = "No se encontró el audio: $relativePath"
            return
        }
        audioError = null
        val player = mediaPlayer ?: MediaPlayer().also { mediaPlayer = it }
        if (activeAudioPath == relativePath) {
            runCatching {
                if (player.isPlaying) player.stop()
                player.reset()
            }
            activeAudioPath = null
        } else {
            runCatching {
                if (player.isPlaying) player.stop()
                player.reset()
                player.setDataSource(file.absolutePath)
                player.setOnCompletionListener { activeAudioPath = null }
                player.prepare()
                player.start()
                activeAudioPath = relativePath
            }.onFailure { err ->
                activeAudioPath = null
                audioError = "Error reproduciendo audio: ${err.message ?: "formato inválido"}"
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(
            items = document.blocks,
            key = { index, _ -> "tnb_block_$index" }
        ) { _, block ->
            when (block) {
                is TnbBlock.TextBlock -> FormattedTextBlockView(block.text)
                is TnbBlock.TabsBlock -> TabsBlockView(block)
                is TnbBlock.PartBlock -> PartBlockView(block)
                is TnbBlock.ImageBlock -> ImageBlockView(songDirectory, block)
                is TnbBlock.AudioBlock -> AudioBlockView(
                    block = block,
                    isPlaying = activeAudioPath == block.relativePath,
                    errorText = if (audioError?.contains(block.relativePath) == true) audioError else null,
                    onToggle = { toggleAudio(block.relativePath) }
                )
                is TnbBlock.ErrorBlock -> ErrorBlockView(block)
            }
        }
    }
}

@Composable
private fun FormattedTextBlockView(rawText: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        rawText.split('\n').forEach { line ->
            val trimmed = line.trimStart()
            when {
                trimmed.startsWith("## ") -> Text(
                    text = parseInlineFormatting(trimmed.removePrefix("## ")),
                    color = BoardPmColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                trimmed.startsWith("# ") -> Text(
                    text = parseInlineFormatting(trimmed.removePrefix("# ")),
                    color = BoardPmColors.AccentOrange,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                else -> Text(
                    text = parseInlineFormatting(line),
                    color = BoardPmColors.TextPrimary,
                    fontSize = 15.sp,
                    lineHeight = 22.sp
                )
            }
        }
    }
}

private fun parseInlineFormatting(line: String): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        while (i < line.length) {
            if (line.startsWith("**", i)) {
                val end = line.indexOf("**", i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    append(line.substring(i + 2, end))
                    pop()
                    i = end + 2
                    continue
                }
            }
            if (line[i] == '*') {
                val end = line.indexOf('*', i + 1)
                if (end > i + 1) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(line.substring(i + 1, end))
                    pop()
                    i = end + 1
                    continue
                }
            }
            append(line[i])
            i++
        }
    }
}

@Composable
private fun ImageBlockView(songDirectory: File, block: TnbBlock.ImageBlock) {
    val imageFile = remember(songDirectory.absolutePath, block.relativePath) {
        resolveSafeSongAsset(songDirectory, block.relativePath)
    }
    val bitmap = remember(imageFile?.absolutePath, imageFile?.lastModified()) {
        imageFile?.let { decodeSampledFileBitmap(it, reqMaxSidePx = 1024) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BoardPmColors.Panel)
            .border(1.dp, BoardPmColors.Border)
            .padding(12.dp)
    ) {
        NotebookBlockHeader(title = "\$${block.variableName}", meta = block.relativePath)
        Spacer(modifier = Modifier.height(8.dp))
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = block.variableName,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Text(text = "Imagen no encontrada: ${block.relativePath}", color = BoardPmColors.DangerRed, fontSize = 13.sp)
        }
    }
}

@Composable
private fun AudioBlockView(
    block: TnbBlock.AudioBlock,
    isPlaying: Boolean,
    errorText: String?,
    onToggle: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BoardPmColors.Panel)
            .border(1.dp, BoardPmColors.Border)
            .padding(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .background(if (isPlaying) Color(0xFF1F1610) else BoardPmColors.Bg)
                    .border(1.dp, if (isPlaying) BoardPmColors.AccentOrange else BoardPmColors.Border)
                    .clickable(role = Role.Button, onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isPlaying) "STOP" else "PLAY",
                    color = if (isPlaying) BoardPmColors.AccentOrange else BoardPmColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "\$${block.variableName}",
                    color = BoardPmColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = block.relativePath,
                    color = BoardPmColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (errorText != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = errorText, color = BoardPmColors.DangerRed, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ErrorBlockView(block: TnbBlock.ErrorBlock) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BoardPmColors.ErrorBg)
            .border(1.dp, BoardPmColors.DangerRed)
            .padding(12.dp)
    ) {
        Text(
            text = "Error línea ${block.line}: ${block.message}",
            color = BoardPmColors.DangerRed,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        if (block.rawSource.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = block.rawSource,
                color = BoardPmColors.TextSecondary,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
internal fun NotebookBlockHeader(title: String, meta: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            color = BoardPmColors.AccentOrange,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(text = meta, color = BoardPmColors.TextSecondary, fontSize = 12.sp, maxLines = 1)
    }
}

private fun resolveSafeSongAsset(songDir: File, relativePath: String): File? {
    val cleanRel = relativePath.trim().trimStart('/', '\\')
    if (cleanRel.isEmpty()) return null
    val baseCanonical = runCatching { songDir.canonicalFile }.getOrNull() ?: return null
    val candidate = runCatching { File(baseCanonical, cleanRel).canonicalFile }.getOrNull() ?: return null
    return if (candidate.path.startsWith(baseCanonical.path + File.separator)) candidate else null
}
