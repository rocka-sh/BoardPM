package com.boardpm.app.ui.songs

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardpm.app.data.SongSearchResult
import com.boardpm.app.ui.theme.BoardPmColors
import com.boardpm.app.ui.theme.HorizontalLine

@Composable
internal fun SearchMagnifierButton(
    isSearching: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .background(BoardPmColors.Panel)
            .border(1.dp, if (isSearching) BoardPmColors.AccentOrange else BoardPmColors.Border)
            .semantics { contentDescription = "Buscar canción en Deezer" }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val iconColor = if (isSearching) BoardPmColors.AccentOrange else BoardPmColors.TextPrimary
        Canvas(modifier = Modifier.size(22.dp)) {
            val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            val radius = size.minDimension * 0.34f
            val center = Offset(size.width * 0.42f, size.height * 0.42f)
            drawCircle(color = iconColor, radius = radius, center = center, style = stroke)
            drawLine(
                color = iconColor,
                start = Offset(center.x + radius * 0.72f, center.y + radius * 0.72f),
                end = Offset(size.width * 0.90f, size.height * 0.90f),
                strokeWidth = 2.4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
internal fun DeezerResultsList(
    results: List<SongSearchResult>,
    enabled: Boolean,
    onSelect: (SongSearchResult) -> Unit
) {
    Spacer(modifier = Modifier.height(8.dp))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BoardPmColors.Panel)
            .border(1.dp, BoardPmColors.Border)
    ) {
        results.forEachIndexed { index, item ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = enabled, role = Role.Button) { onSelect(item) }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = item.title,
                    color = BoardPmColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = listOf(item.artist, item.album).filter { it.isNotBlank() }.joinToString(" · ")
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        color = BoardPmColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (index < results.lastIndex) {
                HorizontalLine()
            }
        }
    }
}
