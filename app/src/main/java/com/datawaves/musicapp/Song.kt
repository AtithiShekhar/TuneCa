package com.datawaves.musicapp.data.model

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.IgnoreExtraProperties
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class Song(
    val id: String = "",
    val title: String = "",
    val artist: String = "",
    val duration: String = "",
    val thumbnailUrl: String = "",
    val videoUrl: String = "",
    val streamUrl: String = "",
    val language: String = "",
    val isTrending: Boolean = false,
    val platform: MusicPlatform = MusicPlatform.YOUTUBE,
    val views: Long = 0,
    val uploadDate: String = ""
)
enum class MusicPlatform {
    YOUTUBE
}
enum class SearchType {
    SONGS, ALBUMS, ARTISTS, PLAYLISTS
}
data class Artist(
    val id: String,
    val name: String,
    val imageUrl: String,
    val followers: Int = 0
)
@IgnoreExtraProperties
data class Playlist(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    var isPublic: Boolean = true,
    val songCount: Int = 0,
    val imageUrl: String = "",
    val userId: String = ""
)
data class User(
    val id: String,
    val username: String,
    val name: String = "",
    val phoneNumber: String = "",
    val gender: String = ""
)
suspend fun DatabaseReference.await(): DataSnapshot {
    return suspendCancellableCoroutine { continuation ->
        get().addOnSuccessListener { snapshot ->
            continuation.resume(snapshot)
        }.addOnFailureListener { exception ->
            continuation.resumeWithException(exception)
        }
    }
}