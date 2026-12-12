package com.boardpm.app.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import java.io.File

internal object BoardPmColors {
    val Bg = Color(0xFF0E0E0E)
    val Panel = Color(0xFF141414)
    val Band = Color(0xFF1B1B1B)
    val DrawerBg = Color(0xFF121212)
    val ActiveRow = Color(0xFF232323)
    val Border = Color(0xFF333333)
    val SubtleDivider = Color(0xFF1F1F1F)
    val StaffLine = Color(0xFF5A5A5A)
    val TextPrimary = Color(0xFFF2F2F2)
    val TextSecondary = Color(0xFF9E9E9E)
    val TextDisabled = Color(0xFF4A4A4A)
    val AccentOrange = Color(0xFFE67E22)
    val HarmonicBlue = Color(0xFF64B5F6)
    val DangerRed = Color(0xFFFF5252)
    val ErrorBg = Color(0xFF1E1212)
    val Scrim = Color(0xA6000000)
    val BeatOff = Color(0xFF1E1E1E)
}

@Composable
internal fun HorizontalLine(color: Color = BoardPmColors.Border) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(color)
    )
}

@Composable
internal fun VerticalLine(color: Color = BoardPmColors.Border) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(1.dp)
            .background(color)
    )
}

@Composable
internal fun HeaderSquareButton(
    label: String,
    description: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .background(BoardPmColors.Bg)
            .border(1.dp, BoardPmColors.Border)
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = BoardPmColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
internal fun FlatBarButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    danger: Boolean = false
) {
    val borderColor = when {
        danger -> BoardPmColors.DangerRed
        highlighted -> BoardPmColors.AccentOrange
        else -> BoardPmColors.Border
    }
    val textColor = when {
        danger -> BoardPmColors.DangerRed
        highlighted -> BoardPmColors.AccentOrange
        else -> BoardPmColors.TextPrimary
    }
    Box(
        modifier = modifier
            .background(if (highlighted) Color(0xFF1F1610) else BoardPmColors.Bg)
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

internal fun decodeSampledFileBitmap(file: File, reqMaxSidePx: Int): Bitmap? {
    if (!file.isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var inSampleSize = 1
    while (bounds.outWidth / inSampleSize > reqMaxSidePx * 2 &&
        bounds.outHeight / inSampleSize > reqMaxSidePx * 2
    ) {
        inSampleSize *= 2
    }
    val options = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
    return BitmapFactory.decodeFile(file.absolutePath, options)
}
