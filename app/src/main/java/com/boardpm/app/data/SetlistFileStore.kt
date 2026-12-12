package com.boardpm.app.data

import com.boardpm.app.model.Setlist
import com.google.gson.Gson
import java.io.File
import java.io.IOException

internal class SetlistFileStore(
    private val setlistsDir: File,
    private val gson: Gson
) {
    fun loadAll(): List<Setlist> {
        if (!setlistsDir.exists()) {
            setlistsDir.mkdirs()
        }
        return setlistsDir.listFiles { file ->
            file.isFile && file.extension.equals("json", ignoreCase = true)
        }.orEmpty()
            .sortedBy { it.name.lowercase() }
            .mapNotNull { parseFile(it) }
    }

    fun create(name: String, songIds: List<String>): Setlist {
        if (!setlistsDir.exists()) {
            setlistsDir.mkdirs()
        }
        val cleanName = name.trim().ifBlank { "Mi Setlist" }
        val file = nextAvailableFile(setlistsDir, slugifyFileName(cleanName, "setlist"), "json")
        val dto = SetlistJsonDto(name = cleanName, songIds = songIds)
        file.writeText(gson.toJson(dto), Charsets.UTF_8)
        return Setlist(id = file.nameWithoutExtension, name = cleanName, songIds = songIds)
    }

    fun update(setlist: Setlist, name: String, songIds: List<String>): Setlist {
        if (!setlistsDir.exists()) {
            setlistsDir.mkdirs()
        }
        val cleanName = name.trim().ifBlank { setlist.name }
        val file = File(setlistsDir, "${setlist.id}.json")
        val dto = SetlistJsonDto(name = cleanName, songIds = songIds)
        file.writeText(gson.toJson(dto), Charsets.UTF_8)
        return setlist.copy(name = cleanName, songIds = songIds)
    }

    fun delete(setlist: Setlist) {
        val file = File(setlistsDir, "${setlist.id}.json")
        if (file.exists() && !file.delete()) {
            throw IOException("No se pudo eliminar el setlist: ${file.absolutePath}")
        }
    }

    private fun parseFile(file: File): Setlist? {
        val dto = try {
            gson.fromJson(file.readText(Charsets.UTF_8), SetlistJsonDto::class.java)
        } catch (_: Exception) {
            return null
        } ?: return null

        return Setlist(
            id = file.nameWithoutExtension,
            name = dto.name?.takeIf { it.isNotBlank() } ?: file.nameWithoutExtension,
            songIds = dto.songIds.orEmpty().filter { it.isNotBlank() }
        )
    }

    private data class SetlistJsonDto(
        val name: String? = null,
        val songIds: List<String>? = null
    )
}
