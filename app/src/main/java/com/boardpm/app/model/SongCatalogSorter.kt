package com.boardpm.app.model

import java.util.Locale

enum class TrackSortMode(val label: String) {
    ARTIST_ALBUM_ALPHA("Artista · Álbum"),
    ARTIST_ALPHA("Artista · A-Z"),
    ALPHABETICAL("A-Z");

    fun next(): TrackSortMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

sealed interface TrackListRow {
    data class ArtistHeader(val key: String, val title: String) : TrackListRow
    data class AlbumHeader(val key: String, val title: String) : TrackListRow
    data class SongItem(val song: Song) : TrackListRow
}

object SongCatalogSorter {

    fun buildRows(songs: List<Song>, mode: TrackSortMode): List<TrackListRow> {
        if (songs.isEmpty()) return emptyList()

        return when (mode) {
            TrackSortMode.ALPHABETICAL -> {
                songs.sortedWith(
                    compareBy<Song>(
                        { normalizeKey(it.name) },
                        { normalizeKey(it.artist) },
                        { it.id.lowercase(Locale.ROOT) }
                    )
                ).map { TrackListRow.SongItem(it) }
            }

            TrackSortMode.ARTIST_ALPHA -> {
                val rows = mutableListOf<TrackListRow>()
                val byArtist = groupByNormalizedKey(songs) { it.artist }

                for ((artistKey, artistSongs) in byArtist) {
                    val artistTitle = displayLabel(artistKey, artistSongs.map { it.artist }, "Sin artista")
                    rows.add(TrackListRow.ArtistHeader(key = "artist:$artistKey", title = artistTitle))

                    val sortedSongs = artistSongs.sortedWith(
                        compareBy<Song>({ normalizeKey(it.name) }, { it.id.lowercase(Locale.ROOT) })
                    )
                    sortedSongs.forEach { rows.add(TrackListRow.SongItem(it)) }
                }
                rows
            }

            TrackSortMode.ARTIST_ALBUM_ALPHA -> {
                val rows = mutableListOf<TrackListRow>()
                val byArtist = groupByNormalizedKey(songs) { it.artist }

                for ((artistKey, artistSongs) in byArtist) {
                    val artistTitle = displayLabel(artistKey, artistSongs.map { it.artist }, "Sin artista")
                    rows.add(TrackListRow.ArtistHeader(key = "artist:$artistKey", title = artistTitle))

                    val byAlbum = groupByNormalizedKey(artistSongs) { it.album }
                    for ((albumKey, albumSongs) in byAlbum) {
                        val albumTitle = displayLabel(albumKey, albumSongs.map { it.album }, "Sin álbum")
                        rows.add(
                            TrackListRow.AlbumHeader(
                                key = "album:$artistKey|$albumKey",
                                title = albumTitle
                            )
                        )

                        val sortedSongs = albumSongs.sortedWith(
                            compareBy<Song>({ normalizeKey(it.name) }, { it.id.lowercase(Locale.ROOT) })
                        )
                        sortedSongs.forEach { rows.add(TrackListRow.SongItem(it)) }
                    }
                }
                rows
            }
        }
    }

    /** Groups by normalized key, sorting non-empty keys A-Z and placing empty keys at the end. */
    private fun groupByNormalizedKey(
        songs: List<Song>,
        selector: (Song) -> String
    ): List<Pair<String, List<Song>>> {
        val grouped = songs.groupBy { normalizeKey(selector(it)) }
        val sortedKeys = grouped.keys.sortedWith(compareBy<String>({ it.isEmpty() }, { it }))
        return sortedKeys.map { key -> key to grouped.getValue(key) }
    }

    private fun displayLabel(key: String, rawValues: List<String>, emptyFallback: String): String {
        if (key.isEmpty()) return emptyFallback
        return rawValues
            .map { it.trim().replace(Regex("\\s+"), " ") }
            .firstOrNull { it.isNotEmpty() }
            ?: emptyFallback
    }

    internal fun normalizeKey(raw: String): String {
        return raw.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)
    }
}
