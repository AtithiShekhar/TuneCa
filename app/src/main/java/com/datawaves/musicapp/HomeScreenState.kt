package com.datawaves.musicapp

import com.datawaves.musicapp.data.model.Song

object HomeScreenState {
    var songsByLanguage: List<Song> = emptyList()
    var isLoading: Boolean = false
    var errorMessage: String? = null
    var hasInitialized: Boolean = false
}