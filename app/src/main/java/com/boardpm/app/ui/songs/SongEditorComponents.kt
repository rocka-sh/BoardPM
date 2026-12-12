package com.boardpm.app.ui.songs

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.sp
import com.boardpm.app.ui.theme.BoardPmColors

@Composable
internal fun EditorField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(text = label, fontSize = 12.sp) },
        placeholder = { Text(text = placeholder, color = BoardPmColors.TextSecondary, fontSize = 14.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = BoardPmColors.TextPrimary,
            unfocusedTextColor = BoardPmColors.TextPrimary,
            focusedContainerColor = BoardPmColors.Panel,
            unfocusedContainerColor = BoardPmColors.Panel,
            focusedBorderColor = BoardPmColors.TextPrimary,
            unfocusedBorderColor = BoardPmColors.Border,
            focusedLabelColor = BoardPmColors.TextPrimary,
            unfocusedLabelColor = BoardPmColors.TextSecondary,
            cursorColor = BoardPmColors.TextPrimary
        ),
        modifier = modifier.fillMaxWidth()
    )
}

internal fun mimeToExtension(mimeType: String?): String = when (mimeType?.lowercase()) {
    "image/png" -> "png"
    "image/webp" -> "webp"
    else -> "jpg"
}

internal fun decodeSampledUriBitmap(context: Context, uri: Uri, reqSizePx: Int): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var inSampleSize = 1
        while (bounds.outWidth / inSampleSize > reqSizePx * 2 && bounds.outHeight / inSampleSize > reqSizePx * 2) {
            inSampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    } catch (_: Exception) {
        null
    }
}
