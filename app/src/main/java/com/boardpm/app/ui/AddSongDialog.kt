package com.boardpm.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.boardpm.app.data.NewSongInput
import com.boardpm.app.model.Song
import java.io.File

private val DialogBg = Color(0xFF0E0E0E)
private val DialogPanel = Color(0xFF141414)
private val DialogBorder = Color(0xFF333333)
private val DialogText = Color(0xFFF2F2F2)
private val DialogMuted = Color(0xFF9E9E9E)
private val DialogError = Color(0xFFFF5252)

@Composable
fun AddSongDialog(
    onDismiss: () -> Unit,
    onSave: (NewSongInput) -> Result<Song>,
    initialSong: Song? = null
) {
    val context = LocalContext.current

    var name by remember(initialSong?.id) { mutableStateOf(initialSong?.name.orEmpty()) }
    var artist by remember(initialSong?.id) { mutableStateOf(initialSong?.artist.orEmpty()) }
    var album by remember(initialSong?.id) { mutableStateOf(initialSong?.album.orEmpty()) }
    var chords by remember(initialSong?.id) { mutableStateOf(initialSong?.chords.orEmpty()) }
    var tonalidad by remember(initialSong?.id) { mutableStateOf(initialSong?.tonalidad.orEmpty()) }
    var rhythm by remember(initialSong?.id) { mutableStateOf(initialSong?.rhythm ?: "4/4") }
    var bpmText by remember(initialSong?.id) { mutableStateOf((initialSong?.bpm ?: 120).toString()) }
    var selectedImageUri by remember(initialSong?.id) { mutableStateOf<Uri?>(null) }
    var errorMessage by remember(initialSong?.id) { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedImageUri = uri
        }
    }

    val previewBitmap = remember(selectedImageUri, initialSong?.coverFile?.absolutePath) {
        when {
            selectedImageUri != null -> decodeSampledUriBitmap(context, selectedImageUri!!, reqSizePx = 256)
            initialSong?.coverFile != null -> decodeSampledFileBitmap(initialSong.coverFile, reqSizePx = 256)
            else -> null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .background(DialogBg)
                .border(1.dp, DialogBorder)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = if (initialSong == null) "Agregar canción" else "Editar canción",
                color = DialogText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(14.dp))

            EditorField(
                label = "Nombre *",
                value = name,
                onValueChange = {
                    name = it
                    errorMessage = null
                },
                placeholder = "Ej: Mi Canción"
            )

            Spacer(modifier = Modifier.height(10.dp))

            EditorField(
                label = "Artista",
                value = artist,
                onValueChange = { artist = it },
                placeholder = "Ej: Mi Banda"
            )

            Spacer(modifier = Modifier.height(10.dp))

            EditorField(
                label = "Álbum",
                value = album,
                onValueChange = { album = it },
                placeholder = "Ej: Ensayos Vol. 1"
            )

            Spacer(modifier = Modifier.height(10.dp))

            EditorField(
                label = "Progresión de acordes",
                value = chords,
                onValueChange = { chords = it },
                placeholder = "Ej: Am - F - C - G"
            )

            Spacer(modifier = Modifier.height(10.dp))

            EditorField(
                label = "Tonalidad",
                value = tonalidad,
                onValueChange = { tonalidad = it },
                placeholder = "Ej: Am, C, G#m"
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EditorField(
                    label = "Ritmo",
                    value = rhythm,
                    onValueChange = {
                        rhythm = it
                        errorMessage = null
                    },
                    placeholder = "4/4",
                    modifier = Modifier.weight(1f)
                )

                EditorField(
                    label = "BPM (${Song.MIN_BPM}-${Song.MAX_BPM})",
                    value = bpmText,
                    onValueChange = { input ->
                        bpmText = input.filter { it.isDigit() }.take(3)
                        errorMessage = null
                    },
                    placeholder = "120",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Image picker row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(DialogPanel)
                        .border(1.dp, DialogBorder),
                    contentAlignment = Alignment.Center
                ) {
                    if (previewBitmap != null) {
                        Image(
                            bitmap = previewBitmap.asImageBitmap(),
                            contentDescription = "Vista previa de imagen",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = "IMG",
                            color = DialogMuted,
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DialogPanel)
                            .border(1.dp, DialogBorder)
                            .clickable(role = Role.Button) { imagePicker.launch("image/*") }
                            .padding(vertical = 12.dp, horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (selectedImageUri == null && initialSong?.coverFile == null) {
                                "Seleccionar imagen"
                            } else {
                                "Cambiar imagen"
                            },
                            color = DialogText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (selectedImageUri != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Imagen seleccionada",
                            color = DialogMuted,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = errorMessage.orEmpty(),
                    color = DialogError,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DialogActionButton(
                    label = "Cancelar",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )

                DialogActionButton(
                    label = "Guardar",
                    onClick = {
                        val trimmedName = name.trim()
                        val parsedBpm = bpmText.toIntOrNull()
                        val trimmedRhythm = rhythm.trim().ifBlank { "4/4" }

                        when {
                            trimmedName.isBlank() -> {
                                errorMessage = "Escribe el nombre de la canción."
                            }
                            parsedBpm == null || parsedBpm !in Song.MIN_BPM..Song.MAX_BPM -> {
                                errorMessage = "BPM debe estar entre ${Song.MIN_BPM} y ${Song.MAX_BPM}."
                            }
                            trimmedRhythm.substringBefore('/').toIntOrNull() !in 1..16 -> {
                                errorMessage = "Ritmo inválido (usa formato como 4/4, 3/4 o 6/8)."
                            }
                            else -> {
                                val uri = selectedImageUri
                                val ext = uri?.let { mimeToExtension(context.contentResolver.getType(it)) }
                                val input = NewSongInput(
                                    name = trimmedName,
                                    artist = artist.trim(),
                                    album = album.trim(),
                                    chords = chords.trim(),
                                    tonalidad = tonalidad.trim(),
                                    rhythm = trimmedRhythm,
                                    bpm = parsedBpm,
                                    coverExtension = ext,
                                    openCoverStream = uri?.let { selected ->
                                        { context.contentResolver.openInputStream(selected) }
                                    }
                                )
                                val result = onSave(input)
                                if (result.isSuccess) {
                                    onDismiss()
                                } else {
                                    errorMessage = result.exceptionOrNull()?.message
                                        ?: "No se pudo guardar la canción."
                                }
                            }
                        }
                    },
                    highlighted = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun EditorField(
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
        placeholder = { Text(text = placeholder, color = DialogMuted, fontSize = 14.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = DialogText,
            unfocusedTextColor = DialogText,
            focusedContainerColor = DialogPanel,
            unfocusedContainerColor = DialogPanel,
            focusedBorderColor = DialogText,
            unfocusedBorderColor = DialogBorder,
            focusedLabelColor = DialogText,
            unfocusedLabelColor = DialogMuted,
            cursorColor = DialogText
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun DialogActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    Box(
        modifier = modifier
            .background(if (highlighted) Color(0xFF232323) else DialogPanel)
            .border(1.dp, if (highlighted) DialogText else DialogBorder)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = DialogText,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun mimeToExtension(mimeType: String?): String = when (mimeType?.lowercase()) {
    "image/png" -> "png"
    "image/webp" -> "webp"
    else -> "jpg"
}

private fun decodeSampledFileBitmap(file: File, reqSizePx: Int): Bitmap? {
    if (!file.isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var inSampleSize = 1
    while (bounds.outWidth / inSampleSize > reqSizePx * 2 &&
        bounds.outHeight / inSampleSize > reqSizePx * 2
    ) {
        inSampleSize *= 2
    }

    val options = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
    return BitmapFactory.decodeFile(file.absolutePath, options)
}

private fun decodeSampledUriBitmap(context: Context, uri: Uri, reqSizePx: Int): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var inSampleSize = 1
        while (bounds.outWidth / inSampleSize > reqSizePx * 2 &&
            bounds.outHeight / inSampleSize > reqSizePx * 2
        ) {
            inSampleSize *= 2
        }

        val options = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        }
    } catch (_: Exception) {
        null
    }
}
