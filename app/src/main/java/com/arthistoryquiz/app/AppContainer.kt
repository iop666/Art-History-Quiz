package com.arthistoryquiz.app

import android.content.Context
import com.arthistoryquiz.app.data.ArtBooksCatalogClient
import com.arthistoryquiz.app.data.BookPackageInstaller
import com.arthistoryquiz.app.data.QuizRepository
import com.arthistoryquiz.app.data.SettingsRepository
import com.arthistoryquiz.app.data.db.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: AppDatabase by lazy { AppDatabase(appContext) }
    val repository: QuizRepository by lazy { QuizRepository(appContext, database) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(appContext) }
    val packageInstaller: BookPackageInstaller by lazy { BookPackageInstaller(appContext, repository) }
    val artBooksCatalog: ArtBooksCatalogClient by lazy { ArtBooksCatalogClient() }

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    fun start() {
        scope.launch { repository.initialize() }
    }

    fun showMessage(message: String) {
        _messages.tryEmit(message)
    }
}
