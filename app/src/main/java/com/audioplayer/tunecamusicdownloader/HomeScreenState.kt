package com.audioplayer.tunecamusicdownloader

import com.audioplayer.tunecamusicdownloader.data.model.Song

object HomeScreenState {
    var songsByLanguage: List<Song> = emptyList()
    var isLoading: Boolean = false
    var errorMessage: String? = null
    var hasInitialized: Boolean = false
    var userPhotoUrl: String? = null
    var userName: String? = null
}