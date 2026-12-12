package com.boardpm.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardpm.app.data.NewSongInput
import com.boardpm.app.data.SongSearchResult
import com.boardpm.app.data.SongSearchService
import com.boardpm.app.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun AddSongDialog(
    onDismiss: () -> Unit,
    onSave: (NewSongInput) -> Result<Song>,
    searchService: SongSearchService? = null,
    initialSong: Song? = null
) {
    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember(initialSong?.id) { mutableStateOf(initialSong?.name.orEmpty()) }
    var artist by remember(initialSong?.id) { mutableStateOf(initialSong?.artist.orEmpty()) }
    var album by remember(initialSong?.id) { mutableStateOf(initialSong?.album.orEmpty()) }
    var chords by remember(initialSong?.id) { mutableStateOf(initialSong?.chords.orEmpty()) }
    var songKey by remember(initialSong?.id) { mutableStateOf(initialSong?.key.orEmpty()) }
    var instrument by remember(initialSong?.id) { mutableStateOf(initialSong?.instrument.orEmpty()) }
    var stringCountText by remember(initialSong?.id) { mutableStateOf(initialSong?.stringCount?.toString().orEmpty()) }
    var rhythm by remember(initialSong?.id) { mutableStateOf(initialSong?.rhythm ?: "4/4") }
    var bpmText by remember(initialSong?.id) { mutableStateOf((initialSong?.bpm ?: 120).toString()) }
    var selectedImageUri by remember(initialSong?.id) { mutableStateOf<Uri?>(null) }
    var downloadedCoverFile by remember(initialSong?.id) { mutableStateOf<File?>(null) }
    var coverVersion by remember(initialSong?.id) { mutableStateOf(0) }
    var errorMessage by remember(initialSong?.id) { mutableStateOf<String?>(null) }

    var isSearching by remember(initialSong?.id) { mutableStateOf(false) }
    var isFetchingDetails by remember(initialSong?.id) { mutableStateOf(false) }
    var searchResults by remember(initialSong?.id) { mutableStateOf<List<SongSearchResult>>(emptyList()) }
    var searchStatus by remember(initialSong?.id) { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            selectedImageUri = uri
            downloadedCoverFile = null
        }
    }

    val previewBitmap = remember(selectedImageUri, downloadedCoverFile?.absolutePath, coverVersion, initialSong?.coverFile?.absolutePath) {
        when {
            selectedImageUri != null -> decodeSampledUriBitmap(context, selectedImageUri!!, reqSizePx = 256)
            downloadedCoverFile != null -> decodeSampledFileBitmap(downloadedCoverFile!!, reqMaxSidePx = 256)
            initialSong?.coverFile != null -> decodeSampledFileBitmap(initialSong.coverFile, reqMaxSidePx = 256)
            else -> null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BoardPmColors.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BoardPmColors.Panel)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (initialSong == null) "Agregar canción" else "Editar canción",
                color = BoardPmColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            HeaderSquareButton(label = "X", description = "Cerrar editor", onClick = onDismiss)
        }

        HorizontalLine()

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                EditorField(
                    label = "Nombre *",
                    value = name,
                    onValueChange = {
                        name = it
                        errorMessage = null
                    },
                    placeholder = "Ej: Enter Sandman",
                    modifier = Modifier.weight(1f)
                )

                if (searchService != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    SearchMagnifierButton(
                        isSearching = isSearching,
                        enabled = !isSearching && !isFetchingDetails,
                        onClick = {
                            val query = listOf(name.trim(), artist.trim()).filter { it.isNotEmpty() }.joinToString(" ")
                            if (query.isEmpty()) {
                                searchStatus = "Escribe el nombre de la canción para buscar."
                                searchResults = emptyList()
                            } else {
                                isSearching = true
                                searchStatus = "Buscando en Deezer..."
                                searchResults = emptyList()
                                scope.launch {
                                    val res = runCatching { withContext(Dispatchers.IO) { searchService.search(query) } }
                                    isSearching = false
                                    res.onSuccess { list ->
                                        searchResults = list
                                        searchStatus = if (list.isEmpty()) "Sin resultados en Deezer." else "Toca una canción para rellenar los campos:"
                                    }.onFailure { err ->
                                        searchResults = emptyList()
                                        searchStatus = "Error al buscar: ${err.message ?: "sin conexión"}"
                                    }
                                }
                            }
                        }
                    )
                }
            }

            if (searchStatus != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = searchStatus.orEmpty(),
                    color = if (isSearching || isFetchingDetails) BoardPmColors.AccentOrange else BoardPmColors.TextSecondary,
                    fontSize = 12.sp
                )
            }

            if (searchResults.isNotEmpty() && searchService != null) {
                DeezerResultsList(
                    results = searchResults,
                    enabled = !isFetchingDetails,
                    onSelect = { item ->
                        isFetchingDetails = true
                        searchStatus = "Cargando datos y portada..."
                        scope.launch {
                            val detailsRes = runCatching { withContext(Dispatchers.IO) { searchService.fetchDetails(item, context.cacheDir) } }
                            isFetchingDetails = false
                            detailsRes.onSuccess { details ->
                                name = details.title
                                artist = details.artist
                                album = details.album
                                if (details.bpm != null) bpmText = details.bpm.toString()
                                if (details.coverFile != null) {
                                    selectedImageUri = null
                                    downloadedCoverFile = details.coverFile
                                    coverVersion++
                                }
                                searchResults = emptyList()
                                searchStatus = if (details.bpm != null) {
                                    "Datos cargados de Deezer (BPM: ${details.bpm})."
                                } else {
                                    "Datos cargados de Deezer (ajusta el BPM manualmente)."
                                }
                                errorMessage = null
                            }.onFailure { err ->
                                searchStatus = "No se pudieron cargar detalles: ${err.message ?: "error"}"
                            }
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            EditorField(label = "Artista", value = artist, onValueChange = { artist = it }, placeholder = "Ej: Metallica")
            Spacer(modifier = Modifier.height(12.dp))
            EditorField(label = "Álbum", value = album, onValueChange = { album = it }, placeholder = "Ej: Black Album")
            Spacer(modifier = Modifier.height(12.dp))
            EditorField(label = "Progresión de acordes", value = chords, onValueChange = { chords = it }, placeholder = "Ej: Am - F - C - G")
            Spacer(modifier = Modifier.height(12.dp))
            EditorField(label = "Tonalidad", value = songKey, onValueChange = { songKey = it }, placeholder = "Ej: Am, C, G#m")
            Spacer(modifier = Modifier.height(12.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EditorField(
                    label = "Instrumento",
                    value = instrument,
                    onValueChange = { instrument = it },
                    placeholder = "guitar, bass",
                    modifier = Modifier.weight(1.4f)
                )
                EditorField(
                    label = "Cuerdas",
                    value = stringCountText,
                    onValueChange = { input ->
                        stringCountText = input.filter { it.isDigit() }.take(2)
                        errorMessage = null
                    },
                    placeholder = "4-8",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(0.8f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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

            Spacer(modifier = Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .background(BoardPmColors.Panel)
                        .border(1.dp, BoardPmColors.Border),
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
                        Text(text = "IMG", color = BoardPmColors.TextSecondary, fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    val hasAnyCover = selectedImageUri != null || downloadedCoverFile != null || initialSong?.coverFile != null
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BoardPmColors.Panel)
                            .border(1.dp, BoardPmColors.Border)
                            .clickable(role = Role.Button) { imagePicker.launch("image/*") }
                            .padding(vertical = 14.dp, horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (!hasAnyCover) "Seleccionar imagen" else "Cambiar imagen",
                            color = BoardPmColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    val coverNote = when {
                        selectedImageUri != null -> "Imagen seleccionada de galería"
                        downloadedCoverFile != null -> "Portada descargada de Deezer"
                        else -> null
                    }
                    if (coverNote != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = coverNote, color = BoardPmColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(text = errorMessage.orEmpty(), color = BoardPmColors.DangerRed, fontSize = 13.sp)
            }
        }

        HorizontalLine()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BoardPmColors.Panel)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FlatBarButton(label = "Cancelar", onClick = onDismiss, modifier = Modifier.weight(1f))
            FlatBarButton(
                label = "Guardar",
                highlighted = true,
                onClick = {
                    val trimmedName = name.trim()
                    val parsedBpm = bpmText.toIntOrNull()
                    val trimmedRhythm = rhythm.trim().ifBlank { "4/4" }

                    when {
                        trimmedName.isBlank() -> errorMessage = "Escribe el nombre de la canción."
                        parsedBpm == null || parsedBpm !in Song.MIN_BPM..Song.MAX_BPM -> {
                            errorMessage = "BPM debe estar entre ${Song.MIN_BPM} y ${Song.MAX_BPM}."
                        }
                        trimmedRhythm.substringBefore('/').toIntOrNull() !in 1..16 -> {
                            errorMessage = "Ritmo inválido (usa formato como 4/4, 3/4 o 6/8)."
                        }
                        else -> {
                            val uri = selectedImageUri
                            val cachedFile = downloadedCoverFile
                            val ext = when {
                                uri != null -> mimeToExtension(context.contentResolver.getType(uri))
                                cachedFile != null -> "jpg"
                                else -> null
                            }
                            val streamProvider = when {
                                uri != null -> ({ context.contentResolver.openInputStream(uri) })
                                cachedFile != null && cachedFile.isFile -> ({ cachedFile.inputStream() })
                                else -> null
                            }
                            val input = NewSongInput(
                                name = trimmedName,
                                artist = artist.trim(),
                                album = album.trim(),
                                chords = chords.trim(),
                                key = songKey.trim(),
                                instrument = instrument.trim(),
                                stringCount = stringCountText.toIntOrNull()?.takeIf { it in 1..12 },
                                rhythm = trimmedRhythm,
                                bpm = parsedBpm,
                                coverExtension = ext,
                                openCoverStream = streamProvider
                            )
                            val result = onSave(input)
                            if (result.isSuccess) onDismiss()
                            else errorMessage = result.exceptionOrNull()?.message ?: "No se pudo guardar la canción."
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            )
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

private fun mimeToExtension(mimeType: String?): String = when (mimeType?.lowercase()) {
    "image/png" -> "png"
    "image/webp" -> "webp"
    else -> "jpg"
}

private fun decodeSampledUriBitmap(context: Context, uri: Uri, reqSizePx: Int): Bitmap? {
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
