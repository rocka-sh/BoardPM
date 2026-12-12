package com.boardpm.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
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

private val DialogBg = Color(0xFF0E0E0E)
private val DialogPanel = Color(0xFF141414)
private val DialogBorder = Color(0xFF333333)
private val DialogText = Color(0xFFF2F2F2)
private val DialogMuted = Color(0xFF9E9E9E)
private val DialogError = Color(0xFFFF5252)
private val DialogAccent = Color(0xFFE67E22)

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
    var tonalidad by remember(initialSong?.id) { mutableStateOf(initialSong?.tonalidad.orEmpty()) }
    var instrumento by remember(initialSong?.id) { mutableStateOf(initialSong?.instrumento.orEmpty()) }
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

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedImageUri = uri
            downloadedCoverFile = null
        }
    }

    val previewBitmap = remember(selectedImageUri, downloadedCoverFile?.absolutePath, coverVersion, initialSong?.coverFile?.absolutePath) {
        when {
            selectedImageUri != null -> decodeSampledUriBitmap(context, selectedImageUri!!, reqSizePx = 256)
            downloadedCoverFile != null -> decodeSampledFileBitmap(downloadedCoverFile!!, reqSizePx = 256)
            initialSong?.coverFile != null -> decodeSampledFileBitmap(initialSong.coverFile, reqSizePx = 256)
            else -> null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DialogBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        // Full-screen header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DialogPanel)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (initialSong == null) "Agregar canción" else "Editar canción",
                color = DialogText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(DialogBg)
                    .border(1.dp, DialogBorder)
                    .semantics { contentDescription = "Cerrar editor" }
                    .clickable(role = Role.Button, onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "X",
                    color = DialogText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(DialogBorder)
        )

        // Scrollable form body
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Name field + magnifying glass Deezer search button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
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

                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(DialogPanel)
                            .border(1.dp, if (isSearching) DialogAccent else DialogBorder)
                            .semantics { contentDescription = "Buscar canción en Deezer" }
                            .clickable(
                                enabled = !isSearching && !isFetchingDetails,
                                role = Role.Button
                            ) {
                                val query = listOf(name.trim(), artist.trim())
                                    .filter { it.isNotEmpty() }
                                    .joinToString(" ")
                                if (query.isEmpty()) {
                                    searchStatus = "Escribe el nombre de la canción para buscar."
                                    searchResults = emptyList()
                                } else {
                                    isSearching = true
                                    searchStatus = "Buscando en Deezer..."
                                    searchResults = emptyList()
                                    scope.launch {
                                        val res = runCatching {
                                            withContext(Dispatchers.IO) {
                                                searchService.search(query)
                                            }
                                        }
                                        isSearching = false
                                        res.onSuccess { list ->
                                            searchResults = list
                                            searchStatus = if (list.isEmpty()) {
                                                "Sin resultados en Deezer."
                                            } else {
                                                "Toca una canción para rellenar los campos:"
                                            }
                                        }.onFailure { err ->
                                            searchResults = emptyList()
                                            searchStatus = "Error al buscar: ${err.message ?: "sin conexión"}"
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        SearchMagnifierIcon(color = if (isSearching) DialogAccent else DialogText)
                    }
                }
            }

            if (searchStatus != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = searchStatus.orEmpty(),
                    color = if (isSearching || isFetchingDetails) DialogAccent else DialogMuted,
                    fontSize = 12.sp
                )
            }

            if (searchResults.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DialogPanel)
                        .border(1.dp, DialogBorder)
                ) {
                    searchResults.forEachIndexed { index, item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isFetchingDetails, role = Role.Button) {
                                    if (searchService == null) return@clickable
                                    isFetchingDetails = true
                                    searchStatus = "Cargando datos y portada..."
                                    scope.launch {
                                        val detailsRes = runCatching {
                                            withContext(Dispatchers.IO) {
                                                searchService.fetchDetails(item, context.cacheDir)
                                            }
                                        }
                                        isFetchingDetails = false
                                        detailsRes.onSuccess { details ->
                                            name = details.title
                                            artist = details.artist
                                            album = details.album
                                            if (details.bpm != null) {
                                                bpmText = details.bpm.toString()
                                            }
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
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = item.title,
                                color = DialogText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subtitle = listOf(item.artist, item.album)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            if (subtitle.isNotBlank()) {
                                Text(
                                    text = subtitle,
                                    color = DialogMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (index < searchResults.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(DialogBorder)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            EditorField(
                label = "Artista",
                value = artist,
                onValueChange = { artist = it },
                placeholder = "Ej: Metallica"
            )

            Spacer(modifier = Modifier.height(12.dp))

            EditorField(
                label = "Álbum",
                value = album,
                onValueChange = { album = it },
                placeholder = "Ej: Black Album"
            )

            Spacer(modifier = Modifier.height(12.dp))

            EditorField(
                label = "Progresión de acordes",
                value = chords,
                onValueChange = { chords = it },
                placeholder = "Ej: Am - F - C - G"
            )

            Spacer(modifier = Modifier.height(12.dp))

            EditorField(
                label = "Tonalidad",
                value = tonalidad,
                onValueChange = { tonalidad = it },
                placeholder = "Ej: Am, C, G#m"
            )

            Spacer(modifier = Modifier.height(12.dp))

            EditorField(
                label = "Instrumento",
                value = instrumento,
                onValueChange = { instrumento = it },
                placeholder = "Ej: guitar, bass, bass5"
            )

            Spacer(modifier = Modifier.height(12.dp))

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

            Spacer(modifier = Modifier.height(16.dp))

            // Cover image picker row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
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
                    val hasAnyCover = selectedImageUri != null ||
                        downloadedCoverFile != null ||
                        initialSong?.coverFile != null

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DialogPanel)
                            .border(1.dp, DialogBorder)
                            .clickable(role = Role.Button) { imagePicker.launch("image/*") }
                            .padding(vertical = 14.dp, horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (!hasAnyCover) "Seleccionar imagen" else "Cambiar imagen",
                            color = DialogText,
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
                        Text(
                            text = coverNote,
                            color = DialogMuted,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = errorMessage.orEmpty(),
                    color = DialogError,
                    fontSize = 13.sp
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(DialogBorder)
        )

        // Bottom pinned action bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DialogPanel)
                .padding(horizontal = 16.dp, vertical = 12.dp),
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
                                tonalidad = tonalidad.trim(),
                                instrumento = instrumento.trim(),
                                rhythm = trimmedRhythm,
                                bpm = parsedBpm,
                                coverExtension = ext,
                                openCoverStream = streamProvider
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

@Composable
private fun SearchMagnifierIcon(color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        val radius = size.minDimension * 0.34f
        val center = Offset(size.width * 0.42f, size.height * 0.42f)
        drawCircle(color = color, radius = radius, center = center, style = stroke)
        drawLine(
            color = color,
            start = Offset(center.x + radius * 0.72f, center.y + radius * 0.72f),
            end = Offset(size.width * 0.90f, size.height * 0.90f),
            strokeWidth = 2.4.dp.toPx(),
            cap = StrokeCap.Round
        )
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
            .background(if (highlighted) Color(0xFF232323) else DialogBg)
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
