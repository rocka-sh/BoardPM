package com.boardpm.app.ui.metronome

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.boardpm.app.model.MetronomeUiState
import com.boardpm.app.ui.theme.BoardPmColors

@Composable
fun MetronomeScreen(
    state: MetronomeUiState,
    onTogglePlay: () -> Unit,
    onPrevSong: () -> Unit,
    onNextSong: () -> Unit,
    onIncreaseBpm: () -> Unit,
    onDecreaseBpm: () -> Unit,
    onAddSongClick: () -> Unit = {},
    onCreateSetlistClick: () -> Unit = {},
    onViewSetlistsClick: () -> Unit = {},
    onPlaySetlistClick: () -> Unit = {},
    onExitSetlistClick: () -> Unit = {},
    onOpenLineaClick: () -> Unit = {},
    onOpenTracksClick: () -> Unit = {}
) {
    var drawerOpen by remember { mutableStateOf(false) }

    val isSetlistMode = state.isSetlistMode
    if (isSetlistMode && drawerOpen) {
        drawerOpen = false
    }

    BackHandler(enabled = drawerOpen) {
        drawerOpen = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BoardPmColors.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopSongSection(
                song = state.currentSong,
                isPlaying = state.isPlaying,
                currentBeat = state.currentBeat,
                songsDirPath = state.songsDirPath,
                isSetlistMode = isSetlistMode,
                setlistName = state.activeSetlist?.name,
                setlistPosition = if (isSetlistMode) state.activeSetlistIndex + 1 else 0,
                setlistTotal = state.activeSetlistSongs.size,
                onMenuClick = { if (!isSetlistMode) drawerOpen = true },
                onExitSetlistClick = onExitSetlistClick,
                onOpenLineaClick = onOpenLineaClick,
                onOpenTracksClick = onOpenTracksClick,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )

            BottomControlsSection(
                isPlaying = state.isPlaying,
                enabled = state.currentSong != null,
                canPrev = state.currentSong != null && state.canGoPrevious,
                canNext = state.currentSong != null && state.canGoNext,
                onTogglePlay = onTogglePlay,
                onPrevSong = onPrevSong,
                onNextSong = onNextSong,
                onIncreaseBpm = onIncreaseBpm,
                onDecreaseBpm = onDecreaseBpm,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(start = 5.dp, end = 5.dp, top = 20.dp, bottom = 15.dp)
            )
        }

        AnimatedVisibility(visible = drawerOpen && !isSetlistMode, enter = fadeIn(), exit = fadeOut()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BoardPmColors.Scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { drawerOpen = false }
                    )
            )
        }

        AnimatedVisibility(
            visible = drawerOpen && !isSetlistMode,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            SlidingMenuDrawer(
                onClose = { drawerOpen = false },
                onAddSongClick = {
                    drawerOpen = false
                    onAddSongClick()
                },
                onCreateSetlistClick = {
                    drawerOpen = false
                    onCreateSetlistClick()
                },
                onViewSetlistsClick = {
                    drawerOpen = false
                    onViewSetlistsClick()
                },
                onPlaySetlistClick = {
                    drawerOpen = false
                    onPlaySetlistClick()
                }
            )
        }
    }
}
