package com.boardpm.app.data

import com.google.gson.Gson
import java.io.File
import java.text.Normalizer

internal fun slugifyFileName(raw: String, fallback: String): String {
    val normalized = Normalizer.normalize(raw, Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    val slug = normalized.lowercase()
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .take(40)
    return slug.ifBlank { fallback }
}

internal fun nextAvailableFile(parentDir: File, baseSlug: String, extension: String? = null): File {
    fun fileFor(suffix: Int?): File {
        val stem = if (suffix == null) baseSlug else "${baseSlug}_$suffix"
        val name = if (extension == null) stem else "$stem.$extension"
        return File(parentDir, name)
    }

    var candidate = fileFor(null)
    var suffix = 2
    while (candidate.exists()) {
        candidate = fileFor(suffix)
        suffix++
    }
    return candidate
}

internal fun SampleSongSeeder(songsDir: File, gson: Gson) {
    val dto = SongJsonDto(
        name = "Ejemplo Rock",
        artist = "Mi Banda",
        album = "Ensayos Vol. 1",
        chords = "Am - F - C - G",
        tonalidad = "Am",
        instrumento = "guitar",
        cuerdas = 6,
        rhythm = "4/4",
        bpm = 120
    )

    val showcaseTnb = """
        |// Archivo demo completo .tnb (sin audio ni imagen externos)
        |# Ejemplo Rock — Guía completa .tnb
        |Progresión: **Am - F - C - G** (*todos los elementos soportados*)
        |
        |## 1. Tab de Bajo (5 cuerdas, técnicas, duraciones y sostén ~)
        |${'$'}bajo@tabs:bass(4/4, 5){
        |  [hB0, A5h7, A7p5, E3/5],
        |  [D7\5:1, G5b7r5:1, G5v:0.5, Bx:0.25, G<12>:0.25, -:1],
        |  [(A2, D2):2, /E3:1, pA5:1],
        |  [E0, ~, ~, ~],
        |  [~, A2:1, A3:0.5, A5:0.5, -:1]
        |}
        |
        |## 2. Tab de Guitarra (7 cuerdas, E vs e, acordes y técnicas)
        |${'$'}guitarra@tabs:guitar(4/4, 7){
        |  [E0:1, e5:1, (E0, A2, D2):1.5, Ex:0.5],
        |  [G7b9r7v:1, A5h7p5:0.5, e<12>:0.5, /b2:1, -:1],
        |  [e0:3, ~],
        |  [~, B3:1, G2:1, -:1]
        |}
        |
        |## 3. Partitura Clave de Sol (ligadura entre compases y figuras)
        |${'$'}sol@part:G(4/4){
        |  [E4, ~, ~, ~],
        |  [~, C5:1, F#4:0.5, Bb4:0.5, (C4, E4, G4):1],
        |  [D5:3, -]
        |}
        |
        |## 4. Partitura Clave de Fa
        |${'$'}fa@part:F(4/4){
        |  [E2, ~, ~, ~],
        |  [~, G2:1, (E2, B2):1, -:1]
        |}
        |
        |## 5. Partitura de Fa a Sol (Doble Clave automática)
        |${'$'}faASol@part:F(4/4){
        |  [E2:2, B2:2],
        |  [C4:1, E4:1, G5:1, B6:1]
        |}
        |
        |## 6. Reuso de variable (${'$'}bajo)
        |${'$'}bajo
    """.trimMargin()

    val dir = File(songsDir, "01_ejemplo_rock")
    if (dir.mkdirs() || dir.isDirectory) {
        File(dir, FileSongRepository.SONG_JSON_NAME).writeText(gson.toJson(dto), Charsets.UTF_8)
        File(dir, FileSongRepository.LINEA_TNB_NAME).writeText(showcaseTnb, Charsets.UTF_8)
    }
}

internal fun ensureSampleShowcaseTnb(songsDir: File, gson: Gson) {
    val sampleDir = File(songsDir, "01_ejemplo_rock")
    if (!sampleDir.isDirectory) return
    val hasNonEmptyTnb = sampleDir.listFiles { f ->
        f.isFile && f.extension.equals("tnb", ignoreCase = true) && f.readText(Charsets.UTF_8).isNotBlank()
    }.orEmpty().isNotEmpty()
    if (!hasNonEmptyTnb) {
        SampleSongSeeder(songsDir, gson)
    }
}
