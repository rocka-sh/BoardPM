package com.boardpm.app.ui.metronome

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardpm.app.ui.theme.BoardPmColors
import com.boardpm.app.ui.theme.HorizontalLine
import com.boardpm.app.ui.theme.VerticalLine

@Composable
internal fun BottomControlsSection(
    isPlaying: Boolean,
    enabled: Boolean,
    canPrev: Boolean,
    canNext: Boolean,
    onTogglePlay: () -> Unit,
    onPrevSong: () -> Unit,
    onNextSong: () -> Unit,
    onIncreaseBpm: () -> Unit,
    onDecreaseBpm: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(BoardPmColors.Panel)
                .border(1.dp, BoardPmColors.Border)
        ) {
            FlatControlCell(
                label = "+",
                description = "Subir BPM",
                fontSize = 26,
                enabled = enabled,
                onClick = onIncreaseBpm,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            VerticalLine()
            FlatControlCell(
                label = "-",
                description = "Bajar BPM",
                fontSize = 26,
                enabled = enabled,
                onClick = onDecreaseBpm,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(BoardPmColors.Panel)
                .border(1.dp, BoardPmColors.Border)
        ) {
            FlatControlCell(
                label = if (isPlaying) "STOP" else "PLAY",
                description = if (isPlaying) "Detener metrónomo" else "Iniciar metrónomo",
                fontSize = 32,
                backgroundColor = if (isPlaying) BoardPmColors.ActiveRow else BoardPmColors.Panel,
                enabled = enabled,
                onClick = onTogglePlay,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            VerticalLine()
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                FlatControlCell(
                    label = "▲",
                    description = "Canción anterior",
                    fontSize = 24,
                    enabled = canPrev,
                    onClick = onPrevSong,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                HorizontalLine()
                FlatControlCell(
                    label = "▼",
                    description = "Siguiente canción",
                    fontSize = 24,
                    enabled = canNext,
                    onClick = onNextSong,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun FlatControlCell(
    label: String,
    description: String,
    fontSize: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = BoardPmColors.Panel,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .background(backgroundColor)
            .semantics { contentDescription = description }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (enabled) BoardPmColors.TextPrimary else BoardPmColors.TextSecondary,
            fontSize = fontSize.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
