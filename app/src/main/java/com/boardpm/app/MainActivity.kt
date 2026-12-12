package com.boardpm.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModelProvider
import com.boardpm.app.audio.MetronomeEngine
import com.boardpm.app.data.DeezerSongSearch
import com.boardpm.app.data.FileSongRepository
import com.boardpm.app.ui.metronome.BoardPmApp
import com.boardpm.app.viewmodel.MetronomeViewModel
import java.io.File

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val songsDir = File(getExternalFilesDir(null) ?: filesDir, "songs")
        val repository = FileSongRepository(songsDir)
        val searchService = DeezerSongSearch()
        val viewModel = ViewModelProvider(
            this,
            MetronomeViewModel.Factory(repository, MetronomeEngine())
        )[MetronomeViewModel::class.java]

        setContent {
            BoardPmApp(viewModel = viewModel, searchService = searchService)
        }
    }
}
