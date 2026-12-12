package com.boardpm.app.ui.notebook

import android.media.MediaPlayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardpm.app.tnb.model.TnbBlock
import com.boardpm.app.ui.theme.BoardPmColors
import java.io.File

internal class TnbAudioPlayerState(private val songDirectory: File) {
    var activeAudioPath by mutableStateOf<String?>(null)
        private set
    var audioError by mutableStateOf<String?>(null)
        private set
    private var mediaPlayer: MediaPlayer? = null

    fun toggle(relativePath: String) {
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

    fun release() {
        val player = mediaPlayer ?: return
        runCatching { if (player.isPlaying) player.stop() }
        runCatching { player.release() }
        mediaPlayer = null
    }
}

@Composable
internal fun AudioBlockView(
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

internal fun resolveSafeSongAsset(songDir: File, relativePath: String): File? {
    val cleanRel = relativePath.trim().trimStart('/', '\\')
    if (cleanRel.isEmpty()) return null
    val baseCanonical = runCatching { songDir.canonicalFile }.getOrNull() ?: return null
    val candidate = runCatching { File(baseCanonical, cleanRel).canonicalFile }.getOrNull() ?: return null
    return if (candidate.path.startsWith(baseCanonical.path + File.separator)) candidate else null
}
