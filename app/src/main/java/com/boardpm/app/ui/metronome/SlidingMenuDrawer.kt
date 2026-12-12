package com.boardpm.app.ui.metronome

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardpm.app.ui.theme.BoardPmColors
import com.boardpm.app.ui.theme.HorizontalLine

@Composable
internal fun SlidingMenuDrawer(
    onClose: () -> Unit,
    onAddSongClick: () -> Unit,
    onCreateSetlistClick: () -> Unit,
    onViewSetlistsClick: () -> Unit,
    onPlaySetlistClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth(0.70f)
            .background(BoardPmColors.DrawerBg)
            .border(1.dp, BoardPmColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Menú",
                color = BoardPmColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .semantics { contentDescription = "Cerrar menú" }
                    .clickable(role = Role.Button, onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "X",
                    color = BoardPmColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        HorizontalLine()

        DrawerMenuItem(label = "Agregar canción", onClick = onAddSongClick)
        DrawerMenuItem(label = "Crear setlist", onClick = onCreateSetlistClick)
        DrawerMenuItem(label = "Ver setlist", onClick = onViewSetlistsClick)
        DrawerMenuItem(label = "Reproducir setlist", onClick = onPlaySetlistClick)
    }
}

@Composable
private fun DrawerMenuItem(
    label: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 18.dp)
    ) {
        Text(
            text = label,
            color = BoardPmColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium
        )
    }
    HorizontalLine()
}
