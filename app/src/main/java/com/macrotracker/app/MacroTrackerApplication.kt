package com.macrotracker.app

import android.app.Application
import com.macrotracker.app.data.backup.BackupManager
import com.macrotracker.app.data.local.MacroTrackerDatabase
import com.macrotracker.app.data.media.PhotoStorageManager
import com.macrotracker.app.data.prefs.UserPreferencesRepository
import com.macrotracker.app.data.remote.GeminiApiClient
import com.macrotracker.app.data.repository.MacroRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    private val database: MacroTrackerDatabase = MacroTrackerDatabase.getInstance(application)
    private val prefs: UserPreferencesRepository = UserPreferencesRepository(application)
    val photoStorage: PhotoStorageManager = PhotoStorageManager(application)
    private val geminiClient: GeminiApiClient = GeminiApiClient()
    private val backupManager: BackupManager = BackupManager(application)

    val repository: MacroRepository = MacroRepository(
        database = database,
        prefs = prefs,
        photoStorage = photoStorage,
        geminiClient = geminiClient,
        backupManager = backupManager
    )
}

class MacroTrackerApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            container.repository.ensureActiveDaySession()
            container.repository.pruneOldPhotosIfEnabled()
        }
    }
}
