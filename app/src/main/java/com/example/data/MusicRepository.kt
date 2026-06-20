package com.example.data

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import android.util.Log
import com.example.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class MusicRepository(private val context: Context) {
    private val db = MusicDatabase.getDatabase(context)
    private val dao = db.dao

    // Online curated fallback tracks completely removed as requested
    fun getOnlineFallbackSongs(): List<Song> = emptyList()

    suspend fun loadLocalSongs(): List<Song> = withContext(Dispatchers.IO) {
        val songsList = mutableListOf<Song>()
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"

        try {
            val cursor = context.contentResolver.query(uri, projection, selection, null, null)
            cursor?.use { c ->
                val idColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)

                while (c.moveToNext()) {
                    val idVal = c.getLong(idColumn)
                    val titleVal = c.getString(titleColumn) ?: "Unknown Track"
                    val artistVal = c.getString(artistColumn) ?: "Unknown Artist"
                    val albumVal = c.getString(albumColumn) ?: "Unknown Album"
                    val durationVal = c.getLong(durationColumn)

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        idVal
                    ).toString()

                    songsList.add(
                        Song(
                            id = "local_$idVal",
                            title = titleVal,
                            artist = artistVal,
                            album = albumVal,
                            durationMs = durationVal,
                            uri = contentUri,
                            isLocal = true
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error querying MediaStore: ${e.message}")
        }
        songsList
    }

    // --- FAVORITES ---
    suspend fun addFavorite(songId: String) {
        dao.insertFavorite(FavoriteEntity(songId = songId))
    }

    suspend fun removeFavorite(songId: String) {
        dao.deleteFavorite(songId = songId)
    }

    suspend fun isFavorite(songId: String): Flow<Boolean> {
        return dao.isFavoriteStream(songId)
    }

    fun getFavoriteIdsFlow(): Flow<List<String>> {
        return dao.getAllFavoritesFlow().map { entities ->
            entities.map { it.songId }
        }
    }

    // --- PLAYLISTS ---
    fun getPlaylistsFlow(): Flow<List<PlaylistEntity>> {
        return dao.getAllPlaylistsFlow()
    }

    suspend fun createPlaylist(name: String): Long {
        return dao.insertPlaylist(PlaylistEntity(name = name))
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deleteSongsFromPlaylist(playlistId)
        dao.deletePlaylist(playlistId)
    }

    suspend fun addSongToPlaylist(playlistId: Long, song: Song) {
        val entity = PlaylistSongEntity(
            playlistId = playlistId,
            songId = song.id,
            title = song.title,
            artist = song.artist,
            album = song.album,
            durationMs = song.durationMs,
            uri = song.uri,
            isLocal = song.isLocal
        )
        dao.insertPlaylistSong(entity)
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: String) {
        dao.deletePlaylistSong(playlistId, songId)
    }

    fun getPlaylistSongsFlow(playlistId: Long): Flow<List<Song>> {
        return dao.getPlaylistSongsFlow(playlistId).map { playlistSongEntities ->
            playlistSongEntities.map { entity ->
                Song(
                    id = entity.songId,
                    title = entity.title,
                    artist = entity.artist,
                    album = entity.album,
                    durationMs = entity.durationMs,
                    uri = entity.uri,
                    isLocal = entity.isLocal
                )
            }
        }
    }
}
