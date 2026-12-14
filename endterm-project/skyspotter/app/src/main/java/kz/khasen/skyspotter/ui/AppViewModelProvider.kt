package kz.khasen.skyspotter.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kz.khasen.skyspotter.SkySpotterApp
import kz.khasen.skyspotter.ui.auth.AuthViewModel
import kz.khasen.skyspotter.ui.detail.AircraftDetailViewModel
import kz.khasen.skyspotter.ui.logbook.EditSightingViewModel
import kz.khasen.skyspotter.ui.logbook.LogbookViewModel
import kz.khasen.skyspotter.ui.profile.ProfileViewModel
import kz.khasen.skyspotter.ui.radar.RadarViewModel
import kz.khasen.skyspotter.ui.settings.SettingsViewModel
import kz.khasen.skyspotter.ui.watchlist.WatchlistViewModel

object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer { SessionViewModel(app().authRepository) }
        initializer { RadarViewModel(app().radarRepository, app().settingsRepository, app().authRepository) }
        initializer { AircraftDetailViewModel(app().radarRepository, app().logbookRepository, app().watchlistRepository, app().settingsRepository, app().authRepository, createSavedStateHandle()) }
        initializer { LogbookViewModel(app(), app().logbookRepository, app().authRepository) }
        initializer { EditSightingViewModel(app().logbookRepository, createSavedStateHandle()) }
        initializer { WatchlistViewModel(app().watchlistRepository, app().radarRepository, app().authRepository) }
        initializer { ProfileViewModel(app(), app().authRepository, app().logbookRepository) }
        initializer { AuthViewModel(app().authRepository) }
        initializer { SettingsViewModel(app(), app().settingsRepository, app().radarRepository) }
    }

    private fun CreationExtras.app(): SkySpotterApp =
        this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SkySpotterApp
}
